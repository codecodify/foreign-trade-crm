package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CustomerOverviewView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.LabelCountItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.LevelCountItemView;

import java.util.List;

/**
 * 客户概览卡片（客户画像）：新增客户、等级、国家或地区、客户来源的分布与新增客户排行。
 *
 * @param countryDistribution 按国家或地区计数；label 为空表示客户未填写
 * @param sourceDistribution  按客户来源计数；label 为空表示客户未填写
 */
public record CustomerOverviewResponse(
        long newCustomerCount,
        List<LevelCount> levelDistribution,
        List<RankingItemResponse> newCustomerRanking,
        List<LabelCount> countryDistribution,
        List<LabelCount> sourceDistribution) {

    public CustomerOverviewResponse {
        levelDistribution = levelDistribution == null ? List.of() : List.copyOf(levelDistribution);
        newCustomerRanking = newCustomerRanking == null ? List.of() : List.copyOf(newCustomerRanking);
        countryDistribution = countryDistribution == null ? List.of() : List.copyOf(countryDistribution);
        sourceDistribution = sourceDistribution == null ? List.of() : List.copyOf(sourceDistribution);
    }

    public static CustomerOverviewResponse from(CustomerOverviewView view) {
        return new CustomerOverviewResponse(
                view.newCustomerCount(),
                view.levelDistribution().stream().map(LevelCount::from).toList(),
                view.newCustomerRanking().stream().map(RankingItemResponse::from).toList(),
                view.countryDistribution().stream().map(LabelCount::from).toList(),
                view.sourceDistribution().stream().map(LabelCount::from).toList());
    }

    /** 同一等级的客户数。 */
    public record LevelCount(String level, long count) {

        public static LevelCount from(LevelCountItemView view) {
            return new LevelCount(view.level(), view.count());
        }
    }

    /** 按某个分组取值（如国家或地区、客户来源）计数的客户数；label 为空表示客户未填写。 */
    public record LabelCount(String label, long count) {

        public static LabelCount from(LabelCountItemView view) {
            return new LabelCount(view.label(), view.count());
        }
    }
}
