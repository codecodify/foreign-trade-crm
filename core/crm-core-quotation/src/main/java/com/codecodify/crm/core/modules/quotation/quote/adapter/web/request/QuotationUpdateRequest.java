package com.codecodify.crm.core.modules.quotation.quote.adapter.web.request;

import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemCommand;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationUpdateCommand;
import com.codecodify.crm.core.modules.quotation.support.web.binding.StrictQuotationIdDeserializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 修改草稿或已驳回报价单 HTTP 请求体。
 */
public record QuotationUpdateRequest(
        @NotNull(message = "报价单 ID 不能为空")
        @JsonDeserialize(using = StrictQuotationIdDeserializer.class)
        Long id,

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

        @Size(max = 1_000, message = "备注长度不能超过 1000 个字符")
        String remark,

        @NotEmpty(message = "报价单至少需要包含一条产品明细")
        List<QuotationCreateRequest.@Valid ItemEntry> items) {

    public QuotationUpdateCommand toCommand() {
        List<QuotationItemCommand> itemCommands = items == null
                ? List.of()
                : items.stream()
                .map(i -> new QuotationItemCommand(i.productId(), i.quantity(), i.unitPrice(), i.remark()))
                .toList();
        return new QuotationUpdateCommand(
                id,
                opportunityId,
                contactId,
                currency,
                exchangeRate,
                incoterm,
                validUntil,
                discountPercent,
                freightAmount,
                insuranceAmount,
                remark,
                itemCommands);
    }
}
