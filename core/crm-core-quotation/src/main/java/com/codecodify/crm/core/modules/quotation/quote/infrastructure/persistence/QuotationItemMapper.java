package com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 外贸报价单产品明细子表（{@code crm_quotation_item}）MyBatis-Plus Mapper。
 */
@Mapper
public interface QuotationItemMapper extends BaseMapper<QuotationItemPO> {

    /** 逻辑删除指定报价单名下的全部未删除产品明细。 */
    @Update("""
            UPDATE crm_quotation_item
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE quotation_id = #{quotationId} AND deleted_millis = 0
            """)
    int logicalDeleteByQuotationId(@Param("quotationId") long quotationId,
                                   @Param("operator") long operator,
                                   @Param("updateTime") Instant updateTime,
                                   @Param("deletedMillis") long deletedMillis);

    /** 查询指定报价单名下的全部未删除产品明细。 */
    @Select("""
            SELECT *
            FROM crm_quotation_item
            WHERE quotation_id = #{quotationId} AND deleted_millis = 0
            ORDER BY id ASC
            """)
    List<QuotationItemPO> selectByQuotationId(@Param("quotationId") long quotationId);

    /** 批量查询多个报价单名下的未删除产品明细。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_quotation_item
            WHERE deleted_millis = 0 AND quotation_id IN
            <foreach collection="quotationIds" item="quotationId" open="(" separator="," close=")">#{quotationId}</foreach>
            ORDER BY quotation_id ASC, id ASC
            </script>
            """)
    List<QuotationItemPO> selectByQuotationIds(@Param("quotationIds") Collection<Long> quotationIds);

    /** 加锁查询指定产品是否仍被未删除的报价单产品明细引用（供删除产品前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_quotation_item
            WHERE product_id = #{productId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByProductIdForUpdate(@Param("productId") long productId);
}
