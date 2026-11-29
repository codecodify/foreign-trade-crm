package com.codecodify.crm.core.modules.order.contract.adapter.web.request;

import com.codecodify.crm.core.modules.order.contract.application.dto.OrderCreateCommand;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderItemCommand;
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
 * 新建外贸销售订单 HTTP 请求体。
 */
public record OrderCreateRequest(
        @Size(max = 64, message = "订单编号长度不能超过 64 个字符")
        String orderNo,

        @NotBlank(message = "订单名称不能为空")
        @Size(max = 128, message = "订单名称长度不能超过 128 个字符")
        String title,

        @NotNull(message = "关联客户 ID 不能为空")
        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long customerId,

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

        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long ownerUserId,

        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long performanceOwnerUserId,

        @Size(max = 1_000, message = "订单备注长度不能超过 1000 个字符")
        String remark,

        @NotEmpty(message = "销售订单至少需要包含一条产品明细")
        List<@Valid ItemEntry> items) {

    public OrderCreateCommand toCommand() {
        List<OrderItemCommand> itemCommands = items == null
                ? List.of()
                : items.stream()
                .map(i -> new OrderItemCommand(i.productId(), i.quantity(), i.unitPrice(), i.remark()))
                .toList();
        return new OrderCreateCommand(
                orderNo,
                title,
                customerId,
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
                ownerUserId,
                performanceOwnerUserId,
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
