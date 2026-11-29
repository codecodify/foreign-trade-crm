package com.codecodify.crm.core.modules.order.contract.domain.repository;

import com.codecodify.crm.core.modules.order.contract.domain.model.Order;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderItems;

import java.time.Instant;
import java.util.Optional;

/**
 * 外贸销售订单与合同（{@link Order}）领域仓储接口。
 */
public interface OrderRepository {

    /** 按主键加行锁（{@code SELECT ... FOR UPDATE}）加载未删除的销售订单聚合。 */
    Optional<Order> lockById(long id);

    /** 插入新销售订单主表行并返回生成的雪花主键 ID。 */
    long create(Order order, long operator, Instant now);

    /** 按订单聚合登记的变更集更新持久化行。 */
    boolean update(Order order, long operator, Instant now);

    /** 替换指定销售订单下的全部产品明细行（逻辑删除旧明细并插入新明细）。 */
    void replaceItems(long orderId, OrderItems items, long operator, Instant now);

    /** 检查订单编号在未删除范围内是否已存在（excludeId 非 null 时排除自身）。 */
    boolean existsByOrderNo(String normalizedOrderNo, Long excludeId);

    /**
     * 客户负责人转移且勾选级联转移销售订单时，同事务移交该客户名下原负责人的进行中订单（未完成且未取消）；
     * 尚未审批通过的订单一并转移处理人与业绩归属人，已审批通过的进行中订单仅转移日常处理人，保留原业绩归属人不变。
     *
     * @return 实际更新行数
     */
    int transferOpenOrdersByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now);

    /**
     * 重复客户合并时将被合并源客户名下的销售订单归并到保留主客户名下。
     *
     * @return 实际更新行数
     */
    int rebindCustomerOrders(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now);

    /** 逻辑删除指定销售订单及其产品明细并写入审计字段。 */
    boolean delete(long id, long operator, Instant now);
}
