package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.util.List;

/**
 * 客户概览卡片。
 */
public record CustomerOverviewView(
        long newCustomerCount,
        List<LevelCountItemView> levelDistribution,
        List<OwnerRankingItemView> newCustomerRanking) {

    public CustomerOverviewView {
        levelDistribution = levelDistribution == null ? List.of() : List.copyOf(levelDistribution);
        newCustomerRanking = newCustomerRanking == null ? List.of() : List.copyOf(newCustomerRanking);
    }
}
