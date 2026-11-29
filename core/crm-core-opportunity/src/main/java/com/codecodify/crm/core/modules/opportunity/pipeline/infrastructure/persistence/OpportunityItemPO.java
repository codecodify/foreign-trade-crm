package com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemView;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityForecast;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityItem;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 商机意向产品明细持久化对象，对应 {@code crm_opportunity_item} 表。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_opportunity_item")
public class OpportunityItemPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long opportunityId;

    private Long productId;

    private String sku;

    private String productName;

    private String unit;

    private Integer quantity;

    private BigDecimal unitPrice;

    private BigDecimal totalPrice;

    private String remark;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static OpportunityItemPO fromNew(long opportunityId, OpportunityItem item, long operator, Instant now) {
        var po = new OpportunityItemPO();
        po.setOpportunityId(opportunityId);
        po.setProductId(item.productId());
        po.setSku(item.sku());
        po.setProductName(item.productName());
        po.setUnit(item.unit());
        po.setQuantity(item.quantity());
        po.setUnitPrice(item.unitPrice());
        po.setTotalPrice(item.totalPrice());
        po.setRemark(item.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    OpportunityItemView toView() {
        return new OpportunityItemView(
                id,
                opportunityId,
                productId,
                sku,
                productName,
                unit,
                quantity == null ? 1 : quantity,
                OpportunityForecast.scaleMoney(unitPrice),
                OpportunityForecast.scaleMoney(totalPrice),
                remark);
    }
}
