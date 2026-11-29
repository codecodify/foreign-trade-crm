package com.codecodify.crm.core.modules.quotation.quote.adapter.web.request;

import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationCreateCommand;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemCommand;
import com.codecodify.crm.core.modules.quotation.support.web.binding.StrictQuotationIdDeserializer;
import com.codecodify.crm.core.modules.quotation.support.web.binding.StrictQuotationIntegerDeserializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 新建外贸报价单 HTTP 请求体。
 */
public record QuotationCreateRequest(
        @Size(max = 64, message = "报价单编号长度不能超过 64 个字符")
        String quoteNo,

        @NotNull(message = "关联客户 ID 不能为空")
        @JsonDeserialize(using = StrictQuotationIdDeserializer.class)
        Long customerId,

        @JsonDeserialize(using = StrictQuotationIdDeserializer.class)
        Long opportunityId,

        @JsonDeserialize(using = StrictQuotationIdDeserializer.class)
        Long contactId,

        @Size(max = 8, message = "报价币种长度不能超过 8 个字符")
        String currency,

        BigDecimal exchangeRate,

        @Size(max = 16, message = "贸易术语长度不能超过 16 个字符")
        String incoterm,

        LocalDate validUntil,

        BigDecimal discountPercent,

        BigDecimal freightAmount,

        BigDecimal insuranceAmount,

        @JsonDeserialize(using = StrictQuotationIdDeserializer.class)
        Long ownerUserId,

        @Size(max = 1_000, message = "备注长度不能超过 1000 个字符")
        String remark,

        @NotEmpty(message = "报价单至少需要包含一条产品明细")
        List<@Valid ItemEntry> items) {

    public QuotationCreateCommand toCommand() {
        List<QuotationItemCommand> itemCommands = items == null
                ? List.of()
                : items.stream()
                .map(i -> new QuotationItemCommand(i.productId(), i.quantity(), i.unitPrice(), i.remark()))
                .toList();
        return new QuotationCreateCommand(
                quoteNo,
                customerId,
                opportunityId,
                contactId,
                currency,
                exchangeRate,
                incoterm,
                validUntil,
                discountPercent,
                freightAmount,
                insuranceAmount,
                ownerUserId,
                remark,
                itemCommands);
    }

    public record ItemEntry(
            @NotNull(message = "产品 ID 不能为空")
            @JsonDeserialize(using = StrictQuotationIdDeserializer.class)
            Long productId,

            @NotNull(message = "采购数量不能为空")
            @JsonDeserialize(using = StrictQuotationIntegerDeserializer.class)
            Integer quantity,

            BigDecimal unitPrice,

            @Size(max = 500, message = "行备注长度不能超过 500 个字符")
            String remark) {
    }
}
