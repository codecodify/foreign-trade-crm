package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

/**
 * 公海周转卡片：按客户归属变更流水统计。
 *
 * @param recycledCount          回收数：手动退回公海与超时自动回收的次数之和
 * @param autoRecycledCount      其中超时自动回收的次数
 * @param putBackCount           其中手动退回公海的次数
 * @param claimedCount           从公海领取的次数
 * @param claimedThenDealtCount  期内被领取、且当前已成交的客户数（按客户去重）
 */
public record PoolTurnoverView(
        long recycledCount,
        long autoRecycledCount,
        long putBackCount,
        long claimedCount,
        long claimedThenDealtCount) {
}
