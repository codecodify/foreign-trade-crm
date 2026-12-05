package com.codecodify.crm.core.modules.customer.profile.application.dto;

import java.util.List;

/**
 * 看板客户统计只读视图，只含当前用户数据范围内的客户。
 */
public record CustomerStatisticsView(
        long newCustomerCount,
        List<LevelCount> levelDistribution,
        List<OwnerCount> newCustomerRanking,
        List<LabelCount> countryDistribution,
        List<LabelCount> sourceDistribution) {

    public CustomerStatisticsView {
        levelDistribution = levelDistribution == null ? List.of() : List.copyOf(levelDistribution);
        newCustomerRanking = newCustomerRanking == null ? List.of() : List.copyOf(newCustomerRanking);
        countryDistribution = countryDistribution == null ? List.of() : List.copyOf(countryDistribution);
        sourceDistribution = sourceDistribution == null ? List.of() : List.copyOf(sourceDistribution);
    }

    /** 同一等级的客户数。 */
    public record LevelCount(String level, long count) {
    }

    /** 同一负责人名下的客户数（负责人为空表示该客户当前在公海）。 */
    public record OwnerCount(Long ownerUserId, long count) {
    }

    /** 同一分组取值（国家或地区、客户来源）的客户数；label 为空表示客户未填写该项。 */
    public record LabelCount(String label, long count) {
    }
}
