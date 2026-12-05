package com.codecodify.crm.core.modules.order.api;

import com.codecodify.crm.core.modules.order.api.dto.OrderDto;
import com.codecodify.crm.core.modules.order.api.dto.OrderStatisticsDto;

import java.time.Instant;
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

    /**
     * 供看板统计：汇总指定时间区间 [startTime, endTime) 内审批通过的订单、期末未结订单、按业绩归属人的订单金额排行，
     * 以及按业绩归属部门的订单金额汇总。各金额在单据币种之外同时给出按建单时锁定的汇率折算到主币种的金额。
     * 结果只包含当前登录用户在 {@code order:order:query} 数据范围内的订单（以订单日常负责人与所属部门判定）；
     * 当前用户不具备该功能权限时，查询会被数据权限拦截器拒绝。
     *
     * @param startTime    区间开始（含）
     * @param endTime      区间结束（不含），必须晚于 startTime；期末未结订单统计到该时刻
     * @param rankingLimit 排行最大条数（1..100）
     */
    default OrderStatisticsDto getStatistics(Instant startTime, Instant endTime, int rankingLimit) {
        throw new UnsupportedOperationException("getStatistics 未实现");
    }
}
