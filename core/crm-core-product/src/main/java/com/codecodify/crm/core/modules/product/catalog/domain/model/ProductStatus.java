package com.codecodify.crm.core.modules.product.catalog.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;

/**
 * 产品上下架状态枚举：0 上架启用（ENABLED）、1 下架停用（DISABLED）。
 */
public enum ProductStatus {

    ENABLED(0),
    DISABLED(1);

    private final int code;

    ProductStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public boolean isEnabled() {
        return this == ENABLED;
    }

    public void assertEnabledForQuote() {
        if (this != ENABLED) {
            throw new BusinessException(ProductErrorCodes.PRODUCT_DISABLED);
        }
    }

    public static ProductStatus fromCode(int code) {
        return switch (code) {
            case 0 -> ENABLED;
            case 1 -> DISABLED;
            default -> throw new InvalidParameterException("不支持的产品状态：" + code);
        };
    }

    public static ProductStatus fromCodeOrDefault(Integer code) {
        return code == null ? ENABLED : fromCode(code);
    }
}
