package com.codecodify.crm.core.modules.product.catalog.adapter.web.request;

import com.codecodify.crm.core.modules.product.support.web.binding.StrictProductIdDeserializer;
import com.codecodify.crm.core.modules.product.support.web.binding.StrictProductIntegerDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;

/**
 * 试算采购数量对应的阶梯单价并校验拟报单价是否低于底价或低于 MOQ 的 HTTP 请求体。
 */
public record ProductEvaluatePriceRequest(
        @NotNull(message = "产品 ID 不能为空")
        @JsonDeserialize(using = StrictProductIdDeserializer.class)
        Long productId,

        @NotNull(message = "采购数量不能为空")
        @JsonDeserialize(using = StrictProductIntegerDeserializer.class)
        Integer quantity,

        @NotNull(message = "拟报单价不能为空")
        BigDecimal quotedUnitPrice) {
}
