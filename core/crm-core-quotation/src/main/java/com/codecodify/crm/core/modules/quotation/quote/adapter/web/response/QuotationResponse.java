package com.codecodify.crm.core.modules.quotation.quote.adapter.web.response;

import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemView;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationView;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸报价单与形式发票（PI）详情与列表条目响应 DTO。
 */
public record QuotationResponse(
        String id,
        String quoteNo,
        String customerId,
        String customerName,
        String opportunityId,
        String contactId,
        String currency,
        BigDecimal exchangeRate,
        String incoterm,
        LocalDate validUntil,
        BigDecimal discountPercent,
        BigDecimal freightAmount,
        BigDecimal insuranceAmount,
        BigDecimal itemsTotalAmount,
        BigDecimal totalAmount,
        boolean approvalRequired,
        int status,
        String rejectReason,
        String approverUserId,
        Instant approveTime,
        Instant sentTime,
        Instant confirmTime,
        String piNo,
        Instant piTime,
        String ownerUserId,
        String ownerUserName,
        String deptId,
        String remark,
        List<ItemResponse> items,
        Instant createTime) {

    public QuotationResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static QuotationResponse from(QuotationView view) {
        return new QuotationResponse(
                Long.toString(view.id()),
                view.quoteNo(),
                Long.toString(view.customerId()),
                view.customerName(),
                view.opportunityId() == null ? null : Long.toString(view.opportunityId()),
                view.contactId() == null ? null : Long.toString(view.contactId()),
                view.currency(),
                view.exchangeRate(),
                view.incoterm(),
                view.validUntil(),
                view.discountPercent(),
                view.freightAmount(),
                view.insuranceAmount(),
                view.itemsTotalAmount(),
                view.totalAmount(),
                view.approvalRequired(),
                view.status(),
                view.rejectReason(),
                view.approverUserId() == null ? null : Long.toString(view.approverUserId()),
                view.approveTime(),
                view.sentTime(),
                view.confirmTime(),
                view.piNo(),
                view.piTime(),
                Long.toString(view.ownerUserId()),
                view.ownerUserName(),
                view.deptId() == null ? null : Long.toString(view.deptId()),
                view.remark(),
                view.items().stream().map(ItemResponse::from).toList(),
                view.createTime());
    }

    public record ItemResponse(
            String id,
            String quotationId,
            String productId,
            String sku,
            String productName,
            String unit,
            int quantity,
            BigDecimal recommendedUnitPrice,
            BigDecimal unitPrice,
            BigDecimal totalPrice,
            boolean belowMoq,
            boolean belowFloorPrice,
            String remark) {

        public static ItemResponse from(QuotationItemView item) {
            return new ItemResponse(
                    Long.toString(item.id()),
                    Long.toString(item.quotationId()),
                    Long.toString(item.productId()),
                    item.sku(),
                    item.productName(),
                    item.unit(),
                    item.quantity(),
                    item.recommendedUnitPrice(),
                    item.unitPrice(),
                    item.totalPrice(),
                    item.belowMoq(),
                    item.belowFloorPrice(),
                    item.remark());
        }
    }
}
