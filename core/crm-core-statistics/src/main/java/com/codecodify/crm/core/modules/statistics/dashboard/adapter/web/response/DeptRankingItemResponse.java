package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DeptRankingItemView;

import java.math.BigDecimal;

/**
 * 业绩部门排行的一行（部门 ID 以字符串返回，防止前端精度丢失）。
 *
 * @param deptId   订单上的业绩归属部门 ID；为空表示这些订单未设置业绩归属部门
 * @param deptName 部门名称；部门已删除或为空时返回空
 * @param amount   折算到主币种的订单金额
 */
public record DeptRankingItemResponse(String deptId, String deptName, long count, BigDecimal amount) {

    public static DeptRankingItemResponse from(DeptRankingItemView view) {
        return new DeptRankingItemResponse(
                view.deptId() == null ? null : Long.toString(view.deptId()),
                view.deptName(),
                view.count(),
                view.amount());
    }
}
