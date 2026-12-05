package com.codecodify.crm.core.modules.customer.api.dto;

import java.util.List;

/**
 * 供看板使用的客户统计 DTO，只包含当前登录用户数据范围内的客户。
 *
 * @param newCustomerCount   指定时间区间 [startTime, endTime) 内新建的客户数
 * @param levelDistribution  endTime 之前创建的客户按等级计数
 * @param newCustomerRanking 期内新建的客户按负责人计数并降序排列；负责人为空表示该客户当前在公海
 * @param countryDistribution endTime 之前创建的客户按国家或地区计数；label 为空表示未填写
 * @param sourceDistribution  endTime 之前创建的客户按客户来源计数；label 为空表示未填写
 */
public record CustomerStatisticsDto(
        long newCustomerCount,
        List<LevelCount> levelDistribution,
        List<OwnerCount> newCustomerRanking,
        List<LabelCount> countryDistribution,
        List<LabelCount> sourceDistribution) {

    public CustomerStatisticsDto {
        levelDistribution = levelDistribution == null ? List.of() : List.copyOf(levelDistribution);
        newCustomerRanking = newCustomerRanking == null ? List.of() : List.copyOf(newCustomerRanking);
        countryDistribution = countryDistribution == null ? List.of() : List.copyOf(countryDistribution);
        sourceDistribution = sourceDistribution == null ? List.of() : List.copyOf(sourceDistribution);
    }

    /** 同一等级的客户数。 */
    public record LevelCount(String level, long count) {
    }

    /** 同一负责人名下的客户数。 */
    public record OwnerCount(Long ownerUserId, long count) {
    }

    /** 同一分组取值（如国家或地区、客户来源）的客户数；label 为空表示客户未填写该项。 */
    public record LabelCount(String label, long count) {
    }
}
