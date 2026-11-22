package com.codecodify.crm.core.modules.product.catalog.adapter.web.request;

import com.codecodify.crm.core.modules.product.catalog.application.dto.PriceTierCommand;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCreateCommand;
import com.codecodify.crm.core.modules.product.support.web.binding.StrictProductIdDeserializer;
import com.codecodify.crm.core.modules.product.support.web.binding.StrictProductIntegerDeserializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.util.List;

/**
 * 新建外贸产品档案 HTTP 请求体。
 */
public record ProductCreateRequest(
        @NotBlank(message = "产品 SKU 编码不能为空")
        @Size(max = 64, message = "产品 SKU 编码长度不能超过 64 个字符")
        String sku,

        @NotBlank(message = "产品中文品名不能为空")
        @Size(max = 128, message = "产品中文品名长度不能超过 128 个字符")
        String name,

        @Size(max = 255, message = "产品英文品名长度不能超过 255 个字符")
        String nameEn,

        @NotNull(message = "所属产品分类 ID 不能为空")
        @JsonDeserialize(using = StrictProductIdDeserializer.class)
        Long categoryId,

        @Size(max = 32, message = "计量单位长度不能超过 32 个字符")
        String unit,

        @JsonDeserialize(using = StrictProductIntegerDeserializer.class)
        Integer moq,

        @Size(max = 255, message = "规格型号长度不能超过 255 个字符")
        String spec,

        @Size(max = 32, message = "海关编码长度不能超过 32 个字符")
        String hsCode,

        @Size(max = 8, message = "币种长度不能超过 8 个字符")
        String currency,

        @NotNull(message = "基准销售单价不能为空")
        BigDecimal basePrice,

        BigDecimal floorPrice,

        BigDecimal costPrice,

        @JsonDeserialize(using = StrictProductIntegerDeserializer.class)
        Integer status,

        @Size(max = 1_000, message = "备注长度不能超过 1000 个字符")
        String remark,

        @Valid
        List<PriceTierItem> priceTiers) {

    public ProductCreateCommand toCommand() {
        List<PriceTierCommand> tierCommands = priceTiers == null
                ? List.of()
                : priceTiers.stream()
                .map(t -> new PriceTierCommand(t.minQuantity(), t.maxQuantity(), t.unitPrice()))
                .toList();
        return new ProductCreateCommand(
                sku,
                name,
                nameEn,
                categoryId,
                unit,
                moq,
                spec,
                hsCode,
                currency,
                basePrice,
                floorPrice,
                costPrice,
                status,
                remark,
                tierCommands);
    }

    public record PriceTierItem(
            @NotNull(message = "阶梯起始数量不能为空")
            @JsonDeserialize(using = StrictProductIntegerDeserializer.class)
            Integer minQuantity,

            @JsonDeserialize(using = StrictProductIntegerDeserializer.class)
            Integer maxQuantity,

            @NotNull(message = "阶梯销售单价不能为空")
            BigDecimal unitPrice) {
    }
}
