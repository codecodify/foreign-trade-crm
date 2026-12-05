package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CustomerOverviewView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.LevelCountItemView;

import java.util.List;

/**
 * 客户概览卡片。
 */
public record CustomerOverviewResponse(
        long newCustomerCount,
        List<LevelCount> levelDistribution,
        List<RankingItemResponse> newCustomerRanking) {

    public CustomerOverviewResponse {
        levelDistribution = levelDistribution == null ? List.of() : List.copyOf(levelDistribution);
        newCustomerRanking = newCustomerRanking == null ? List.of() : List.copyOf(newCustomerRanking);
    }

    public static CustomerOverviewResponse from(CustomerOverviewView view) {
        return new CustomerOverviewResponse(
                view.newCustomerCount(),
                view.levelDistribution().stream().map(LevelCount::from).toList(),
                view.newCustomerRanking().stream().map(RankingItemResponse::from).toList());
    }

    /** 同一等级的客户数。 */
    public record LevelCount(String level, long count) {

        public static LevelCount from(LevelCountItemView view) {
            return new LevelCount(view.level(), view.count());
        }
    }
}
