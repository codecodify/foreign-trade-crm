package com.codecodify.crm.core.composition.support.persistence;

import com.baomidou.mybatisplus.extension.plugins.handler.MultiDataPermissionHandler;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.datapermission.application.DataPermissionQueryConfiguration;
import com.codecodify.crm.core.modules.system.datapermission.application.DataPermissionQueryConfiguration.TableDataPermissionRule;
import com.codecodify.crm.core.modules.system.datapermission.application.DataScopeResolver;
import com.codecodify.crm.core.modules.system.datapermission.application.SystemExecutionContext;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.ResolvedDataScope;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Table;
import org.apache.ibatis.mapping.SqlCommandType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

/**
 * 基于 MyBatis-Plus {@link MultiDataPermissionHandler} 的 SQL 行级数据权限处理器。
 * <p>配合 {@link CrmDataPermissionInterceptor} 使用：由本处理器生成带命名占位符 {@code :__crm_dp_N}
 * 的参数化条件并登记参数值，再由拦截器统一改写为位置 {@code ?} 与 {@code ParameterMapping}，
 * 避免直接拼接 SQL 字面量。未登记表、缺失上下文及解析异常一律拦截拒绝（fail-closed）。
 */
@Component
public class DeptDataPermissionHandler implements MultiDataPermissionHandler {

    private static final String PARAM_PREFIX = "__crm_dp_";

    private final DataPermissionQueryConfiguration queryConfiguration;
    private final CurrentUserAccessor currentUserAccessor;
    private final DataScopeResolver dataScopeResolver;

    private final ThreadLocal<Deque<StatementContext>> statementStack = new ThreadLocal<>();

    public DeptDataPermissionHandler(DataPermissionQueryConfiguration queryConfiguration,
                                     CurrentUserAccessor currentUserAccessor,
                                     DataScopeResolver dataScopeResolver) {
        this.queryConfiguration = queryConfiguration;
        this.currentUserAccessor = currentUserAccessor;
        this.dataScopeResolver = dataScopeResolver;
    }

    /** 开启当前 SQL 语句的数据权限参数收集上下文（使用栈结构支持权限解析期间触发的嵌套查询）。 */
    void beginStatement(String mappedStatementId, SqlCommandType sqlCommandType) {
        Deque<StatementContext> stack = statementStack.get();
        if (stack == null) {
            stack = new ArrayDeque<>();
            statementStack.set(stack);
        }
        stack.push(new StatementContext(mappedStatementId, sqlCommandType));
    }

    /** 弹出当前 SQL 语句已登记的参数并在最外层退出时清理线程上下文。 */
    Map<String, BoundParam> endStatement() {
        Deque<StatementContext> stack = statementStack.get();
        if (stack == null || stack.isEmpty()) {
            statementStack.remove();
            return Map.of();
        }
        StatementContext ctx = stack.pop();
        if (stack.isEmpty()) {
            statementStack.remove();
        }
        return Map.copyOf(ctx.params);
    }

    @Override
    public Expression getSqlSegment(Table table, Expression where, String mappedStatementId) {
        Deque<StatementContext> stack = statementStack.get();
        StatementContext ctx = (stack == null) ? null : stack.peek();
        if (ctx == null) {
            throw new IllegalStateException("数据权限上下文未初始化：" + mappedStatementId);
        }
        String tableName = DataPermissionQueryConfiguration.normalizeTableName(table.getName());
        if (queryConfiguration.isExempted(tableName) || queryConfiguration.isStatementExempted(mappedStatementId)) {
            return null;
        }
        TableDataPermissionRule rule = queryConfiguration.findTableRule(tableName)
                .orElseThrow(() -> new AccessDeniedException("未登记数据权限规则的表，拒绝访问：" + tableName));

        Optional<LoginUser> currentUser = currentUserAccessor.getCurrentUser();
        if (currentUser.isEmpty()) {
            if (rule.bizType() != null && SystemExecutionContext.isBypassAllowedFor(rule.bizType())) {
                return null;
            }
            throw new AccessDeniedException("缺少登录上下文，拒绝访问受保护表：" + tableName);
        }
        LoginUser user = currentUser.get();
        if (user.passwordChangeRequired()) {
            throw new AccessDeniedException("账号待修改初始密码，拒绝访问业务表：" + tableName);
        }

        String requiredPermission = queryConfiguration.resolvePermission(mappedStatementId, rule);
        ResolvedDataScope scope = dataScopeResolver.resolve(user, requiredPermission);
        if (!scope.permitted()) {
            throw new AccessDeniedException("缺少数据访问功能权限：" + requiredPermission);
        }
        if (scope.allAccess()) {
            return null;
        }

        boolean writeOperation = queryConfiguration.isWriteOperation(mappedStatementId, ctx.isMutation());
        String qualifier = resolveQualifier(table, tableName);
        List<String> predicates = new ArrayList<>(3);

        if (rule.ownerColumn() != null) {
            String userParam = ctx.addParam(scope.currentUserId(), Long.class);
            predicates.add(qualifier + "." + rule.ownerColumn() + " = :" + userParam);
        }
        if (rule.deptColumn() != null && !scope.deptIds().isEmpty()) {
            StringJoiner inJoiner = new StringJoiner(", ", qualifier + "." + rule.deptColumn() + " IN (", ")");
            for (Long deptId : scope.deptIds().stream().sorted().toList()) {
                inJoiner.add(":" + ctx.addParam(deptId, Long.class));
            }
            predicates.add(inJoiner.toString());
        }
        if (rule.bizType() != null && rule.idColumn() != null) {
            String bizTypeParam = ctx.addParam(rule.bizType(), String.class);
            String memberUserParam = ctx.addParam(scope.currentUserId(), Long.class);
            String levelCondition = writeOperation
                    ? "__crm_bm.permission_level = 10"
                    : "__crm_bm.permission_level IN (10, 20)";
            predicates.add("EXISTS (SELECT 1 FROM sys_biz_member __crm_bm WHERE __crm_bm.biz_type = :"
                    + bizTypeParam + " AND __crm_bm.biz_id = " + qualifier + "." + rule.idColumn()
                    + " AND __crm_bm.user_id = :" + memberUserParam
                    + " AND __crm_bm.deleted_millis = 0 AND " + levelCondition + ")");
        }

        if (predicates.isEmpty()) {
            return new EqualsTo(new LongValue(1), new LongValue(0));
        }
        String combined = "(" + String.join(" OR ", predicates) + ")";
        try {
            return CCJSqlParserUtil.parseCondExpression(combined);
        } catch (JSQLParserException ex) {
            throw new IllegalStateException("构造数据权限 SQL 表达式失败：" + combined, ex);
        }
    }

    private static String resolveQualifier(Table table, String fallbackTableName) {
        if (table.getAlias() != null && table.getAlias().getName() != null && !table.getAlias().getName().isBlank()) {
            String rawAlias = table.getAlias().getName().trim().replace("`", "").replace("\"", "");
            if (!rawAlias.matches("^[A-Za-z_][A-Za-z0-9_]*$")) {
                throw new IllegalStateException("非法表别名：" + table.getAlias().getName());
            }
            return rawAlias;
        }
        return fallbackTableName;
    }

    /** 本次 SQL 改写收集到的命名参数与 Java 类型。 */
    record BoundParam(Object value, Class<?> javaType) {
    }

    private static final class StatementContext {
        private final String mappedStatementId;
        private final SqlCommandType sqlCommandType;
        private final Map<String, BoundParam> params = new LinkedHashMap<>();
        private int sequence;

        private StatementContext(String mappedStatementId, SqlCommandType sqlCommandType) {
            this.mappedStatementId = mappedStatementId;
            this.sqlCommandType = sqlCommandType;
        }

        private boolean isMutation() {
            return sqlCommandType == SqlCommandType.UPDATE || sqlCommandType == SqlCommandType.DELETE;
        }

        private String addParam(Object value, Class<?> javaType) {
            String name = PARAM_PREFIX + (sequence++);
            params.put(name, new BoundParam(value, javaType));
            return name;
        }
    }
}
