package com.codecodify.crm.core.modules.product.catalog.application;

import com.codecodify.crm.core.common.csv.CsvRow;
import com.codecodify.crm.core.common.csv.CsvTable;
import com.codecodify.crm.core.common.csv.CsvTableParser;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCreateCommand;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportError;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportPreviewView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportRowData;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportRowView;
import com.codecodify.crm.core.modules.product.catalog.application.port.ProductQueryPort;
import com.codecodify.crm.core.modules.product.catalog.domain.model.Product;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductPricing;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductStatus;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;
import com.codecodify.crm.core.modules.product.category.application.port.ProductCategoryQueryPort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 产品 CSV 导入模板生成与预览校验组件（包内可见）。
 */
@Component
final class ProductCsvImporter {

    private static final String TEMPLATE_CSV =
            "SKU编码,产品中文名,产品英文名,产品分类,HS编码,规格参数,计量单位,最小起订量(MOQ),币种,基准销售价,销售底价,成本价,备注\n"
                    + "SOLAR-550W,550W单晶光伏组件,550W Mono Solar Panel,默认分类,85414300,2278x1134x30mm,PCS,10,USD,98.50,88.00,72.00,标准集装箱装箱\n";

    byte[] templateBytes() {
        return CsvTableParser.toUtf8BomBytes(TEMPLATE_CSV);
    }

    ProductCsvImportPreviewView preview(
            byte[] rawBytes,
            ProductCategoryQueryPort categoryQueries,
            ProductQueryPort productQueries,
            ProductPriceAccessGuard priceAccessGuard) {
        CsvTable table = CsvTableParser.parse(rawBytes);
        CategoryLookup categories = CategoryLookup.from(categoryQueries.listCategories(0));
        boolean canEditCost = priceAccessGuard.canViewOrEditCostPrice();
        Set<String> seenSkus = new HashSet<>();

        List<ProductCsvImportRowView> previewRows = new ArrayList<>(table.rows().size());
        int validRows = 0;
        int duplicateRows = 0;
        int errorRows = 0;

        for (CsvRow row : table.rows()) {
            List<ProductCsvImportError> errors = new ArrayList<>();
            ProductCsvImportRowData data = parseAndValidateRow(row, categories, canEditCost, errors);

            boolean duplicate = false;
            String duplicateMessage = null;
            if (data.sku() != null && !data.sku().isBlank()) {
                try {
                    String normalizedSku = Product.normalizeAndValidateSku(data.sku());
                    if (!seenSkus.add(normalizedSku)) {
                        duplicate = true;
                        duplicateMessage = "CSV 文件内存在重复 SKU：" + normalizedSku;
                        errors.add(new ProductCsvImportError(row.rowNo(), "SKU编码", duplicateMessage));
                    } else if (productQueries.getProductBySku(normalizedSku).isPresent()) {
                        duplicate = true;
                        duplicateMessage = "产品库已存在相同 SKU：" + normalizedSku;
                        errors.add(new ProductCsvImportError(row.rowNo(), "SKU编码", duplicateMessage));
                    }
                } catch (InvalidParameterException _) {
                    // SKU 格式非法已在基础校验中记录错误，不重复报错
                }
            }

            String status;
            if (!errors.isEmpty()) {
                status = "ERROR";
                errorRows++;
                if (duplicate) {
                    duplicateRows++;
                }
            } else {
                status = "READY";
                validRows++;
            }
            previewRows.add(new ProductCsvImportRowView(
                    row.rowNo(), status, duplicateMessage, duplicate, errors, data));
        }

        return new ProductCsvImportPreviewView(
                previewRows.size(),
                validRows,
                duplicateRows,
                errorRows,
                previewRows);
    }

    ProductCreateCommand toCreateCommand(ProductCsvImportRowData data) {
        return new ProductCreateCommand(
                data.sku(),
                data.name(),
                data.nameEn(),
                data.categoryId() == null ? 0L : data.categoryId(),
                data.unit(),
                data.moq(),
                data.spec(),
                data.hsCode(),
                data.currency(),
                data.basePrice(),
                data.floorPrice(),
                data.costPrice(),
                ProductStatus.ENABLED.code(),
                data.remark(),
                List.of());
    }

    private static ProductCsvImportRowData parseAndValidateRow(
            CsvRow row,
            CategoryLookup categories,
            boolean canEditCost,
            List<ProductCsvImportError> errors) {
        String rawSku = row.get("SKU编码", "SKU", "sku");
        String normalizedSku = rawSku;
        if (rawSku == null || rawSku.isBlank()) {
            errors.add(new ProductCsvImportError(row.rowNo(), "SKU编码", "SKU 编码不能为空"));
        } else {
            try {
                normalizedSku = Product.normalizeAndValidateSku(rawSku);
            } catch (InvalidParameterException ex) {
                errors.add(new ProductCsvImportError(row.rowNo(), "SKU编码", ex.getMessage()));
            }
        }

        String name = row.get("产品中文名", "产品名称", "中文品名", "name");
        if (name == null || name.isBlank()) {
            errors.add(new ProductCsvImportError(row.rowNo(), "产品中文名", "产品中文名不能为空"));
        }
        String nameEn = row.get("产品英文名", "英文品名", "nameEn");
        String rawCategory = row.get("产品分类", "分类", "分类名称", "categoryName", "category");
        String rawCategoryId = row.get("分类ID", "categoryId");
        Long categoryId = categories.resolve(rawCategory, rawCategoryId);
        if (categoryId == null) {
            String message = (rawCategory == null || rawCategory.isBlank()) && (rawCategoryId == null || rawCategoryId.isBlank())
                    ? "产品分类不能为空"
                    : "未找到已启用的产品分类：" + (rawCategory != null ? rawCategory : rawCategoryId);
            errors.add(new ProductCsvImportError(row.rowNo(), "产品分类", message));
        }

        String hsCode = row.get("HS编码", "海关编码", "hsCode");
        String spec = row.get("规格参数", "规格", "spec");
        String unit = row.get("计量单位", "单位", "unit");
        Integer moq = parsePositiveInt(row.rowNo(), "最小起订量(MOQ)", row.get("最小起订量(MOQ)", "起订量", "MOQ", "moq"), 1, errors);
        String currency = row.get("币种", "currency");
        BigDecimal basePrice = parseMoney(row.rowNo(), "基准销售价", row.get("基准销售价", "参考报价", "basePrice", "listPrice"), true, errors);
        BigDecimal floorPrice = parseMoney(row.rowNo(), "销售底价", row.get("销售底价", "底价", "floorPrice"), false, errors);
        BigDecimal costPrice = parseMoney(row.rowNo(), "成本价", row.get("成本价", "costPrice"), false, errors);
        String remark = row.get("备注", "remark");

        if ((floorPrice != null || costPrice != null) && !canEditCost) {
            errors.add(new ProductCsvImportError(
                    row.rowNo(), "底价/成本价", "当前账号缺少底价与成本价维护权限（product:price:view-cost）"));
        }

        if (errors.isEmpty()) {
            try {
                ProductPricing pricing = new ProductPricing(currency, basePrice, floorPrice, costPrice);
                currency = pricing.currency();
                Product.create(
                        normalizedSku,
                        name,
                        nameEn,
                        categoryId,
                        unit,
                        moq,
                        spec,
                        hsCode,
                        pricing,
                        ProductStatus.ENABLED,
                        remark);
            } catch (InvalidParameterException | BusinessException ex) {
                errors.add(new ProductCsvImportError(row.rowNo(), "产品资料", ex.getMessage()));
            }
        }

        String resolvedCategoryName = categoryId != null
                ? categories.nameOf(categoryId)
                : rawCategory;
        return new ProductCsvImportRowData(
                row.rowNo(),
                normalizedSku,
                name,
                nameEn,
                resolvedCategoryName,
                categoryId,
                hsCode,
                spec,
                unit,
                moq,
                currency,
                basePrice,
                floorPrice,
                costPrice,
                remark);
    }

    private static Integer parsePositiveInt(
            int rowNo, String column, String raw, int defaultValue, List<ProductCsvImportError> errors) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            if (parsed < 1) {
                errors.add(new ProductCsvImportError(rowNo, column, column + "必须大于等于 1"));
                return null;
            }
            return parsed;
        } catch (NumberFormatException _) {
            errors.add(new ProductCsvImportError(rowNo, column, column + "必须是正整数：" + raw));
            return null;
        }
    }

    private static BigDecimal parseMoney(
            int rowNo, String column, String raw, boolean required, List<ProductCsvImportError> errors) {
        if (raw == null || raw.isBlank()) {
            if (required) {
                errors.add(new ProductCsvImportError(rowNo, column, column + "不能为空"));
            }
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(raw.trim().replace(",", ""));
            if (value.compareTo(BigDecimal.ZERO) < 0) {
                errors.add(new ProductCsvImportError(rowNo, column, column + "不能为负数"));
                return null;
            }
            return value;
        } catch (NumberFormatException _) {
            errors.add(new ProductCsvImportError(rowNo, column, column + "金额格式不合法：" + raw));
            return null;
        }
    }

    private record CategoryLookup(
            Map<String, Long> byNameOrCode,
            Map<Long, String> nameById) {

        static CategoryLookup from(List<ProductCategoryView> categories) {
            Map<String, Long> byNameOrCode = new HashMap<>();
            Map<Long, String> nameById = new HashMap<>();
            for (ProductCategoryView cat : categories) {
                nameById.put(cat.id(), cat.name());
                if (cat.name() != null && !cat.name().isBlank()) {
                    byNameOrCode.putIfAbsent(cat.name().trim().toLowerCase(Locale.ROOT), cat.id());
                }
                if (cat.code() != null && !cat.code().isBlank()) {
                    byNameOrCode.putIfAbsent(cat.code().trim().toLowerCase(Locale.ROOT), cat.id());
                }
            }
            return new CategoryLookup(byNameOrCode, nameById);
        }

        Long resolve(String rawName, String rawId) {
            if (rawId != null && !rawId.isBlank()) {
                try {
                    long id = Long.parseLong(rawId.trim());
                    if (nameById.containsKey(id)) {
                        return id;
                    }
                } catch (NumberFormatException _) {
                    return null;
                }
            }
            if (rawName != null && !rawName.isBlank()) {
                Long matched = byNameOrCode.get(rawName.trim().toLowerCase(Locale.ROOT));
                if (matched != null) {
                    return matched;
                }
                try {
                    long numericId = Long.parseLong(rawName.trim());
                    if (nameById.containsKey(numericId)) {
                        return numericId;
                    }
                } catch (NumberFormatException _) {
                    return null;
                }
            }
            return null;
        }

        String nameOf(long categoryId) {
            return nameById.get(categoryId);
        }
    }
}
