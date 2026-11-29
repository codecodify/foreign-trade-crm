package com.codecodify.crm.core.modules.order.contract.adapter.web.request;

import com.codecodify.crm.core.modules.order.contract.application.dto.OrderCreateFromQuotationCommand;
import com.codecodify.crm.core.modules.order.support.web.binding.StrictOrderIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.time.LocalDate;

/**
 * 从已批准报价单或形式发票（PI）一键转销售订单 HTTP 请求体。
 */
public record OrderCreateFromQuotationRequest(
        @NotNull(message = "来源报价单 ID 不能为空")
        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long quotationId,

        @Size(max = 64, message = "订单编号长度不能超过 64 个字符")
        String orderNo,

        @Size(max = 128, message = "订单名称长度不能超过 128 个字符")
        String title,

        @Size(max = 255, message = "付款条件长度不能超过 255 个字符")
        String paymentTerms,

        LocalDate orderDate,

        LocalDate deliveryDate,

        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long performanceOwnerUserId,

        @Size(max = 1_000, message = "订单备注长度不能超过 1000 个字符")
        String remark) {

    public OrderCreateFromQuotationCommand toCommand() {
        return new OrderCreateFromQuotationCommand(
                quotationId,
                orderNo,
                title,
                paymentTerms,
                orderDate,
                deliveryDate,
                performanceOwnerUserId,
                remark);
    }
}
