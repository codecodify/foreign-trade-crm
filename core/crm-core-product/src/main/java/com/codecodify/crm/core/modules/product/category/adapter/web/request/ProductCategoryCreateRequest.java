package com.codecodify.crm.core.modules.product.category.adapter.web.request;

import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryCreateCommand;
import com.codecodify.crm.core.modules.product.support.web.binding.StrictProductIdDeserializer;
import com.codecodify.crm.core.modules.product.support.web.binding.StrictProductIntegerDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 新建产品分类 HTTP 请求体。
 */
public record ProductCategoryCreateRequest(
        @JsonDeserialize(using = StrictProductIdDeserializer.class)
        Long parentId,

        @NotBlank(message = "分类名称不能为空")
        @Size(max = 64, message = "分类名称长度不能超过 64 个字符")
        String name,

        @NotBlank(message = "分类编码不能为空")
        @Size(max = 64, message = "分类编码长度不能超过 64 个字符")
        String code,

        @JsonDeserialize(using = StrictProductIdDeserializer.class)
        Long ownerUserId,

        @JsonDeserialize(using = StrictProductIntegerDeserializer.class)
        Integer sort,

        @JsonDeserialize(using = StrictProductIntegerDeserializer.class)
        Integer status) {

    public ProductCategoryCreateCommand toCommand() {
        return new ProductCategoryCreateCommand(parentId, name, code, ownerUserId, sort, status);
    }
}
