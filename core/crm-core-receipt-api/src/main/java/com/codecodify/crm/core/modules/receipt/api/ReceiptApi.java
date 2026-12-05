package com.codecodify.crm.core.modules.receipt.api;

import com.codecodify.crm.core.modules.receipt.api.dto.ReceiptDto;
import com.codecodify.crm.core.modules.receipt.api.dto.ReceiptPlanDto;
import com.codecodify.crm.core.modules.receipt.api.dto.ReceiptStatisticsDto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 外贸回款与回款计划跨模块只读查询接口（供下游数据看板 {@code statistics} 查询回款与应收数据）。
 */
public interface ReceiptApi {

    /** 按主键查询未删除的外贸回款单；不存在或已删除时返回 {@link Optional#empty()}。 */
    Optional<ReceiptDto> getReceipt(long id);

    /** 按主键查询未删除的回款计划；不存在或已删除时返回 {@link Optional#empty()}。 */
    Optional<ReceiptPlanDto> getReceiptPlan(long id);

    /** 查询指定销售订单名下全部未删除的回款单（按收款日期与主键升序）。 */
    List<ReceiptDto> listReceiptsByOrderId(long orderId);

    /** 查询指定销售订单名下全部未删除的回款计划（按期数与主键升序）。 */
    List<ReceiptPlanDto> listPlansByOrderId(long orderId);

    /** 汇总指定销售订单名下已审批通过（{@code status = 2}）的回款总金额（无记录时返回 {@code 0.0000}）。 */
    BigDecimal sumApprovedReceiptAmountByOrderId(long orderId);

    /**
     * 供看板统计：汇总指定时间区间 [startTime, endTime) 内审批通过的回款、期末累计已回款，以及按负责人的回款金额排行。
     * 结果只包含当前登录用户在 {@code receipt:receipt:query} 数据范围内的回款单；
     * 当前用户不具备该功能权限时，查询会被数据权限拦截器拒绝。
     *
     * @param startTime    区间开始（含）
     * @param endTime      区间结束（不含），必须晚于 startTime；期末累计已回款统计到该时刻
     * @param rankingLimit 排行最大条数（1..100）
     */
    default ReceiptStatisticsDto getStatistics(Instant startTime, Instant endTime, int rankingLimit) {
        throw new UnsupportedOperationException("getStatistics 未实现");
    }
}
