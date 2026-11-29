package com.codecodify.crm.core.modules.order.contract.adapter.web.request;

import com.codecodify.crm.core.modules.order.contract.application.dto.OrderItemCommand;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderUpdateCommand;
import com.codecodify.crm.core.modules.order.support.web.binding.StrictOrderIdDeserializer;
import com.codecodify.crm.core.modules.order.support.web.binding.StrictOrderIntegerDeserializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 修改草稿或已驳回状态销售订单 HTTP 请求体。
 */
public record OrderUpdateRequest(
        @NotNull(message = "订单 ID 不能为空")
        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long id,

        @NotBlank(message = "订单名称不能为空")
        @Size(max = 128, message = "订单名称长度不能超过 128 个字符")
        String title,

        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long opportunityId,

        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long quotationId,

        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long contactId,

        @Size(max = 8, message = "订单币种长度不能超过 8 个字符")
        String currency,

        BigDecimal exchangeRate,

        @Size(max = 16, message = "贸易术语长度不能超过 16 个字符")
        String incoterm,

        @Size(max = 255, message = "付款条件长度不能超过 255 个字符")
        String paymentTerms,

        LocalDate orderDate,

        LocalDate deliveryDate,

        BigDecimal discountPercent,

        BigDecimal freightAmount,

        BigDecimal insuranceAmount,

        @Size(max = 1_000, message = "订单备注长度不能超过 1000 个字符")
        String remark,

        @NotEmpty(message = "销售订单至少需要包含一条产品明细")
        List<@Valid ItemEntry> items) {

    public OrderUpdateCommand toCommand() {
        List<OrderItemCommand> itemCommands = items == null
                ? List.of()
                : items.stream()
                .map(i -> new OrderItemCommand(i.productId(), i.quantity(), i.unitPrice(), i.remark()))
                .toList();
        return new OrderUpdateCommand(
                id,
                title,
                opportunityId,
                quotationId,
                contactId,
                currency,
                exchangeRate,
                incoterm,
                paymentTerms,
                orderDate,
                deliveryDate,
                discountPercent,
                freightAmount,
                insuranceAmount,
                remark,
                itemCommands);
    }

    public record ItemEntry(
            @NotNull(message = "产品 ID 不能为空")
            @JsonDeserialize(using = StrictOrderIdDeserializer.class)
            Long productId,

            @NotNull(message = "采购数量不能为空")
            @JsonDeserialize(using = StrictOrderIntegerDeserializer.class)
            Integer quantity,

            BigDecimal unitPrice,

            @Size(max = 500, message = "行备注长度不能超过 500 个字符")
            String remark) {
    }
}
