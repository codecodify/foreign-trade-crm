package com.codecodify.crm.core.modules.customer.profile.application.port;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerStatisticsView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 客户只读查询端口。
 */
public interface CustomerQueryPort {

    /** 按主键查询单个未删除客户原始视图（供应用层执行读写权限判断与跨模块查询）。 */
    Optional<CustomerView> getCustomer(long id);

    /**
     * 在当前事务内对客户行加排他锁并返回未删除客户的视图（视图直接取自加锁读到的那一行），
     * 供下游模块写入关联该客户的记录之前调用。必须在写事务内调用。
     */
    Optional<CustomerView> lockCustomer(long id);

    /** 汇总期内新增客户数、期末等级分布与新增客户数排行（供看板统计，受数据权限拦截器按当前用户范围过滤）。 */
    CustomerStatisticsView getStatistics(Instant startTime, Instant endTime, int rankingLimit);

    /** 批量按主键查询未删除客户视图。 */
    List<CustomerView> getCustomers(Collection<Long> ids);

    /** 分页查询私海客户（受数据权限拦截器与场景条件过滤）。 */
    CustomerPageView getCustomerPage(CustomerPageQuery query, Long currentUserId);

    /** 查询用于导出的私海客户列表（受数据权限拦截器与场景条件过滤，限制最大导出条数）。 */
    List<CustomerView> listCustomersForExport(CustomerPageQuery query, Long currentUserId, int maxRows);

    /** 分页查询公海客户列表（仅查询 owner_user_id IS NULL 且未删除的公海记录）。 */
    CustomerPageView getPoolCustomerPage(CustomerPageQuery query);

    /** 查询当前用户数据权限范围内未成交且未锁定的私海客户列表（供计算即将进公海预警列表）。 */
    List<CustomerView> listVisibleUnlockedPrivateCustomers();

    /** 跨全公司扫描未成交且未锁定的私海客户候选列表（供后台自动回收任务使用）。 */
    List<CustomerView> listRecycleCandidates(int maxCandidates);

    /** 查询指定负责人名下全部未删除私海客户列表（按 ID 升序，供提醒中心计算今日待联系与从未跟进客户）。 */
    List<CustomerView> listActivePrivateByOwner(long ownerUserId);
}
