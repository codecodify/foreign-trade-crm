package com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 商机意向产品明细子表（{@code crm_opportunity_item}）MyBatis-Plus Mapper。
 */
@Mapper
public interface OpportunityItemMapper extends BaseMapper<OpportunityItemPO> {

    /** 逻辑删除指定商机名下的全部未删除产品明细。 */
    @Update("""
            UPDATE crm_opportunity_item
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE opportunity_id = #{opportunityId} AND deleted_millis = 0
            """)
    int logicalDeleteByOpportunityId(@Param("opportunityId") long opportunityId,
                                     @Param("operator") long operator,
                                     @Param("updateTime") Instant updateTime,
                                     @Param("deletedMillis") long deletedMillis);

    /** 查询指定商机名下的全部未删除产品明细。 */
    @Select("""
            SELECT *
            FROM crm_opportunity_item
            WHERE opportunity_id = #{opportunityId} AND deleted_millis = 0
            ORDER BY id ASC
            """)
    List<OpportunityItemPO> selectByOpportunityId(@Param("opportunityId") long opportunityId);

    /** 批量查询多个商机名下的未删除产品明细。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_opportunity_item
            WHERE deleted_millis = 0 AND opportunity_id IN
            <foreach collection="opportunityIds" item="opportunityId" open="(" separator="," close=")">#{opportunityId}</foreach>
            ORDER BY opportunity_id ASC, id ASC
            </script>
            """)
    List<OpportunityItemPO> selectByOpportunityIds(@Param("opportunityIds") Collection<Long> opportunityIds);

    /** 加锁查询指定产品是否仍被未删除的商机产品明细引用（供删除产品前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_opportunity_item
            WHERE product_id = #{productId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByProductIdForUpdate(@Param("productId") long productId);
}
