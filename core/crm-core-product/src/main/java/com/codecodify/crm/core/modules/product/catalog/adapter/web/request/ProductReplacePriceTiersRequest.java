package com.codecodify.crm.core.modules.product.catalog.adapter.web.request;

import com.codecodify.crm.core.modules.product.catalog.application.dto.PriceTierCommand;
import com.codecodify.crm.core.modules.product.support.web.binding.StrictProductIdDeserializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.List;

/**
 * 整组替换产品数量价格阶梯 HTTP 请求体。
 */
public record ProductReplacePriceTiersRequest(
        @NotNull(message = "产品 ID 不能为空")
        @JsonDeserialize(using = StrictProductIdDeserializer.class)
        Long productId,

        @Valid
        List<ProductCreateRequest.PriceTierItem> priceTiers) {

    public List<PriceTierCommand> toTierCommands() {
        if (priceTiers == null || priceTiers.isEmpty()) {
            return List.of();
        }
        return priceTiers.stream()
                .map(t -> new PriceTierCommand(t.minQuantity(), t.maxQuantity(), t.unitPrice()))
                .toList();
    }
}
