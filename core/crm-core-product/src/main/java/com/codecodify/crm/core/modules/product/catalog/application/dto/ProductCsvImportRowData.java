package com.codecodify.crm.core.modules.product.catalog.application.dto;

import java.math.BigDecimal;

/**
 * 产品 CSV 导入单行结构化数据。
 */
public record ProductCsvImportRowData(
        int rowNo,
        String sku,
        String name,
        String nameEn,
        String categoryName,
        Long categoryId,
        String hsCode,
        String spec,
        String unit,
        Integer moq,
        String currency,
        BigDecimal basePrice,
        BigDecimal floorPrice,
        BigDecimal costPrice,
        String remark) {
}
