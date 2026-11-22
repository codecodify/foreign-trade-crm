package com.codecodify.crm.core.modules.product.api;

import com.codecodify.crm.core.modules.product.api.dto.ProductCategoryDto;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import com.codecodify.crm.core.modules.product.api.dto.QuotePriceEvaluationDto;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 跨模块产品与分类查询、产品线默认负责人解析及报价阶梯价与底价红线计算接口。
 */
public interface ProductApi {

    /** 按主键查询未删除的产品档案（含数量价格阶梯）。 */
    Optional<ProductDto> getProduct(long id);

    /** 批量按主键查询未删除的产品档案；入参为 null 或空时返回空列表。 */
    List<ProductDto> getProducts(Collection<Long> ids);

    /** 按 SKU 编码（自动大写规范化）查询未删除的产品档案。 */
    Optional<ProductDto> getProductBySku(String sku);

    /** 按主键查询未删除的产品分类。 */
    Optional<ProductCategoryDto> getCategory(long categoryId);

    /**
     * 解析指定产品分类（或沿其父分类链向上回溯）的产品线默认负责人用户 ID，
     * 供询盘模块按产品线自动分配询盘使用。
     */
    Optional<Long> resolveCategoryOwnerUserId(long categoryId);

    /**
     * 评估指定产品在给定采购数量与拟报单价下的阶梯指导价、MOQ 满足情况与是否低于底价（触发主管审批）。
     */
    QuotePriceEvaluationDto evaluateQuotePrice(long productId, int quantity, BigDecimal quotedUnitPrice);
}
