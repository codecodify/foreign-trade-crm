package com.codecodify.crm.core.modules.system.datapermission.adapter.api;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.composition.support.persistence.CrmDataPermissionInterceptor;
import com.codecodify.crm.core.composition.support.persistence.DeptDataPermissionHandler;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.datapermission.application.DataPermissionQueryConfiguration;
import com.codecodify.crm.core.modules.system.datapermission.application.DataPermissionQueryConfiguration.TableDataPermissionRule;
import com.codecodify.crm.core.modules.system.datapermission.application.DataScopeResolver;
import com.codecodify.crm.core.modules.system.datapermission.application.SystemExecutionContext;
import com.codecodify.crm.core.modules.system.role.application.RolePermissionService;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleScopeGrant;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import javax.sql.DataSource;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 真实 MyBatis Configuration + {@link CrmDataPermissionInterceptor} + {@link PaginationInnerInterceptor}
 * 的 SQL 改写与 BoundSql 参数对齐测试。
 */
class DeptDataPermissionInterceptorTest {

    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final RolePermissionService rolePermissionService = mock(RolePermissionService.class);
    private final DeptApi deptApi = mock(DeptApi.class);

    private DataPermissionQueryConfiguration queryConfig;
    private MybatisConfiguration configuration;
    private MybatisPlusInterceptor interceptor;

    @BeforeEach
    void setUp() {
        queryConfig = new DataPermissionQueryConfiguration();
        queryConfig.registerTableRule(new TableDataPermissionRule(
                "crm_customer", "customer", "id", "dept_id", "owner_user_id", "crm:customer:query"));
        queryConfig.registerStatementRule(
                SampleMapper.class.getName() + ".updateCustomer", "crm:customer:update", true);

        var scopeResolver = new DataScopeResolver(rolePermissionService, deptApi);
        var handler = new DeptDataPermissionHandler(queryConfig, currentUserAccessor, scopeResolver);
        interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new CrmDataPermissionInterceptor(handler));
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));

        configuration = new MybatisConfiguration(new Environment("test", new JdbcTransactionFactory(), mock(DataSource.class)));
        configuration.addMapper(SampleMapper.class);
    }

    @Test
    void paginatedSelectInjectsDataScopeAndAlignsBoundSqlParametersForBothCountAndList() throws Throwable {
        LoginUser user = new LoginUser(10L, 100L, Set.of("crm:customer:query"), Set.of("SALES_LEAD"), false);
        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(user));
        when(rolePermissionService.findEffectiveRolesGranting(10L, "crm:customer:query"))
                .thenReturn(List.of(new RoleScopeGrant(5L, "SALES_LEAD", 4)));
        when(deptApi.getChildDeptIds(100L)).thenReturn(Set.of(100L, 101L));

        MappedStatement ms = configuration.getMappedStatement(SampleMapper.class.getName() + ".selectPage");
        Page<Map<String, Object>> page = Page.of(2, 20);
        Map<String, Object> params = Map.of("status", 1, "page", page);
        BoundSql listBoundSql = ms.getBoundSql(params);

        Executor executor = mock(Executor.class);
        when(executor.createCacheKey(any(), any(), any(), any())).thenReturn(new CacheKey());
        when(executor.query(any(), any(), any(), any(), any(), any())).thenReturn(List.of(45L), List.of());

        Method queryMethod = Executor.class.getMethod("query", MappedStatement.class, Object.class,
                RowBounds.class, ResultHandler.class, CacheKey.class, BoundSql.class);
        interceptor.intercept(new Invocation(executor, queryMethod,
                new Object[]{ms, params, RowBounds.DEFAULT, null, new CacheKey(), listBoundSql}));

        ArgumentCaptor<BoundSql> boundSqlCaptor = ArgumentCaptor.forClass(BoundSql.class);
        verify(executor, times(2)).query(any(MappedStatement.class), any(), any(), any(), any(), boundSqlCaptor.capture());
        assertThat(page.getTotal()).isEqualTo(45L);

        // 1) count SQL 与 list SQL 均应带同一组 owner / dept IN / sys_biz_member IN (10, 20) 参数
        BoundSql countBoundSql = boundSqlCaptor.getAllValues().get(0);
        assertThat(countBoundSql.getSql()).contains("COUNT(");
        assertThat(countBoundSql.getSql()).contains("c.owner_user_id = ?");
        assertThat(countBoundSql.getSql()).contains("c.dept_id IN (?, ?)");
        assertThat(countBoundSql.getSql()).contains("EXISTS (SELECT 1 FROM sys_biz_member __crm_bm");
        assertThat(countBoundSql.getSql()).contains("__crm_bm.permission_level IN (10, 20)");
        assertThat(countBoundSql.getParameterMappings()).hasSize(6);
        assertThat(parameterValues(countBoundSql)).containsExactly(1, 10L, 100L, 101L, "customer", 10L);

        // 2) list SQL 由分页插件追加 LIMIT ?,?，所有占位符与映射严格一致
        assertThat(listBoundSql.getSql()).contains("LIMIT ?,?");
        assertThat(listBoundSql.getParameterMappings()).hasSize(8);
        assertThat(parameterValues(listBoundSql)).containsExactly(1, 10L, 100L, 101L, "customer", 10L, 20L, 20L);
    }

    @Test
    void updateInjectsWriteLevelOnlyAndPreservesLiteralsContainingQuestionOrPlaceholderText() throws Throwable {
        LoginUser user = new LoginUser(10L, null, Set.of("crm:customer:update"), Set.of("SALES"), false);
        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(user));
        when(rolePermissionService.findEffectiveRolesGranting(10L, "crm:customer:update"))
                .thenReturn(List.of(new RoleScopeGrant(6L, "SALES", 5)));

        MappedStatement ms = configuration.getMappedStatement(SampleMapper.class.getName() + ".updateCustomer");
        Map<String, Object> params = Map.of("id", 888L, "name", "新客户");
        BoundSql boundSql = ms.getBoundSql(params);

        // 利用 RoutingStatementHandler 模拟 MyBatis 运行时委派结构，验证 CrmDataPermissionInterceptor.beforePrepare
        var handler = new DeptDataPermissionHandler(queryConfig, currentUserAccessor,
                new DataScopeResolver(rolePermissionService, deptApi));
        var dpInterceptor = new CrmDataPermissionInterceptor(handler);
        var shImpl = new org.apache.ibatis.executor.statement.RoutingStatementHandler(
                mock(Executor.class), ms, params, RowBounds.DEFAULT, null, boundSql);

        dpInterceptor.beforePrepare(shImpl, mock(java.sql.Connection.class), 10);

        String rewritten = boundSql.getSql();
        assertThat(rewritten).contains("'keep?literal:__crm_dp_0'");
        assertThat(rewritten).contains("crm_customer.owner_user_id = ?");
        assertThat(rewritten).contains("__crm_bm.permission_level = 10");
        assertThat(rewritten).doesNotContain("IN ()");
        assertThat(boundSql.getParameterMappings()).hasSize(5);
        assertThat(boundSql.getParameterMappings().get(0).getProperty()).isEqualTo("name");
        assertThat(boundSql.getParameterMappings().get(1).getProperty()).isEqualTo("id");
        assertThat(boundSql.getAdditionalParameter(boundSql.getParameterMappings().get(2).getProperty())).isEqualTo(10L);
        assertThat(boundSql.getAdditionalParameter(boundSql.getParameterMappings().get(3).getProperty())).isEqualTo("customer");
        assertThat(boundSql.getAdditionalParameter(boundSql.getParameterMappings().get(4).getProperty())).isEqualTo(10L);
    }

    @Test
    void exemptedTableSkipsAndUnregisteredOrUnauthenticatedOrIgnoreAnnotationFailClosed() throws Throwable {
        MappedStatement userMs = configuration.getMappedStatement(SampleMapper.class.getName() + ".selectUser");
        BoundSql userBoundSql = userMs.getBoundSql(Map.of("id", 1L));
        String originalUserSql = userBoundSql.getSql();

        Executor executor = mock(Executor.class);
        Method queryMethod = Executor.class.getMethod("query", MappedStatement.class, Object.class,
                RowBounds.class, ResultHandler.class, CacheKey.class, BoundSql.class);

        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.empty());
        interceptor.intercept(new Invocation(executor, queryMethod,
                new Object[]{userMs, Map.of("id", 1L), RowBounds.DEFAULT, null, new CacheKey(), userBoundSql}));
        assertThat(userBoundSql.getSql()).isEqualTo(originalUserSql);

        // 未登记表拒绝访问
        MappedStatement unregMs = configuration.getMappedStatement(SampleMapper.class.getName() + ".selectUnregistered");
        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(1L, 100L, Set.of("crm:customer:query"), Set.of("BOSS"), false)));
        assertThatThrownBy(() -> interceptor.intercept(new Invocation(executor, queryMethod,
                new Object[]{unregMs, Map.of("id", 1L), RowBounds.DEFAULT, null, new CacheKey(), unregMs.getBoundSql(Map.of("id", 1L))})))
                .isInstanceOf(AccessDeniedException.class);

        // 未登录访问受保护表拒绝；显式 SystemExecutionContext 才放行
        MappedStatement custMs = configuration.getMappedStatement(SampleMapper.class.getName() + ".selectPage");
        Map<String, Object> custParams = Map.of("status", 1, "page", Page.of(1, 10));
        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.empty());
        assertThatThrownBy(() -> interceptor.intercept(new Invocation(executor, queryMethod,
                new Object[]{custMs, custParams, RowBounds.DEFAULT, null, new CacheKey(), custMs.getBoundSql(custParams)})))
                .isInstanceOf(AccessDeniedException.class);

        BoundSql sysBoundSql = custMs.getBoundSql(custParams);
        when(executor.query(any(), any(), any(), any(), any(), any())).thenReturn(List.of(1L));
        SystemExecutionContext.runWithBypass(Set.of("customer"), () -> {
            try {
                interceptor.intercept(new Invocation(executor, queryMethod,
                        new Object[]{custMs, custParams, RowBounds.DEFAULT, null, new CacheKey(), sysBoundSql}));
            } catch (Throwable t) {
                throw new RuntimeException(t);
            }
        });

        // 禁止 @InterceptorIgnore 跳过数据权限
        MappedStatement ignoreMs = configuration.getMappedStatement(SampleMapper.class.getName() + ".selectWithIgnore");
        assertThatThrownBy(() -> interceptor.intercept(new Invocation(executor, queryMethod,
                new Object[]{ignoreMs, Map.of("id", 1L), RowBounds.DEFAULT, null, new CacheKey(), ignoreMs.getBoundSql(Map.of("id", 1L))})))
                .isInstanceOf(AccessDeniedException.class);
    }

    private static List<Object> parameterValues(BoundSql boundSql) {
        return boundSql.getParameterMappings().stream()
                .map(pm -> readParamValue(boundSql, pm))
                .toList();
    }

    @SuppressWarnings("unchecked")
    private static Object readParamValue(BoundSql boundSql, ParameterMapping mapping) {
        String property = mapping.getProperty();
        if (boundSql.hasAdditionalParameter(property)) {
            return boundSql.getAdditionalParameter(property);
        }
        return ((Map<String, Object>) boundSql.getParameterObject()).get(property);
    }

    interface SampleMapper {
        @Select("SELECT id, name FROM crm_customer c WHERE c.status = #{status} AND c.deleted_millis = 0 ORDER BY c.id")
        List<Map<String, Object>> selectPage(Page<Map<String, Object>> page, @Param("status") int status);

        @Update("UPDATE crm_customer SET remark = 'keep?literal:__crm_dp_0', name = #{name} WHERE id = #{id}")
        int updateCustomer(@Param("id") long id, @Param("name") String name);

        @Delete("DELETE FROM crm_customer WHERE id = #{id}")
        int deleteCustomer(@Param("id") long id);

        @Select("SELECT id, nickname FROM sys_user WHERE id = #{id}")
        Map<String, Object> selectUser(@Param("id") long id);

        @Select("SELECT id FROM crm_unregistered WHERE id = #{id}")
        Long selectUnregistered(@Param("id") long id);

        @InterceptorIgnore(dataPermission = "true")
        @Select("SELECT id FROM crm_customer WHERE id = #{id}")
        Long selectWithIgnore(@Param("id") long id);
    }
}
