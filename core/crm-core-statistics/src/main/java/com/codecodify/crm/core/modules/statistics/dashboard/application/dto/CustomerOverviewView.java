package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.util.List;

/**
 * 客户概览卡片（客户画像）：新增客户、等级、国家或地区、客户来源的分布与新增客户排行。
 *
 * @param countryDistribution endTime 之前创建的客户按国家或地区计数；label 为空表示未填写
 * @param sourceDistribution  endTime 之前创建的客户按客户来源计数；label 为空表示未填写
 */
public record CustomerOverviewView(
        long newCustomerCount,
        List<LevelCountItemView> levelDistribution,
        List<OwnerRankingItemView> newCustomerRanking,
        List<LabelCountItemView> countryDistribution,
        List<LabelCountItemView> sourceDistribution) {

    public CustomerOverviewView {
        levelDistribution = levelDistribution == null ? List.of() : List.copyOf(levelDistribution);
        newCustomerRanking = newCustomerRanking == null ? List.of() : List.copyOf(newCustomerRanking);
        countryDistribution = countryDistribution == null ? List.of() : List.copyOf(countryDistribution);
        sourceDistribution = sourceDistribution == null ? List.of() : List.copyOf(sourceDistribution);
    }
}
