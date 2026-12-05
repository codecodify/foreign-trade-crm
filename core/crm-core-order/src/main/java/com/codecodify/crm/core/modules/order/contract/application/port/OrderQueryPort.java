package com.codecodify.crm.core.modules.order.contract.application.port;

import com.codecodify.crm.core.modules.order.contract.application.dto.OrderItemView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderPageQuery;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderPageView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderStatisticsView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderView;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 外贸销售订单与合同只读查询端口。
 */
public interface OrderQueryPort {

    /** 按主键查询单条未删除销售订单视图。 */
    Optional<OrderView> getOrder(long id);

    /** 在当前写事务内对销售订单行加排他锁并返回未删除订单视图（视图直接取自加锁读到的那一行）。 */
    Optional<OrderView> lockOrder(long id);

    /** 分页查询销售订单列表（受部门数据权限拦截器约束）。 */
    OrderPageView getOrderPage(OrderPageQuery query);

    /** 查询指定销售订单名下的全部未删除产品明细。 */
    List<OrderItemView> listItemsByOrderId(long orderId);

    /** 批量查询多个销售订单名下的产品明细。 */
    Map<Long, List<OrderItemView>> findItemsByOrderIds(Collection<Long> orderIds);

    /** 加锁查询指定客户名下是否仍存在未删除的销售订单（供删除客户前的关联检查使用）。 */
    boolean existsActiveByCustomerIdForUpdate(long customerId);

    /** 加锁查询指定商机是否仍被未删除的销售订单引用（供删除商机前的关联检查使用）。 */
    boolean existsActiveByOpportunityIdForUpdate(long opportunityId);

    /** 加锁查询指定报价单是否仍被未删除的销售订单引用（供删除报价单前的关联检查使用）。 */
    boolean existsActiveByQuotationIdForUpdate(long quotationId);

    /** 加锁查询指定产品是否仍被未删除的销售订单产品明细引用（供删除产品前的关联检查使用）。 */
    boolean existsActiveItemByProductIdForUpdate(long productId);

    /** 汇总期内审批通过订单、期末未结订单与业绩归属人排行（供看板统计，受数据权限拦截器按当前用户范围过滤）。 */
    OrderStatisticsView getStatistics(Instant startTime, Instant endTime, int rankingLimit);
}
