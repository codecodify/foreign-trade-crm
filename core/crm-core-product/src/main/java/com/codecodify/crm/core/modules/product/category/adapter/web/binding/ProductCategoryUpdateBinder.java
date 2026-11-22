package com.codecodify.crm.core.modules.product.category.adapter.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryUpdateCommand;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.integerChange;
import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.longChange;
import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.requireLong;
import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.requireObjectBody;
import static com.codecodify.crm.core.modules.product.support.web.binding.ProductJsonObjectPatchReader.stringChange;

/**
 * 产品分类局部更新请求绑定器。
 */
@Component
public class ProductCategoryUpdateBinder {

    public ProductCategoryUpdateCommand bind(JsonNode request) {
        ObjectNode body = requireObjectBody(request);
        long id = requireLong(body, "id");
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new ProductCategoryUpdateCommand(
                id,
                longChange(body, "parentId"),
                stringChange(body, "name"),
                stringChange(body, "code"),
                longChange(body, "ownerUserId"),
                integerChange(body, "sort"),
                integerChange(body, "status"));
    }
}
