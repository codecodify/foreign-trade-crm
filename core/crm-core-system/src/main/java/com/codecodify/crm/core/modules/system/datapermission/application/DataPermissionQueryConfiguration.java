package com.codecodify.crm.core.modules.system.datapermission.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 数据权限表规则、MappedStatement 覆盖与显式豁免登记中心。
 * <p>采用默认拦截（fail-closed）策略：既未登记数据权限规则、又未写明豁免理由的表将被直接拦截。
 */
@Component
public class DataPermissionQueryConfiguration {

    private static final Pattern SQL_IDENTIFIER_PATTERN = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");

    private final Map<String, TableDataPermissionRule> tableRules = new ConcurrentHashMap<>();
    private final Map<String, StatementPermissionRule> statementRules = new ConcurrentHashMap<>();
    private final Map<String, String> exemptedTables = new ConcurrentHashMap<>();
    private final Map<String, String> exemptedStatements = new ConcurrentHashMap<>();

    public DataPermissionQueryConfiguration() {
        registerDefaultSystemExemptions();
    }

    private void registerDefaultSystemExemptions() {
        exemptTable("sys_dept", "系统部门组织树基础元数据，全模块共享组织层级视图");
        exemptTable("sys_user", "系统员工档案表，认证鉴权、部门校验及下拉选人需读取全公司账号，不按业务客户范围过滤");
        exemptTable("sys_user_token", "用户会话令牌表，按当前登录态令牌哈希与用户主键精确访问");
        exemptTable("sys_login_log", "系统登录审计日志表，由功能权限 system:login-log:query 统一控制分页查看");
        exemptTable("sys_role", "RBAC 角色定义表，属于平台全局权限配置数据");
        exemptTable("sys_menu", "RBAC 菜单与按钮权限树定义表，属于平台全局权限配置数据");
        exemptTable("sys_user_role", "用户与角色关联关系表，仅供认证鉴权与角色授权逻辑读取");
        exemptTable("sys_role_menu", "角色与菜单权限关联关系表，仅供鉴权与权限分配逻辑读取");
        exemptTable("sys_role_dept", "角色自定义部门数据范围配置表，供角色管理和数据范围解析内部使用");
        exemptTable("sys_biz_member", "业务记录协作成员表，作为成员 EXISTS 子查询基础表，仅由权限接口校验后写入");
        exemptTable("sys_currency_config", "企业币种设置单行配置表，全公司共享，由 system:currency:* 功能权限控制查看与维护");
        exemptTable("sys_currency_rate", "固定汇率表，随企业币种设置整体维护，由 system:currency:* 功能权限控制查看与维护");
        exemptTable("sys_company_profile", "企业抬头单行配置表，全公司共享，登录可查供报价/PI 打印，维护受 system:company:update 控制");
        exemptTable("sys_company_bank_account", "企业收款银行账户表，全公司共享，随企业抬头配置整体维护");
    }

    /** 登记一张受数据权限保护的业务表及其默认查询权限串。 */
    public void registerTableRule(TableDataPermissionRule rule) {
        if (rule == null) {
            throw new InvalidParameterException("数据权限表规则不能为空");
        }
        String table = normalizeTableName(rule.tableName());
        if (exemptedTables.containsKey(table)) {
            throw new IllegalStateException("表 " + table + " 已登记豁免，不能重复登记为数据权限业务表");
        }
        tableRules.put(table, rule.normalized(table));
    }

    /** 为特定 MyBatis MappedStatement 指定覆盖权限串及（可选）显式读写模式。 */
    public void registerStatementRule(String mappedStatementId, String permission, Boolean writeMode) {
        if (mappedStatementId == null || mappedStatementId.isBlank()) {
            throw new InvalidParameterException("mappedStatementId 不能为空");
        }
        if (permission == null || permission.isBlank()) {
            throw new InvalidParameterException("覆盖权限串不能为空");
        }
        String normalizedId = mappedStatementId.trim();
        if (exemptedStatements.containsKey(normalizedId)) {
            throw new IllegalStateException("MappedStatement " + normalizedId + " 已登记豁免，不能重复登记权限规则");
        }
        statementRules.put(normalizedId, new StatementPermissionRule(permission.trim(), writeMode));
    }

    /**
     * 为特定 MyBatis MappedStatement 显式登记语句级豁免原因（如按主键单条读取后由应用层调用 DataPermissionApi 校验，
     * 或跨模块 API 按主键精确读取）。
     */
    public void exemptStatement(String mappedStatementId, String reason) {
        if (mappedStatementId == null || mappedStatementId.isBlank()) {
            throw new InvalidParameterException("mappedStatementId 不能为空");
        }
        if (reason == null || reason.isBlank()) {
            throw new InvalidParameterException("豁免语句数据权限必须写明理由");
        }
        String normalizedId = mappedStatementId.trim();
        if (statementRules.containsKey(normalizedId)) {
            throw new IllegalStateException("MappedStatement " + normalizedId + " 已登记权限规则，禁止再改为豁免");
        }
        exemptedStatements.put(normalizedId, reason.trim());
    }

    /** 判断指定 MappedStatement 是否在显式语句豁免清单中。 */
    public boolean isStatementExempted(String mappedStatementId) {
        if (mappedStatementId == null || mappedStatementId.isBlank()) {
            return false;
        }
        return exemptedStatements.containsKey(mappedStatementId.trim());
    }

    /** 显式登记豁免原因；若表已作为业务表登记则拒绝覆盖豁免，防止绕过约束。 */
    public void exemptTable(String tableName, String reason) {
        String table = normalizeTableName(tableName);
        if (reason == null || reason.isBlank()) {
            throw new InvalidParameterException("豁免数据权限必须写明理由");
        }
        if (tableRules.containsKey(table)) {
            throw new IllegalStateException("表 " + table + " 已登记数据权限规则，禁止再改为豁免");
        }
        exemptedTables.put(table, reason.trim());
    }

    /** 判断指定表是否在显式豁免清单中。 */
    public boolean isExempted(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            return false;
        }
        return exemptedTables.containsKey(normalizeTableName(tableName));
    }

    /** 查找表级数据权限规则。 */
    public Optional<TableDataPermissionRule> findTableRule(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(tableRules.get(normalizeTableName(tableName)));
    }

    /** 查找语句级覆盖配置。 */
    public Optional<StatementPermissionRule> findStatementRule(String mappedStatementId) {
        if (mappedStatementId == null || mappedStatementId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(statementRules.get(mappedStatementId.trim()));
    }

    /** 解析当前 MappedStatement 生效的功能权限串。 */
    public String resolvePermission(String mappedStatementId, TableDataPermissionRule tableRule) {
        return findStatementRule(mappedStatementId)
                .map(StatementPermissionRule::permission)
                .orElseGet(tableRule::requiredQueryPermission);
    }

    /** 判断当前 MappedStatement 是否按写模式匹配成员权限级别（permission_level = 10）。 */
    public boolean isWriteOperation(String mappedStatementId, boolean sqlIsMutation) {
        return findStatementRule(mappedStatementId)
                .map(StatementPermissionRule::writeMode)
                .orElse(sqlIsMutation);
    }

    /** 返回当前已登记的豁免表与理由只读视图。 */
    public Map<String, String> exemptedReasons() {
        return Map.copyOf(exemptedTables);
    }

    /** 返回当前已登记的业务表规则只读视图。 */
    public Map<String, TableDataPermissionRule> registeredTableRules() {
        return Map.copyOf(tableRules);
    }

    /** 规范化表名：去引号/反引号、若含库名限定则取表名并转小写。 */
    public static String normalizeTableName(String rawTableName) {
        if (rawTableName == null || rawTableName.isBlank()) {
            throw new InvalidParameterException("表名不能为空");
        }
        String stripped = rawTableName.trim()
                .replace("`", "")
                .replace("\"", "");
        int dot = stripped.lastIndexOf('.');
        if (dot >= 0) {
            stripped = stripped.substring(dot + 1);
        }
        String normalized = stripped.trim().toLowerCase(Locale.ROOT);
        if (!SQL_IDENTIFIER_PATTERN.matcher(normalized).matches()) {
            throw new InvalidParameterException("非法表名：" + rawTableName);
        }
        return normalized;
    }

    private static String normalizeOptionalColumn(String column, String fieldName) {
        if (column == null || column.isBlank()) {
            return null;
        }
        String trimmed = column.trim();
        if (!SQL_IDENTIFIER_PATTERN.matcher(trimmed).matches()) {
            throw new InvalidParameterException("非法列名 " + fieldName + "：" + column);
        }
        return trimmed;
    }

    /**
     * 业务表数据权限规则。
     *
     * @param tableName               物理表名
     * @param bizType                 协作业务类型（用于 EXISTS 匹配 sys_biz_member，可为空）
     * @param idColumn                业务主键列名（配置 bizType 时必填）
     * @param deptColumn              所属部门列名（如 dept_id，可为空）
     * @param ownerColumn             负责人列名（如 owner_user_id，可为空）
     * @param requiredQueryPermission 默认所需功能权限串
     */
    public record TableDataPermissionRule(
            String tableName,
            String bizType,
            String idColumn,
            String deptColumn,
            String ownerColumn,
            String requiredQueryPermission) {

        public TableDataPermissionRule {
            tableName = normalizeTableName(tableName);
            if (requiredQueryPermission == null || requiredQueryPermission.isBlank()) {
                throw new InvalidParameterException("requiredQueryPermission 不能为空");
            }
            bizType = (bizType == null || bizType.isBlank()) ? null : bizType.trim();
            if (bizType != null && bizType.length() > 32) {
                throw new InvalidParameterException("bizType 长度不能超过 32");
            }
            idColumn = normalizeOptionalColumn(idColumn, "idColumn");
            deptColumn = normalizeOptionalColumn(deptColumn, "deptColumn");
            ownerColumn = normalizeOptionalColumn(ownerColumn, "ownerColumn");
            if (bizType != null && idColumn == null) {
                throw new InvalidParameterException("配置了 bizType 时必须指定 idColumn");
            }
            if (deptColumn == null && ownerColumn == null && bizType == null) {
                throw new InvalidParameterException("至少需配置 ownerColumn、deptColumn 或 bizType 中的一项");
            }
            requiredQueryPermission = requiredQueryPermission.trim();
        }

        private TableDataPermissionRule normalized(String normalizedTableName) {
            return new TableDataPermissionRule(
                    normalizedTableName, bizType, idColumn, deptColumn, ownerColumn, requiredQueryPermission);
        }
    }

    /**
     * MappedStatement 级别权限覆盖规则。
     *
     * @param permission 功能权限串
     * @param writeMode  是否强制按写模式校验协作成员；null 时按 SQL 语句类型判定
     */
    public record StatementPermissionRule(String permission, Boolean writeMode) {
        public StatementPermissionRule {
            if (permission == null || permission.isBlank()) {
                throw new InvalidParameterException("statement 权限串不能为空");
            }
            permission = permission.trim();
        }
    }
}
