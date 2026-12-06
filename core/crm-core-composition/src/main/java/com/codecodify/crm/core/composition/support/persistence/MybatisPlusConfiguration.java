package com.codecodify.crm.core.composition.support.persistence;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.codecodify.crm.core.modules.activity.task.infrastructure.persistence.ActivityTaskMapper;
import com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence.CustomerBlacklistMapper;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.CustomerMapper;
import com.codecodify.crm.core.modules.inquiry.inbox.infrastructure.persistence.InquiryMapper;
import com.codecodify.crm.core.modules.lead.lead.infrastructure.persistence.LeadMapper;
import com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence.OpportunityMapper;
import com.codecodify.crm.core.modules.order.contract.infrastructure.persistence.OrderMapper;
import com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence.QuotationMapper;
import com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence.ReceiptMapper;
import com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence.ReceiptPlanMapper;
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
        queryConfiguration.exemptStatement(
                customerMapper + ".claimFromPoolConditionally",
                "公海客户领取或主管分配条件更新，SQL 已强制限定 owner_user_id IS NULL，并由应用层校验公海资格与额度");
        queryConfiguration.exemptStatement(
                customerMapper + ".putBackToPoolById",
                "私海客户退回或自动回收进公海，调用前已加行锁并由应用层完成 DataPermissionApi 写权限或系统后台回收校验");
        queryConfiguration.exemptStatement(
                customerMapper + ".updateLockStatusById",
                "私海客户锁定与解锁，调用前已加行锁并由应用层完成 DataPermissionApi 写权限与锁定额度校验");
        queryConfiguration.exemptStatement(
                customerMapper + ".countActivePrivateByOwner",
                "统计指定负责人名下私海客户持有数量，仅供建档、领取与分配额度校验使用");
        queryConfiguration.exemptStatement(
                customerMapper + ".countActiveLockedByOwner",
                "统计指定负责人名下已锁定私海客户数量，仅供锁定上限额度校验使用");
        queryConfiguration.exemptStatement(
                customerMapper + ".countPoolCustomers",
                "公海客户分页总数统计，SQL 已强制限定 owner_user_id IS NULL，由 customer:pool:query 功能权限保护");
        queryConfiguration.exemptStatement(
                customerMapper + ".selectPoolCustomers",
                "公海客户分页列表查询，SQL 已强制限定 owner_user_id IS NULL，由 customer:pool:query 功能权限与强制脱敏保护");
        queryConfiguration.exemptStatement(
                customerMapper + ".selectRecycleCandidates",
                "后台自动回收超期私海客户候选扫描，仅供 CustomerApi.recycleExpiredCustomers 在系统执行上下文中调用");
        queryConfiguration.exemptStatement(
                customerMapper + ".selectActivePrivateByOwner",
                "按明确负责人 ID 查询本人名下私海客户，仅供跨模块提醒中心统计当前登录用户本人待联系与从未跟进客户使用");
        queryConfiguration.exemptStatement(
                customerMapper + ".transferOwnerById",
                "私海客户转移负责人，调用前已按 ID 升序加行锁并完成 customer:customer:transfer 负责人或上级主管范围校验");
        queryConfiguration.exemptStatement(
                customerMapper + ".updateMergedTargetById",
                "主管客户合并更新保留主客户，调用前已按 ID 升序加行锁并完成 customer:customer:merge 负责人或上级主管范围校验");

        queryConfiguration.exemptTable(
                "crm_customer_pool_config",
                "客户公海与私海额度规则全局单行配置表，由 customer:pool-config:* 功能权限与 BOSS 角色控制");
        queryConfiguration.exemptTable(
                "crm_customer_owner_record",
                "客户归属变更历史流水表，写入跟随客户归属事务，读取前已由应用层对所属客户完成公海或私海读权限校验");
        queryConfiguration.exemptTable(
                "crm_customer_claim_log",
                "公海月度领取计数流水表，仅供公海领取事务记录与月度领取额度统计使用");

        queryConfiguration.exemptTable(
                "crm_customer_blacklist",
                "客户建档黑名单全局规则表，由功能权限统一控制维护与全公司建档拦截");
        String blacklistMapper = CustomerBlacklistMapper.class.getName();
        queryConfiguration.exemptStatement(
                blacklistMapper + ".selectCustomerExactMatches",
                "全公司客户跨权限精确查重只读查询，仅返回脱敏摘要所需的客户 ID、名称与归属负责人");
        queryConfiguration.exemptStatement(
                blacklistMapper + ".selectCustomerExactMatchesForUpdate",
                "建档与编辑写事务内全公司客户精确查重加锁查询，防止并发撞单建档");
        queryConfiguration.exemptStatement(
                blacklistMapper + ".selectContactExactMatches",
                "全公司联系人跨权限精确查重只读查询，匹配值在应用层强制按 ALWAYS_MASKED 打码输出");
        queryConfiguration.exemptStatement(
                blacklistMapper + ".selectContactExactMatchesForUpdate",
                "建档与编辑写事务内全公司联系人精确查重加锁查询，防止并发撞单");
        queryConfiguration.exemptStatement(
                blacklistMapper + ".selectFuzzyCompanyMatches",
                "全公司客户名称模糊相似查重只读查询，仅返回脱敏摘要");

        queryConfiguration.exemptTable(
                "crm_follow_up",
                "销售跟进记录表通过 customer_id 或关联单据归属，由应用层先对所属客户执行读写数据权限或作者/主管权限校验后访问");
        queryConfiguration.registerTableRule(new TableDataPermissionRule(
                "crm_activity_task",
                "activity_task",
                "id",
                "dept_id",
                "assignee_user_id",
                "activity:task:query"));

        String taskMapper = ActivityTaskMapper.class.getName();
        queryConfiguration.registerStatementRule(
                taskMapper + ".update",
                "activity:task:update",
                true);
        queryConfiguration.exemptStatement(
                taskMapper + ".selectByIdForUpdate",
                "按主键加行锁读取单条待办任务，由应用层区分不存在与执行人/上级主管写权限校验");
        queryConfiguration.exemptStatement(
                taskMapper + ".selectRawById",
                "按主键读取单条待办任务，由应用层区分不存在与 DataPermissionApi 读权限校验");
        queryConfiguration.exemptStatement(
                taskMapper + ".logicalDeleteWithAudit",
                "按主键逻辑删除单条待办任务，调用前已加行锁并完成执行人或上级主管删除权限校验");
        queryConfiguration.exemptStatement(
                taskMapper + ".transferPendingTasksByCustomer",
                "客户转移事务内级联移交该客户下原负责人的未完成待办任务，调用前已由客户转移服务完成转移权限校验");
        queryConfiguration.exemptStatement(
                taskMapper + ".rebindCustomerTasks",
                "主管客户合并事务内将被合并源客户的待办任务归并至保留主客户，调用前已由客户合并服务完成合并权限校验");
        queryConfiguration.exemptStatement(
                taskMapper + ".selectActiveIdByCustomerIdForUpdate",
                "删除客户前加锁查询该客户名下是否仍有待办任务，须跨行级范围判断，调用前已由应用层持有客户行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                taskMapper + ".selectActiveIdByBizForUpdate",
                "删除线索或商机前加锁查询该单据名下是否仍有待办任务，须跨行级范围判断，调用前已由应用层持有单据行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                taskMapper + ".countPendingByAssigneeAndDueWindow",
                "按明确执行人 ID 统计本人今日待办或逾期未完成待办数量，仅供提醒中心汇总当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                taskMapper + ".selectPendingByAssigneeAndDueWindow",
                "按明确执行人 ID 分页查询本人今日待办或逾期未完成待办明细，仅供提醒中心查询当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                taskMapper + ".countPendingByAssignee",
                "按明确执行人 ID 统计待处理任务条数，仅供具备 system:user:handover 权限的离职交接预览使用");
        queryConfiguration.exemptStatement(
                taskMapper + ".reassignPendingByAssignee",
                "离职工作一键交接事务内全量移交离职员工名下的待处理任务，调用前已由系统服务校验 system:user:handover 权限");

        queryConfiguration.exemptTable(
                "crm_product_category",
                "产品分类全局主数据表，由 product:category:* 功能权限统一控制访问与维护");
        queryConfiguration.exemptTable(
                "crm_product",
                "外贸产品档案全局主数据表，由 product:product:* 功能权限控制，底价与成本价由 product:price:view-cost 权限隔离");
        queryConfiguration.exemptTable(
                "crm_product_price_tier",
                "产品数量价格阶梯主数据子表，随所属产品档案统一由 product:product:* 功能权限控制");

        queryConfiguration.registerTableRule(new TableDataPermissionRule(
                "crm_lead",
                "lead",
                "id",
                "dept_id",
                "owner_user_id",
                "lead:lead:query"));
        String leadMapper = LeadMapper.class.getName();
        queryConfiguration.exemptStatement(
                leadMapper + ".selectRawById",
                "按主键读取单条线索，由应用层区分不存在与 DataPermissionApi 读权限校验，以及跨模块 LeadApi 查询");
        queryConfiguration.exemptStatement(
                leadMapper + ".selectByIdForUpdate",
                "按主键加行锁读取单条线索，由应用层区分不存在与 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                leadMapper + ".update",
                "按主键更新已加行锁的线索，调用前已由应用层按具体动作（update/transform/disqualify/reopen/transfer）完成 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                leadMapper + ".logicalDeleteWithAudit",
                "按主键逻辑删除单条未转化线索，调用前已加行锁并由应用层完成 DataPermissionApi 写权限与未转化状态校验");
        queryConfiguration.exemptStatement(
                leadMapper + ".selectActiveIdByCustomerForUpdate",
                "删除客户前加锁查询该客户名下是否仍有线索，须跨行级范围判断，调用前已由应用层持有客户行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                leadMapper + ".rebindCustomerLeads",
                "主管客户合并事务内将被合并源客户的线索归并至保留主客户，须跨行级范围更新，调用前已由客户合并服务完成合并权限校验");
        queryConfiguration.exemptStatement(
                leadMapper + ".countActiveByOwner",
                "按明确负责人 ID 统计跟进中线索条数，仅供具备 system:user:handover 权限的离职交接预览使用");
        queryConfiguration.exemptStatement(
                leadMapper + ".reassignActiveByOwner",
                "离职工作一键交接事务内全量移交离职员工名下的跟进中线索，调用前已由系统服务校验 system:user:handover 权限");

        queryConfiguration.registerTableRule(new TableDataPermissionRule(
                "crm_inquiry",
                "inquiry",
                "id",
                "dept_id",
                "owner_user_id",
                "inquiry:inquiry:query"));
        String inquiryMapper = InquiryMapper.class.getName();
        queryConfiguration.exemptStatement(
                inquiryMapper + ".selectRawById",
                "按主键读取单条询盘，由应用层区分不存在、待分配池读权限与已分配 DataPermissionApi 读权限校验");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".selectByIdForUpdate",
                "按主键加行锁读取单条询盘，由应用层区分不存在、待分配池抢单与 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".update",
                "按主键更新已加行锁的询盘，调用前已由应用层按具体动作（classify/assign/reply/convert/unlink/ignore/restore）完成权限校验");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".claimPendingInquiryConditionally",
                "公共待领询盘池原子条件更新抢单，SQL 已强制限定 status = 2 AND owner_user_id IS NULL，并由应用层校验抢单资格与额度");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".countPendingReplyByOwner",
                "按明确负责人 ID 统计本人名下待首次回复询盘数量，仅供待领池抢单上限校验使用");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".countPendingPoolInquiries",
                "公共待领询盘抢单池总数统计，SQL 已强制限定 status = 2 AND owner_user_id IS NULL，由 inquiry:inquiry:query 功能权限保护");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".selectPendingPoolInquiries",
                "公共待领询盘抢单池分页列表查询，SQL 已强制限定 status = 2 AND owner_user_id IS NULL，由 inquiry:inquiry:query 功能权限保护");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".countSlaWarningByOwner",
                "按明确负责人 ID 统计本人名下首响 SLA 即将到期或已超时询盘数量，仅供提醒中心查询当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".selectSlaWarningByOwner",
                "按明确负责人 ID 分页查询本人名下首响 SLA 即将到期或已超时询盘明细，仅供提醒中心查询当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".logicalDeleteWithAudit",
                "按主键逻辑删除单条未转化询盘，调用前已加行锁并由应用层完成权限与未转化状态校验");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".selectActiveIdByCustomerForUpdate",
                "删除客户前加锁查询该客户名下是否仍有询盘，须跨行级范围判断，调用前已由应用层持有客户行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".selectActiveIdByProductForUpdate",
                "删除产品前加锁查询该产品是否仍被询盘引用，须跨行级范围判断，调用前已由应用层持有产品行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".selectActiveIdByLeadForUpdate",
                "删除线索前加锁查询该线索是否仍被询盘引用，须跨行级范围判断，调用前已由应用层持有线索行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".rebindCustomerInquiries",
                "主管客户合并事务内将被合并源客户的询盘归并至保留主客户，须跨行级范围更新，调用前已由客户合并服务完成合并权限校验");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".countActiveByOwner",
                "按明确负责人 ID 统计进行中询盘条数，仅供具备 system:user:handover 权限的离职交接预览使用");
        queryConfiguration.exemptStatement(
                inquiryMapper + ".reassignActiveByOwner",
                "离职工作一键交接事务内全量移交离职员工名下的进行中询盘，调用前已由系统服务校验 system:user:handover 权限");

        queryConfiguration.registerTableRule(new TableDataPermissionRule(
                "crm_opportunity",
                "opportunity",
                "id",
                "dept_id",
                "owner_user_id",
                "opportunity:opportunity:query"));
        queryConfiguration.exemptTable(
                "crm_opportunity_item",
                "商机意向产品明细子表通过 opportunity_id 归属主表 crm_opportunity，由应用层先对所属商机执行读写数据权限校验后访问");
        String opportunityMapper = OpportunityMapper.class.getName();
        queryConfiguration.exemptStatement(
                opportunityMapper + ".selectRawById",
                "按主键读取单条商机，由应用层区分不存在与 DataPermissionApi 读权限校验，以及跨模块 OpportunityApi 查询");
        queryConfiguration.exemptStatement(
                opportunityMapper + ".selectByIdForUpdate",
                "按主键加行锁读取单条商机，由应用层区分不存在与 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                opportunityMapper + ".update",
                "按主键更新已加行锁的商机，调用前已由应用层按具体动作（update/advanceStage/reopen/transfer）完成 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                opportunityMapper + ".transferOpenByCustomer",
                "客户转移事务内级联移交该客户名下原负责人的进行中商机，调用前已由客户转移服务完成转移权限校验");
        queryConfiguration.exemptStatement(
                opportunityMapper + ".rebindCustomerOpportunities",
                "主管客户合并事务内将被合并源客户的商机归并至保留主客户，调用前已由客户合并服务完成合并权限校验");
        queryConfiguration.exemptStatement(
                opportunityMapper + ".countStagnantByOwner",
                "按明确负责人 ID 统计本人名下停滞超期商机数量，仅供提醒中心查询当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                opportunityMapper + ".selectStagnantByOwner",
                "按明确负责人 ID 分页查询本人名下停滞超期商机明细，仅供提醒中心查询当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                opportunityMapper + ".logicalDeleteWithAudit",
                "按主键逻辑删除单条商机，调用前已加行锁并由应用层完成 DataPermissionApi 写权限与下游引用校验");
        queryConfiguration.exemptStatement(
                opportunityMapper + ".selectActiveIdByCustomerIdForUpdate",
                "删除客户前加锁查询该客户名下是否仍有商机，须跨行级范围判断，调用前已由应用层持有客户行锁并完成删除权限校验");

        queryConfiguration.registerTableRule(new TableDataPermissionRule(
                "crm_quotation",
                "quotation",
                "id",
                "dept_id",
                "owner_user_id",
                "quotation:quotation:query"));
        queryConfiguration.exemptTable(
                "crm_quotation_item",
                "报价单产品明细子表通过 quotation_id 归属主表 crm_quotation，由应用层先对所属报价单执行读写数据权限校验后访问");
        String quotationMapper = QuotationMapper.class.getName();
        queryConfiguration.exemptStatement(
                quotationMapper + ".selectRawById",
                "按主键读取单条报价单，由应用层区分不存在与 DataPermissionApi 读权限校验，以及跨模块 QuotationApi 查询");
        queryConfiguration.exemptStatement(
                quotationMapper + ".selectByIdForUpdate",
                "按主键加行锁读取单条报价单，由应用层区分不存在与 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                quotationMapper + ".update",
                "按主键更新已加行锁的报价单，调用前已由应用层按具体动作（update/submit/approve/reject/withdraw/send/confirm/convertToPi）完成 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                quotationMapper + ".transferByCustomer",
                "客户转移事务内级联移交该客户名下原负责人的报价单，调用前已由客户转移服务完成转移权限校验");
        queryConfiguration.exemptStatement(
                quotationMapper + ".rebindCustomerQuotations",
                "主管客户合并事务内将被合并源客户的报价单归并至保留主客户，调用前已由客户合并服务完成合并权限校验");
        queryConfiguration.exemptStatement(
                quotationMapper + ".countExpiringByOwner",
                "按明确负责人 ID 统计本人名下即将到期或已过期报价单数量，仅供提醒中心查询当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                quotationMapper + ".selectExpiringByOwner",
                "按明确负责人 ID 分页查询本人名下即将到期或已过期报价单明细，仅供提醒中心查询当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                quotationMapper + ".logicalDeleteWithAudit",
                "按主键逻辑删除单条草稿或已驳回报价单，调用前已加行锁并由应用层完成 DataPermissionApi 写权限与状态校验");
        queryConfiguration.exemptStatement(
                quotationMapper + ".selectActiveIdByCustomerIdForUpdate",
                "删除客户前加锁查询该客户名下是否仍有报价单，须跨行级范围判断，调用前已由应用层持有客户行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                quotationMapper + ".selectActiveIdByOpportunityIdForUpdate",
                "删除商机前加锁查询该商机是否仍被报价单引用，须跨行级范围判断，调用前已由应用层持有商机行锁并完成删除权限校验");

        queryConfiguration.registerTableRule(new TableDataPermissionRule(
                "crm_order",
                "order",
                "id",
                "dept_id",
                "owner_user_id",
                "order:order:query"));
        queryConfiguration.exemptTable(
                "crm_order_item",
                "销售订单产品明细子表通过 order_id 归属主表 crm_order，由应用层先对所属销售订单执行读写数据权限校验后访问");
        String orderMapper = OrderMapper.class.getName();
        queryConfiguration.exemptStatement(
                orderMapper + ".selectRawById",
                "按主键读取单条销售订单，由应用层区分不存在与 DataPermissionApi 读权限校验，以及跨模块 OrderApi 查询");
        queryConfiguration.exemptStatement(
                orderMapper + ".selectByIdForUpdate",
                "按主键加行锁读取单条销售订单，由应用层区分不存在与 DataPermissionApi 写权限校验，以及跨模块 OrderApi 加锁");
        queryConfiguration.exemptStatement(
                orderMapper + ".update",
                "按主键更新已加行锁的销售订单，调用前已由应用层按具体动作（update/submit/approve/reject/withdraw/confirm/advance/cancel/transfer）完成 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                orderMapper + ".transferOpenByCustomer",
                "客户转移事务内级联移交该客户名下原负责人的进行中销售订单，调用前已由客户转移服务完成转移权限校验");
        queryConfiguration.exemptStatement(
                orderMapper + ".rebindCustomerOrders",
                "主管客户合并事务内将被合并源客户的销售订单归并至保留主客户，须跨行级范围更新，调用前已由客户合并服务完成合并权限校验");
        queryConfiguration.exemptStatement(
                orderMapper + ".logicalDeleteWithAudit",
                "按主键逻辑删除单条草稿或已驳回且未锁定的销售订单，调用前已加行锁并由应用层完成 DataPermissionApi 写权限与状态校验");
        queryConfiguration.exemptStatement(
                orderMapper + ".selectActiveIdByCustomerIdForUpdate",
                "删除客户前加锁查询该客户名下是否仍有销售订单，须跨行级范围判断，调用前已由应用层持有客户行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                orderMapper + ".selectActiveIdByOpportunityIdForUpdate",
                "删除商机前加锁查询该商机是否仍被销售订单引用，须跨行级范围判断，调用前已由应用层持有商机行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                orderMapper + ".selectActiveIdByQuotationIdForUpdate",
                "删除报价单前加锁查询该报价单是否仍被销售订单引用，须跨行级范围判断，调用前已由应用层持有报价单行锁并完成删除权限校验");

        queryConfiguration.registerTableRule(new TableDataPermissionRule(
                "crm_receipt_plan",
                "receipt_plan",
                "id",
                "dept_id",
                "owner_user_id",
                "receipt:plan:query"));
        String receiptPlanMapper = ReceiptPlanMapper.class.getName();
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".selectRawById",
                "按主键读取单条回款计划，由应用层区分不存在与 DataPermissionApi 读权限校验，以及跨模块 ReceiptApi 查询");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".selectByIdForUpdate",
                "按主键加行锁读取单条回款计划，由应用层区分不存在与 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".selectByOrderId",
                "按销售订单 ID 查询关联回款计划列表，仅供跨模块 ReceiptApi.listPlansByOrderId 调用");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".sumActivePlannedAmountByOrderForUpdate",
                "写回款计划事务内加锁汇总指定销售订单下的计划总金额，调用前已持有订单行锁");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".selectActiveIdByCustomerIdForUpdate",
                "删除客户前加锁查询该客户名下是否仍有回款计划，须跨行级范围判断，调用前已由应用层持有客户行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".selectActiveIdByOrderIdForUpdate",
                "删除或取消销售订单前加锁查询该订单名下是否仍有回款计划，须跨行级范围判断，调用前已由应用层持有订单行锁并完成权限校验");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".countDueByOwner",
                "按明确负责人 ID 统计本人名下即将到期或已逾期的待回款计划数量，仅供提醒中心查询当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".selectDueByOwner",
                "按明确负责人 ID 分页查询本人名下即将到期或已逾期的待回款计划明细，仅供提醒中心查询当前登录用户本人提醒使用");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".transferPendingByCustomer",
                "客户转移事务内级联移交该客户名下原负责人尚未完成的回款计划，调用前已由客户转移服务完成转移权限校验");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".rebindCustomerPlans",
                "主管客户合并事务内将被合并源客户的回款计划归并至保留主客户，须跨行级范围更新，调用前已由客户合并服务完成合并权限校验");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".logicalDeleteWithAudit",
                "按主键逻辑删除单条未绑定回款单的回款计划，调用前已加行锁并由应用层完成 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                receiptPlanMapper + ".update",
                "按主键更新已加行锁的回款计划，调用前已由应用层完成 DataPermissionApi 写权限或回款绑定校验");

        queryConfiguration.registerTableRule(new TableDataPermissionRule(
                "crm_receipt",
                "receipt",
                "id",
                "dept_id",
                "owner_user_id",
                "receipt:receipt:query"));
        String receiptMapper = ReceiptMapper.class.getName();
        queryConfiguration.exemptStatement(
                receiptMapper + ".selectRawById",
                "按主键读取单条回款单，由应用层区分不存在与 DataPermissionApi 读权限校验，以及跨模块 ReceiptApi 查询");
        queryConfiguration.exemptStatement(
                receiptMapper + ".selectByIdForUpdate",
                "按主键加行锁读取单条回款单，由应用层区分不存在与 DataPermissionApi 写权限校验");
        queryConfiguration.exemptStatement(
                receiptMapper + ".selectByOrderId",
                "按销售订单 ID 查询关联回款单列表，仅供跨模块 ReceiptApi.listReceiptsByOrderId 调用");
        queryConfiguration.exemptStatement(
                receiptMapper + ".sumApprovedAmountByOrderId",
                "按销售订单 ID 汇总已审批通过的回款总额，仅供跨模块 ReceiptApi.sumApprovedReceiptAmountByOrderId 调用");
        queryConfiguration.exemptStatement(
                receiptMapper + ".sumOccupiedAmountByOrderForUpdate",
                "写回款事务内加锁汇总指定销售订单下的全部已占用（草稿+审批中+已通过）回款金额以严格校验防超收，调用前已持有订单行锁");
        queryConfiguration.exemptStatement(
                receiptMapper + ".selectActiveIdByCustomerIdForUpdate",
                "删除客户前加锁查询该客户名下是否仍有回款单，须跨行级范围判断，调用前已由应用层持有客户行锁并完成删除权限校验");
        queryConfiguration.exemptStatement(
                receiptMapper + ".selectActiveIdByOrderIdForUpdate",
                "删除或取消销售订单前加锁查询该订单名下是否仍有回款单，须跨行级范围判断，调用前已由应用层持有订单行锁并完成权限校验");
        queryConfiguration.exemptStatement(
                receiptMapper + ".transferUnapprovedByCustomer",
                "客户转移事务内级联移交该客户名下原负责人尚未审批通过的回款单，调用前已由客户转移服务完成转移权限校验");
        queryConfiguration.exemptStatement(
                receiptMapper + ".rebindCustomerReceipts",
                "主管客户合并事务内将被合并源客户的回款单归并至保留主客户，须跨行级范围更新，调用前已由客户合并服务完成合并权限校验");
        queryConfiguration.exemptStatement(
                receiptMapper + ".logicalDeleteWithAudit",
                "按主键逻辑删除单条草稿或已驳回回款单，调用前已加行锁并由应用层完成 DataPermissionApi 写权限与未审批通过校验");
        queryConfiguration.exemptStatement(
                receiptMapper + ".update",
                "按主键更新已加行锁的回款单，调用前已由应用层按具体动作（update/submit/approve/reject/withdraw）完成 DataPermissionApi 写权限校验");

        queryConfiguration.exemptTable(
                "crm_inquiry_webhook_channel",
                "询盘公共 Webhook 渠道配置全局表，管理端受 inquiry:webhook:manage 保护，匿名端仅按精确 channel_key 读取配置验签");
        queryConfiguration.exemptTable(
                "sys_file_object",
                "本地存储文件元数据表，上传、下载与删除前均由应用层按 BizAttachmentAccessChecker 或创建人身份校验权限");
        queryConfiguration.exemptTable(
                "crm_biz_attachment",
                "业务单据附件关联表，读写与删除前均由应用层先通过 BizAttachmentAccessChecker 校验所属业务单据权限");
        queryConfiguration.exemptTable(
                "crm_mail_account",
                "企业邮箱账号配置表严格按 owner_user_id = 当前登录人归属隔离，后台同步仅读取 enabled=1 AND sync_enabled=1 记录");
        queryConfiguration.exemptTable(
                "crm_mail_message",
                "业务往来邮件表严格按邮箱归属人或客户/询盘 DataPermissionApi 读权限校验后访问");
    }
}
