package com.codecodify.crm.core.modules.product.category.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;
import com.codecodify.crm.core.modules.product.category.domain.model.CategoryStatus;
import com.codecodify.crm.core.modules.product.category.domain.model.ProductCategory;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 产品分类持久化对象，对应 {@code crm_product_category} 表。
 * 负责与领域对象 {@link ProductCategory} 及只读视图 {@link ProductCategoryView} 之间的相互转换。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_product_category")
public class ProductCategoryPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long parentId;

    private String ancestors;

    private String name;

    private String code;

    private Long ownerUserId;

    private Integer sort;

    private Integer status;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static ProductCategoryPO fromNew(ProductCategory category, long operator, Instant now) {
        var po = new ProductCategoryPO();
        po.setParentId(category.parentId());
        po.setAncestors(category.ancestors());
        po.setName(category.name());
        po.setCode(category.code());
        po.setOwnerUserId(category.ownerUserId());
        po.setSort(category.sort());
        po.setStatus(category.status().code());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    ProductCategory toDomain() {
        return ProductCategory.restore(
                id,
                parentId == null ? 0L : parentId,
                ancestors,
                name,
                code,
                ownerUserId,
                sort == null ? 0 : sort,
                CategoryStatus.fromCodeOrDefault(status));
    }

    ProductCategoryView toView() {
        return new ProductCategoryView(
                id,
                parentId == null ? 0L : parentId,
                ancestors,
                name,
                code,
                ownerUserId,
                null,
                sort == null ? 0 : sort,
                status == null ? CategoryStatus.ENABLED.code() : status,
                createTime);
    }
}
