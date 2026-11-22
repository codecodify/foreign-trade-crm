package com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceTierView;
import com.codecodify.crm.core.modules.product.catalog.domain.model.PriceTier;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductPricing;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 产品数量价格阶梯持久化对象，对应 {@code crm_product_price_tier} 表。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_product_price_tier")
public class ProductPriceTierPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long productId;

    private Integer minQuantity;

    private Integer maxQuantity;

    private BigDecimal unitPrice;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static ProductPriceTierPO fromNew(long productId, PriceTier tier, long operator, Instant now) {
        var po = new ProductPriceTierPO();
        po.setProductId(productId);
        po.setMinQuantity(tier.minQuantity());
        po.setMaxQuantity(tier.maxQuantity());
        po.setUnitPrice(tier.unitPrice());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    ProductPriceTierView toView() {
        return new ProductPriceTierView(
                id,
                productId,
                minQuantity,
                maxQuantity,
                ProductPricing.scaleMoney(unitPrice));
    }
}
