package com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 产品数量价格阶梯表（{@code crm_product_price_tier}）MyBatis-Plus Mapper。
 */
@Mapper
public interface ProductPriceTierMapper extends BaseMapper<ProductPriceTierPO> {

    /** 逻辑删除指定产品名下的全部未删除价格阶梯。 */
    @Update("""
            UPDATE crm_product_price_tier
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE product_id = #{productId} AND deleted_millis = 0
            """)
    int logicalDeleteByProductId(@Param("productId") long productId,
                                 @Param("operator") long operator,
                                 @Param("updateTime") Instant updateTime,
                                 @Param("deletedMillis") long deletedMillis);

    /** 查询指定产品名下的全部未删除价格阶梯（按 min_quantity 升序）。 */
    @Select("""
            SELECT *
            FROM crm_product_price_tier
            WHERE product_id = #{productId} AND deleted_millis = 0
            ORDER BY min_quantity ASC, id ASC
            """)
    List<ProductPriceTierPO> selectByProductId(@Param("productId") long productId);

    /** 批量查询多个产品的全部未删除价格阶梯（按 product_id、min_quantity 升序）。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_product_price_tier
            WHERE deleted_millis = 0 AND product_id IN
            <foreach collection="productIds" item="productId" open="(" separator="," close=")">#{productId}</foreach>
            ORDER BY product_id ASC, min_quantity ASC, id ASC
            </script>
            """)
    List<ProductPriceTierPO> selectByProductIds(@Param("productIds") Collection<Long> productIds);
}
