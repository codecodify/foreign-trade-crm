package com.codecodify.crm.core.modules.product.catalog.adapter.web.response;

import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportError;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportPreviewView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportRowData;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportRowView;

import java.math.BigDecimal;
import java.util.List;

/**
 * 产品 CSV 批量导入预览响应。
 */
public record ProductCsvImportPreviewResponse(
        int totalRows,
        int validRows,
        int duplicateRows,
        int errorRows,
        List<RowPreviewItem> rows) {

    public static ProductCsvImportPreviewResponse from(ProductCsvImportPreviewView view) {
        return new ProductCsvImportPreviewResponse(
                view.totalRows(),
                view.validRows(),
                view.duplicateRows(),
                view.errorRows(),
                view.rows().stream().map(RowPreviewItem::from).toList());
    }

    /** 单行预览结果。 */
    public record RowPreviewItem(
            int rowNo,
            String status,
            String duplicateMessage,
            boolean blocked,
            List<ErrorItem> errors,
            RowData data) {

        static RowPreviewItem from(ProductCsvImportRowView row) {
            return new RowPreviewItem(
                    row.rowNo(),
                    row.status(),
                    row.duplicateMessage(),
                    row.blocked(),
                    row.errors().stream().map(ErrorItem::from).toList(),
                    RowData.from(row.data()));
        }
    }

    /** 行级校验错误明细。 */
    public record ErrorItem(int rowNo, String field, String message) {
        static ErrorItem from(ProductCsvImportError error) {
            return new ErrorItem(error.rowNo(), error.field(), error.message());
        }
    }

    /** 单行结构化产品字段。 */
    public record RowData(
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

        static RowData from(ProductCsvImportRowData data) {
            if (data == null) {
                return null;
            }
            return new RowData(
                    data.rowNo(),
                    data.sku(),
                    data.name(),
                    data.nameEn(),
                    data.categoryName(),
                    data.categoryId(),
                    data.hsCode(),
                    data.spec(),
                    data.unit(),
                    data.moq(),
                    data.currency(),
                    data.basePrice(),
                    data.floorPrice(),
                    data.costPrice(),
                    data.remark());
        }
    }
}
