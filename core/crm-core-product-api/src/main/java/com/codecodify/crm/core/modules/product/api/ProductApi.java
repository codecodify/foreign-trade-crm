package com.codecodify.crm.core.modules.product.api;

import com.codecodify.crm.core.modules.product.api.dto.ProductCategoryDto;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import com.codecodify.crm.core.modules.product.api.dto.QuotePriceEvaluationDto;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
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

    /**
     * 在当前写事务内按产品 ID 升序逐个对产品行加排他锁，返回加锁读到的未删除产品（以产品 ID 为键）；
     * 不存在或已删除的产品不会出现在结果中，入参为 null 或空时返回空映射。
     * <p>下游模块在明细里引用产品（商机产品明细、报价单产品明细等）之前调用：先锁产品行、再写明细，
     * 使其与产品删除串行执行，避免产品刚被删除又写入一条引用它的明细。
     * 必须在调用方的写事务内调用，事务结束前锁一直持有；加锁顺序约定为客户在前、商机次之、产品最后。
     */
    default Map<Long, ProductDto> lockProducts(Collection<Long> productIds) {
        throw new UnsupportedOperationException("lockProducts 未实现");
    }
}
