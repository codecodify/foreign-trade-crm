package com.codecodify.crm.core.modules.product.catalog.domain.model;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 外贸产品档案领域聚合根。
 */
public final class Product {

    public static final int MAX_SKU_LENGTH = 64;
    public static final int MAX_NAME_LENGTH = 128;
    public static final int MAX_NAME_EN_LENGTH = 255;
    public static final int MAX_UNIT_LENGTH = 32;
    public static final int MAX_SPEC_LENGTH = 255;
    public static final int MAX_HS_CODE_LENGTH = 32;
    public static final int MAX_REMARK_LENGTH = 1_000;
    private static final Pattern SKU_PATTERN = Pattern.compile("^[A-Z0-9._/-]{1,64}$");

    public enum Change {
        SKU,
        NAME,
        NAME_EN,
        CATEGORY,
        UNIT,
        MOQ,
        SPEC,
        HS_CODE,
        PRICING,
        STATUS,
        REMARK
    }

    private final Long id;
    private String sku;
    private String name;
    private String nameEn;
    private long categoryId;
    private String unit;
    private int moq;
    private String spec;
    private String hsCode;
    private ProductPricing pricing;
    private ProductStatus status;
    private String remark;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Product(
            Long id,
            String sku,
            String name,
            String nameEn,
            long categoryId,
            String unit,
            int moq,
            String spec,
            String hsCode,
            ProductPricing pricing,
            ProductStatus status,
            String remark) {
        if (categoryId <= 0L) {
            throw new InvalidParameterException("categoryId 必须大于 0");
        }
        if (moq < 1) {
            throw new InvalidParameterException("最小起订量 moq 必须大于等于 1");
        }
        this.id = id;
        this.sku = normalizeAndValidateSku(sku);
        this.name = requireValidName(name);
        this.nameEn = normalizeOptionalText(nameEn, MAX_NAME_EN_LENGTH, "nameEn");
        this.categoryId = categoryId;
        this.unit = normalizeUnit(unit);
        this.moq = moq;
        this.spec = normalizeOptionalText(spec, MAX_SPEC_LENGTH, "spec");
        this.hsCode = normalizeOptionalText(hsCode, MAX_HS_CODE_LENGTH, "hsCode");
        this.pricing = Objects.requireNonNull(pricing, "pricing 不能为空");
        this.status = Objects.requireNonNull(status, "status 不能为空");
        this.remark = normalizeOptionalText(remark, MAX_REMARK_LENGTH, "remark");
    }

    /** 构造新建产品档案聚合根。 */
    public static Product create(
            String sku,
            String name,
            String nameEn,
            long categoryId,
            String unit,
            Integer moq,
            String spec,
            String hsCode,
            ProductPricing pricing,
            ProductStatus status,
            String remark) {
        return new Product(
                null,
                sku,
                name,
                nameEn,
                categoryId,
                unit,
                moq == null ? 1 : moq,
                spec,
                hsCode,
                pricing,
                status == null ? ProductStatus.ENABLED : status,
                remark);
    }

    /** 从持久化行恢复产品档案聚合根。 */
    public static Product restore(
            long id,
            String sku,
            String name,
            String nameEn,
            long categoryId,
            String unit,
            int moq,
            String spec,
            String hsCode,
            ProductPricing pricing,
            ProductStatus status,
            String remark) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new Product(
                id,
                sku,
                name,
                nameEn,
                categoryId,
                unit,
                moq,
                spec,
                hsCode,
                pricing,
                status,
                remark);
    }

    /** 按 FieldChange 局部更新产品基础信息与三级价格体系。 */
    public void update(
            FieldChange<String> skuChange,
            FieldChange<String> nameChange,
            FieldChange<String> nameEnChange,
            FieldChange<Long> categoryIdChange,
            FieldChange<String> unitChange,
            FieldChange<Integer> moqChange,
            FieldChange<String> specChange,
            FieldChange<String> hsCodeChange,
            FieldChange<String> currencyChange,
            FieldChange<BigDecimal> basePriceChange,
            FieldChange<BigDecimal> floorPriceChange,
            FieldChange<BigDecimal> costPriceChange,
            FieldChange<Integer> statusChange,
            FieldChange<String> remarkChange) {
        skuChange.ifSupplied(rawSku -> {
            String newSku = normalizeAndValidateSku(rawSku);
            if (!Objects.equals(this.sku, newSku)) {
                this.sku = newSku;
                this.changes.add(Change.SKU);
            }
        });
        nameChange.ifSupplied(rawName -> {
            String newName = requireValidName(rawName);
            if (!Objects.equals(this.name, newName)) {
                this.name = newName;
                this.changes.add(Change.NAME);
            }
        });
        nameEnChange.ifSupplied(rawNameEn -> {
            String newNameEn = normalizeOptionalText(rawNameEn, MAX_NAME_EN_LENGTH, "nameEn");
            if (!Objects.equals(this.nameEn, newNameEn)) {
                this.nameEn = newNameEn;
                this.changes.add(Change.NAME_EN);
            }
        });
        categoryIdChange.ifSupplied(newCategoryId -> {
            if (newCategoryId == null || newCategoryId <= 0L) {
                throw new InvalidParameterException("categoryId 必须大于 0");
            }
            if (this.categoryId != newCategoryId) {
                this.categoryId = newCategoryId;
                this.changes.add(Change.CATEGORY);
            }
        });
        unitChange.ifSupplied(rawUnit -> {
            String newUnit = normalizeUnit(rawUnit);
            if (!Objects.equals(this.unit, newUnit)) {
                this.unit = newUnit;
                this.changes.add(Change.UNIT);
            }
        });
        moqChange.ifSupplied(newMoq -> {
            if (newMoq == null || newMoq < 1) {
                throw new InvalidParameterException("最小起订量 moq 必须大于等于 1");
            }
            if (this.moq != newMoq) {
                this.moq = newMoq;
                this.changes.add(Change.MOQ);
            }
        });
        specChange.ifSupplied(rawSpec -> {
            String newSpec = normalizeOptionalText(rawSpec, MAX_SPEC_LENGTH, "spec");
            if (!Objects.equals(this.spec, newSpec)) {
                this.spec = newSpec;
                this.changes.add(Change.SPEC);
            }
        });
        hsCodeChange.ifSupplied(rawHsCode -> {
            String newHsCode = normalizeOptionalText(rawHsCode, MAX_HS_CODE_LENGTH, "hsCode");
            if (!Objects.equals(this.hsCode, newHsCode)) {
                this.hsCode = newHsCode;
                this.changes.add(Change.HS_CODE);
            }
        });

        if (currencyChange.supplied() || basePriceChange.supplied()
                || floorPriceChange.supplied() || costPriceChange.supplied()) {
            String newCurrency = currencyChange.supplied() ? currencyChange.orElseNull() : this.pricing.currency();
            BigDecimal newBase = basePriceChange.supplied() ? basePriceChange.orElseNull() : this.pricing.basePrice();
            BigDecimal newFloor = floorPriceChange.supplied() ? floorPriceChange.orElseNull() : this.pricing.floorPrice();
            BigDecimal newCost = costPriceChange.supplied() ? costPriceChange.orElseNull() : this.pricing.costPrice();
            ProductPricing newPricing = new ProductPricing(newCurrency, newBase, newFloor, newCost);
            if (!Objects.equals(this.pricing, newPricing)) {
                this.pricing = newPricing;
                this.changes.add(Change.PRICING);
            }
        }

        statusChange.ifSupplied(rawStatus -> {
            if (rawStatus == null) {
                throw new InvalidParameterException("status 不能为空");
            }
            ProductStatus newStatus = ProductStatus.fromCode(rawStatus);
            if (this.status != newStatus) {
                this.status = newStatus;
                this.changes.add(Change.STATUS);
            }
        });
        remarkChange.ifSupplied(rawRemark -> {
            String newRemark = normalizeOptionalText(rawRemark, MAX_REMARK_LENGTH, "remark");
            if (!Objects.equals(this.remark, newRemark)) {
                this.remark = newRemark;
                this.changes.add(Change.REMARK);
            }
        });
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("未持久化产品尚未分配 ID");
        }
        return id;
    }

    public String sku() {
        return sku;
    }

    public String name() {
        return name;
    }

    public String nameEn() {
        return nameEn;
    }

    public long categoryId() {
        return categoryId;
    }

    public String unit() {
        return unit;
    }

    public int moq() {
        return moq;
    }

    public String spec() {
        return spec;
    }

    public String hsCode() {
        return hsCode;
    }

    public ProductPricing pricing() {
        return pricing;
    }

    public String currency() {
        return pricing.currency();
    }

    public BigDecimal basePrice() {
        return pricing.basePrice();
    }

    public BigDecimal floorPrice() {
        return pricing.floorPrice();
    }

    public BigDecimal costPrice() {
        return pricing.costPrice();
    }

    public ProductStatus status() {
        return status;
    }

    public String remark() {
        return remark;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }

    public static String normalizeAndValidateSku(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("产品编码 sku 不能为空");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!SKU_PATTERN.matcher(normalized).matches()) {
            throw new InvalidParameterException("产品 SKU 仅允许 1..64 位字母、数字、点(.)、斜杠(/)、连字符(-)或下划线(_)");
        }
        return normalized;
    }

    private static String requireValidName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("产品中文品名 name 不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new InvalidParameterException("产品名称长度不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        return trimmed;
    }

    private static String normalizeUnit(String raw) {
        if (raw == null || raw.isBlank()) {
            return "PCS";
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (trimmed.length() > MAX_UNIT_LENGTH) {
            throw new InvalidParameterException("计量单位 unit 长度不能超过 " + MAX_UNIT_LENGTH + " 个字符");
        }
        return trimmed;
    }

    private static String normalizeOptionalText(String raw, int maxLen, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new InvalidParameterException(field + " 长度不能超过 " + maxLen + " 个字符");
        }
        return trimmed;
    }
}
