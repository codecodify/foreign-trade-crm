package com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductView;
import com.codecodify.crm.core.modules.product.catalog.domain.model.Product;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductPricing;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 外贸产品档案持久化对象，对应 {@code crm_product} 表。
 * 负责与领域对象 {@link Product} 及只读视图 {@link ProductView} 之间的相互转换。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_product")
public class ProductPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String sku;

    private String name;

    private String nameEn;

    private Long categoryId;

    private String unit;

    private Integer moq;

    private String spec;

    private String hsCode;

    private String currency;

    private BigDecimal basePrice;

    private BigDecimal floorPrice;

    private BigDecimal costPrice;

    private Integer status;

    private String remark;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static ProductPO fromNew(Product product, long operator, Instant now) {
        var po = new ProductPO();
        po.setSku(product.sku());
        po.setName(product.name());
        po.setNameEn(product.nameEn());
        po.setCategoryId(product.categoryId());
        po.setUnit(product.unit());
        po.setMoq(product.moq());
        po.setSpec(product.spec());
        po.setHsCode(product.hsCode());
        po.setCurrency(product.currency());
        po.setBasePrice(product.basePrice());
        po.setFloorPrice(product.floorPrice());
        po.setCostPrice(product.costPrice());
        po.setStatus(product.status().code());
        po.setRemark(product.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    Product toDomain() {
        ProductPricing pricing = new ProductPricing(currency, basePrice, floorPrice, costPrice);
        return Product.restore(
                id,
                sku,
                name,
                nameEn,
                categoryId,
                unit,
                moq == null ? 1 : moq,
                spec,
                hsCode,
                pricing,
                ProductStatus.fromCodeOrDefault(status),
                remark);
    }

    ProductView toView() {
        return new ProductView(
                id,
                sku,
                name,
                nameEn,
                categoryId,
                null,
                unit,
                moq == null ? 1 : moq,
                spec,
                hsCode,
                currency,
                ProductPricing.scaleMoney(basePrice),
                ProductPricing.scaleMoney(floorPrice),
                ProductPricing.scaleMoney(costPrice),
                status == null ? ProductStatus.ENABLED.code() : status,
                remark,
                List.of(),
                createTime);
    }
}
