package com.codecodify.crm.core.composition.support.persistence;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.CustomerMapper;
import com.codecodify.crm.core.modules.system.datapermission.application.DataPermissionQueryConfiguration;
import com.codecodify.crm.core.modules.system.datapermission.application.DataPermissionQueryConfiguration.TableDataPermissionRule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Lazy;

@Configuration(proxyBeanMethods = false)
@Import(DeptDataPermissionHandler.class)
public class MybatisPlusConfiguration {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(@Lazy DeptDataPermissionHandler dataPermissionHandler,
                                                         DataPermissionQueryConfiguration queryConfiguration) {
        registerCustomerDataPermissionRules(queryConfiguration);
        var interceptor = new MybatisPlusInterceptor();
        // 数据权限拦截器必须置于分页拦截器之前，确保 count 与列表查询均受行级权限约束
        interceptor.addInnerInterceptor(new CrmDataPermissionInterceptor(dataPermissionHandler));
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }

    /** 登记客户与联系人表的行级数据权限规则、写操作权限覆盖与按主键精确访问语句规则。 */
    public static void registerCustomerDataPermissionRules(DataPermissionQueryConfiguration queryConfiguration) {
        queryConfiguration.registerTableRule(new TableDataPermissionRule(
                "crm_customer",
                "customer",
                "id",
                "dept_id",
                "owner_user_id",
                "customer:customer:query"));
        queryConfiguration.exemptTable(
                "crm_contact",
                "客户联系人子表通过 customer_id 归属主表 crm_customer，由应用层先对所属客户执行读写数据权限校验后访问");

        String customerMapper = CustomerMapper.class.getName();
        queryConfiguration.registerStatementRule(
                customerMapper + ".update",
                "customer:customer:update",
                true);
        queryConfiguration.exemptStatement(
                customerMapper + ".selectByIdForUpdate",
                "按主键加行锁读取单条客户，由应用层区分不存在、公海只读与 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                customerMapper + ".selectRawById",
                "按主键读取单条客户，由应用层区分不存在、公海详情权限与私海 DataPermissionApi 读权限校验，以及跨模块 CustomerApi 查询");
        queryConfiguration.exemptStatement(
                customerMapper + ".selectRawByIds",
                "按主键集合批量读取客户档案，仅供跨模块 CustomerApi.getCustomers 关联查询使用");
        queryConfiguration.exemptStatement(
                customerMapper + ".updateSystemStateById",
                "供跨模块 CustomerApi 在加锁确认后回写成交状态与跟进时刻");
        queryConfiguration.exemptStatement(
                customerMapper + ".logicalDeleteWithAudit",
                "按主键逻辑删除单条客户，调用前已由应用层加行锁并完成 DataPermissionApi 写权限与关联引用校验");
    }
}
