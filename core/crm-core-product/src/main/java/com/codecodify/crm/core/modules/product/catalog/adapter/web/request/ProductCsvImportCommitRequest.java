package com.codecodify.crm.core.modules.product.catalog.adapter.web.request;

import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportCommitCommand;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportRowData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * 产品 CSV 批量导入正式提交请求。
 */
public record ProductCsvImportCommitRequest(
        @NotEmpty(message = "待导入产品行不能为空")
        @Size(max = 500, message = "单次最多导入 500 条产品记录")
        @Valid
        List<RowItem> rows) {

    public ProductCsvImportCommitCommand toCommand() {
        return new ProductCsvImportCommitCommand(rows.stream()
                .map(row -> new ProductCsvImportRowData(
                        row.rowNo(),
                        row.sku(),
                        row.name(),
                        row.nameEn(),
                        row.categoryName(),
                        row.categoryId(),
                        row.hsCode(),
                        row.spec(),
                        row.unit(),
                        row.moq(),
                        row.currency(),
                        row.basePrice(),
                        row.floorPrice(),
                        row.costPrice(),
                        row.remark()))
                .toList());
    }

    /** 单行待导入产品数据。 */
    public record RowItem(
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
}
