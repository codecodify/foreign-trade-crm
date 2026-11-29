package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.response;

import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityView;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸商机详情与列表条目响应 DTO。
 */
public record OpportunityResponse(
        String id,
        String name,
        String customerId,
        String customerName,
        String contactId,
        String contactName,
        String stage,
        int winRate,
        String currency,
        BigDecimal expectedAmount,
        BigDecimal weightedAmount,
        LocalDate expectedCloseDate,
        String loseReason,
        Instant closeTime,
        String ownerUserId,
        String ownerUserName,
        String deptId,
        Instant lastActivityTime,
        String remark,
        List<ItemResponse> items,
        Instant createTime) {

    public OpportunityResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static OpportunityResponse from(OpportunityView view) {
        return new OpportunityResponse(
                Long.toString(view.id()),
                view.name(),
                Long.toString(view.customerId()),
                view.customerName(),
                view.contactId() == null ? null : Long.toString(view.contactId()),
                view.contactName(),
                view.stage(),
                view.winRate(),
                view.currency(),
                view.expectedAmount(),
                view.weightedAmount(),
                view.expectedCloseDate(),
                view.loseReason(),
                view.closeTime(),
                Long.toString(view.ownerUserId()),
                view.ownerUserName(),
                view.deptId() == null ? null : Long.toString(view.deptId()),
                view.lastActivityTime(),
                view.remark(),
                view.items().stream().map(ItemResponse::from).toList(),
                view.createTime());
    }

    public record ItemResponse(
            String id,
            String opportunityId,
            String productId,
            String sku,
            String productName,
            String unit,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal totalPrice,
            String remark) {

        public static ItemResponse from(OpportunityItemView item) {
            return new ItemResponse(
                    Long.toString(item.id()),
                    Long.toString(item.opportunityId()),
                    Long.toString(item.productId()),
                    item.sku(),
                    item.productName(),
                    item.unit(),
                    item.quantity(),
                    item.unitPrice(),
                    item.totalPrice(),
                    item.remark());
        }
    }
}
