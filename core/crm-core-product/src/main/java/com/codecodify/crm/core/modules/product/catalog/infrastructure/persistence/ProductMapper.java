package com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;

/**
 * 外贸产品档案表（{@code crm_product}）MyBatis-Plus Mapper。
 */
@Mapper
public interface ProductMapper extends BaseMapper<ProductPO> {

    /** 按主键加行锁读取未删除的产品档案。 */
    @Select("""
            SELECT *
            FROM crm_product
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    ProductPO selectByIdForUpdate(@Param("id") long id);

    /** 加锁查询指定分类下是否存在未删除的产品记录（供删除分类前置保护使用）。 */
    @Select("""
            SELECT id
            FROM crm_product
            WHERE category_id = #{categoryId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCategoryForUpdate(@Param("categoryId") long categoryId);

    /** 逻辑删除产品并写入删除审计字段。 */
    @Update("""
            UPDATE crm_product
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);
}
