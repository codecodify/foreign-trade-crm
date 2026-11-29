package com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemView;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationItem;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationTermsAndPricing;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 外贸报价单产品明细持久化对象，对应 {@code crm_quotation_item} 表。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_quotation_item")
public class QuotationItemPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long quotationId;

    private Long productId;

    private String sku;

    private String productName;

    private String unit;

    private Integer quantity;

    private BigDecimal recommendedUnitPrice;

    private BigDecimal unitPrice;

    private BigDecimal totalPrice;

    private Integer belowMoq;

    private Integer belowFloorPrice;

    private String remark;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static QuotationItemPO fromNew(long quotationId, QuotationItem item, long operator, Instant now) {
        var po = new QuotationItemPO();
        po.setQuotationId(quotationId);
        po.setProductId(item.productId());
        po.setSku(item.sku());
        po.setProductName(item.productName());
        po.setUnit(item.unit());
        po.setQuantity(item.quantity());
        po.setRecommendedUnitPrice(item.recommendedUnitPrice());
        po.setUnitPrice(item.unitPrice());
        po.setTotalPrice(item.totalPrice());
        po.setBelowMoq(item.belowMoq() ? 1 : 0);
        po.setBelowFloorPrice(item.belowFloorPrice() ? 1 : 0);
        po.setRemark(item.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    QuotationItemView toView() {
        return new QuotationItemView(
                id,
                quotationId,
                productId,
                sku,
                productName,
                unit,
                quantity == null ? 1 : quantity,
                QuotationTermsAndPricing.scaleMoney(recommendedUnitPrice),
                QuotationTermsAndPricing.scaleMoney(unitPrice),
                QuotationTermsAndPricing.scaleMoney(totalPrice),
                belowMoq != null && belowMoq == 1,
                belowFloorPrice != null && belowFloorPrice == 1,
                remark);
    }
}
