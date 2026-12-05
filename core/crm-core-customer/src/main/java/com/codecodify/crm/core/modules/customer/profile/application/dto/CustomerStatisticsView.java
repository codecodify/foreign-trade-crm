package com.codecodify.crm.core.modules.customer.profile.application.dto;

import java.util.List;

/**
 * 看板客户统计只读视图，只含当前用户数据范围内的客户。
 */
public record CustomerStatisticsView(
        long newCustomerCount,
        List<LevelCount> levelDistribution,
        List<OwnerCount> newCustomerRanking) {

    public CustomerStatisticsView {
        levelDistribution = levelDistribution == null ? List.of() : List.copyOf(levelDistribution);
        newCustomerRanking = newCustomerRanking == null ? List.of() : List.copyOf(newCustomerRanking);
    }

    /** 同一等级的客户数。 */
    public record LevelCount(String level, long count) {
    }

    /** 同一负责人名下的客户数（负责人为空表示该客户当前在公海）。 */
    public record OwnerCount(Long ownerUserId, long count) {
    }
}
