package com.codecodify.crm.core.modules.order.api;

import com.codecodify.crm.core.modules.order.api.dto.OrderDto;

import java.util.Optional;

/**
 * 外贸销售订单与合同跨模块查询及行锁接口（供下游回款 {@code receipt} 与数据看板 {@code statistics} 调用）。
 */
public interface OrderApi {

    /** 按主键查询未删除的外贸销售订单（含产品明细）；不存在或已删除时返回 {@link Optional#empty()}。 */
    Optional<OrderDto> getOrder(long id);

    /**
     * 在调用方写事务内对销售订单行加排他锁并返回未删除的销售订单（含产品明细）；
     * 不存在或已删除时返回 {@link Optional#empty()}。
     * <p>供下游回款模块（{@code receipt}）在登记回款或回款计划前调用：先锁订单行、校验订单已审批通过且未超收，再写入回款，
     * 使其与订单取消、删除及并发回款防超收校验严格串行。必须在写事务内调用（{@code Propagation.MANDATORY}）。
     */
    default Optional<OrderDto> lockOrder(long id) {
        throw new UnsupportedOperationException("lockOrder 未实现");
    }
}
