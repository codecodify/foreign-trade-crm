package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;

/**
 * 业绩部门排行的一行：同一业绩归属部门的订单汇总，金额已按各订单建单时锁定的汇率折算到主币种。
 *
 * @param deptId   订单上的业绩归属部门 ID；为空表示这些订单未设置业绩归属部门
 * @param deptName 部门名称；部门已删除或为空时返回空
 */
public record DeptRankingItemView(Long deptId, String deptName, long count, BigDecimal amount) {
}
