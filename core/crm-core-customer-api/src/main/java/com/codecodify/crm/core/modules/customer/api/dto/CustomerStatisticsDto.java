package com.codecodify.crm.core.modules.customer.api.dto;

import java.util.List;

/**
 * 供看板使用的客户统计 DTO，只包含当前登录用户数据范围内的客户。
 *
 * @param newCustomerCount     指定时间区间 [startTime, endTime) 内新建的客户数
 * @param levelDistribution    endTime 之前创建的客户按等级计数
 * @param newCustomerRanking   期内新建的客户按负责人计数并降序排列；负责人为空表示该客户当前在公海
 */
public record CustomerStatisticsDto(
        long newCustomerCount,
        List<LevelCount> levelDistribution,
        List<OwnerCount> newCustomerRanking) {

    public CustomerStatisticsDto {
        levelDistribution = levelDistribution == null ? List.of() : List.copyOf(levelDistribution);
        newCustomerRanking = newCustomerRanking == null ? List.of() : List.copyOf(newCustomerRanking);
    }

    /** 同一等级的客户数。 */
    public record LevelCount(String level, long count) {
    }

    /** 同一负责人名下的客户数。 */
    public record OwnerCount(Long ownerUserId, long count) {
    }
}
