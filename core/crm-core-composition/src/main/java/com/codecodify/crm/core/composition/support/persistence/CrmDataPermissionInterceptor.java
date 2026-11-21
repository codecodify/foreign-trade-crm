package com.codecodify.crm.core.composition.support.persistence;

import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import com.baomidou.mybatisplus.core.toolkit.PluginUtils;
import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import com.codecodify.crm.core.composition.support.persistence.DeptDataPermissionHandler.BoundParam;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.springframework.security.access.AccessDeniedException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 扩展 MyBatis-Plus {@link DataPermissionInterceptor}：
 * <ol>
 *     <li>禁止通过 {@code @InterceptorIgnore(dataPermission = "true")} 静默绕过数据权限。</li>
 *     <li>在 SQL 解析改写完成后，将处理器登记的 {@code :__crm_dp_N} 命名占位符按出现顺序转为位置 {@code ?}
 *     并同步维护 {@link BoundSql} 的 {@link ParameterMapping} 与附加参数，保证后续分页插件生成的 count SQL 与列表 SQL
 *     共享一致的绑定参数。</li>
 * </ol>
 */
public class CrmDataPermissionInterceptor extends DataPermissionInterceptor {

    private static final String PLACEHOLDER_PREFIX = ":__crm_dp_";

    private final DeptDataPermissionHandler handler;

    public CrmDataPermissionInterceptor(DeptDataPermissionHandler handler) {
        super(handler);
        this.handler = handler;
    }

    @Override
    public void beforeQuery(Executor executor, MappedStatement ms, Object parameter, RowBounds rowBounds,
                            ResultHandler resultHandler, BoundSql boundSql) throws SQLException {
        rejectIgnoreAnnotation(ms.getId());
        Map<String, BoundParam> boundParams;
        handler.beginStatement(ms.getId(), ms.getSqlCommandType());
        try {
            super.beforeQuery(executor, ms, parameter, rowBounds, resultHandler, boundSql);
        } finally {
            boundParams = handler.endStatement();
        }
        applyBoundParameters(ms.getConfiguration(), boundSql, boundParams);
    }

    @Override
    public void beforePrepare(StatementHandler sh, Connection connection, Integer transactionTimeout) {
        PluginUtils.MPStatementHandler mpSh = PluginUtils.mpStatementHandler(sh);
        MappedStatement ms = mpSh.mappedStatement();
        SqlCommandType sct = ms.getSqlCommandType();
        if (sct != SqlCommandType.UPDATE && sct != SqlCommandType.DELETE) {
            return;
        }
        rejectIgnoreAnnotation(ms.getId());
        Map<String, BoundParam> boundParams;
        handler.beginStatement(ms.getId(), sct);
        try {
            super.beforePrepare(sh, connection, transactionTimeout);
        } finally {
            boundParams = handler.endStatement();
        }
        applyBoundParameters(ms.getConfiguration(), sh.getBoundSql(), boundParams);
    }

    private static void rejectIgnoreAnnotation(String mappedStatementId) {
        if (InterceptorIgnoreHelper.willIgnoreDataPermission(mappedStatementId)) {
            throw new AccessDeniedException("禁止通过 @InterceptorIgnore 跳过数据权限拦截：" + mappedStatementId);
        }
    }

    /**
     * 扫描改写后的 SQL（跳过单引号字面量、双引号与反引号标识符及 SQL 注释），
     * 按实际出现顺序重组原始与新增的 {@link ParameterMapping}，并将命名占位符替换为 {@code ?}。
     */
    private static void applyBoundParameters(Configuration configuration, BoundSql boundSql,
                                             Map<String, BoundParam> injectedParams) {
        if (injectedParams.isEmpty()) {
            return;
        }
        String sql = boundSql.getSql();
        List<ParameterMapping> originalMappings = boundSql.getParameterMappings();
        List<ParameterMapping> mergedMappings = new ArrayList<>(originalMappings.size() + injectedParams.size());
        StringBuilder rewritten = new StringBuilder(sql.length());

        int originalIndex = 0;
        int len = sql.length();
        for (int i = 0; i < len; ) {
            char ch = sql.charAt(i);
            // 跳过单引号字符串字面量、双引号与反引号标识符、行注释及块注释，防止误替换内容中的问号或冒号。
            if (ch == '\'' || ch == '"' || ch == '`') {
                int end = scanQuoted(sql, i, ch);
                rewritten.append(sql, i, end);
                i = end;
                continue;
            }
            if (ch == '-' && i + 1 < len && sql.charAt(i + 1) == '-') {
                int newline = sql.indexOf('\n', i + 2);
                int end = newline < 0 ? len : newline + 1;
                rewritten.append(sql, i, end);
                i = end;
                continue;
            }
            if (ch == '/' && i + 1 < len && sql.charAt(i + 1) == '*') {
                int close = sql.indexOf("*/", i + 2);
                int end = close < 0 ? len : close + 2;
                rewritten.append(sql, i, end);
                i = end;
                continue;
            }
            if (ch == '?') {
                if (originalIndex >= originalMappings.size()) {
                    throw new IllegalStateException("数据权限改写后 SQL 参数数量超出原始映射");
                }
                mergedMappings.add(originalMappings.get(originalIndex++));
                rewritten.append('?');
                i++;
                continue;
            }
            if (sql.startsWith(PLACEHOLDER_PREFIX, i)) {
                int digitsStart = i + PLACEHOLDER_PREFIX.length();
                int end = digitsStart;
                while (end < len && Character.isDigit(sql.charAt(end))) {
                    end++;
                }
                if (end > digitsStart && (end == len || !Character.isJavaIdentifierPart(sql.charAt(end)))) {
                    String paramName = sql.substring(i + 1, end);
                    BoundParam param = injectedParams.get(paramName);
                    if (param == null) {
                        throw new IllegalStateException("未找到对应的数据权限绑定参数：" + paramName);
                    }
                    boundSql.setAdditionalParameter(paramName, param.value());
                    mergedMappings.add(new ParameterMapping.Builder(configuration, paramName, param.javaType()).build());
                    rewritten.append('?');
                    i = end;
                    continue;
                }
            }
            rewritten.append(ch);
            i++;
        }

        if (originalIndex != originalMappings.size()) {
            throw new IllegalStateException("数据权限改写后原始 SQL 参数消费数量不匹配：已用 "
                    + originalIndex + "，期望 " + originalMappings.size());
        }
        PluginUtils.MPBoundSql mpBoundSql = PluginUtils.mpBoundSql(boundSql);
        mpBoundSql.sql(rewritten.toString());
        mpBoundSql.parameterMappings(mergedMappings);
    }

    private static int scanQuoted(String sql, int start, char quote) {
        int i = start + 1;
        int len = sql.length();
        while (i < len) {
            char c = sql.charAt(i);
            if (quote == '\'' && c == '\\' && i + 1 < len) {
                i += 2;
                continue;
            }
            if (c == quote) {
                if (i + 1 < len && sql.charAt(i + 1) == quote) {
                    i += 2;
                    continue;
                }
                return i + 1;
            }
            i++;
        }
        return len;
    }
}
