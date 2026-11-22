package com.codecodify.crm.core.modules.product.catalog.adapter.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductUpdateCommand;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.decimalChange;
import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.integerChange;
import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.longChange;
import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.requireLong;
import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.requireObjectBody;
import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.stringChange;

/**
 * 产品局部更新请求绑定器。
 */
@Component
public class ProductUpdateBinder {

    public ProductUpdateCommand bind(JsonNode request) {
        ObjectNode body = requireObjectBody(request);
        long id = requireLong(body, "id");
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new ProductUpdateCommand(
                id,
                stringChange(body, "sku"),
                stringChange(body, "name"),
                stringChange(body, "nameEn"),
                longChange(body, "categoryId"),
                stringChange(body, "unit"),
                integerChange(body, "moq"),
                stringChange(body, "spec"),
                stringChange(body, "hsCode"),
                stringChange(body, "currency"),
                decimalChange(body, "basePrice"),
                decimalChange(body, "floorPrice"),
                decimalChange(body, "costPrice"),
                integerChange(body, "status"),
                stringChange(body, "remark"));
    }
}
