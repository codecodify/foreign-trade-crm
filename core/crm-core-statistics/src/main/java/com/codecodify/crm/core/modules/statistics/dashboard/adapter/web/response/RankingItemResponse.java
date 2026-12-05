package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OwnerRankingItemView;

import java.math.BigDecimal;

/**
 * 人员排行的一行（负责人 ID 以字符串返回，防止前端精度丢失）。
 */
public record RankingItemResponse(String ownerUserId, String ownerUserName, long count, BigDecimal amount) {

    public static RankingItemResponse from(OwnerRankingItemView view) {
        return new RankingItemResponse(
                Long.toString(view.ownerUserId()), view.ownerUserName(), view.count(), view.amount());
    }
}
