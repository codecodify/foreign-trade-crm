package com.codecodify.crm.core.modules.product.category.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/**
 * 产品分类表（{@code crm_product_category}）MyBatis-Plus Mapper。
 */
@Mapper
public interface ProductCategoryMapper extends BaseMapper<ProductCategoryPO> {

    /** 按主键加行锁读取未删除的产品分类。 */
    @Select("""
            SELECT *
            FROM crm_product_category
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    ProductCategoryPO selectByIdForUpdate(@Param("id") long id);

    /** 加锁查询指定父分类下是否存在未删除的直接子分类。 */
    @Select("""
            SELECT id
            FROM crm_product_category
            WHERE parent_id = #{parentId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveChildIdForUpdate(@Param("parentId") long parentId);

    /** 逻辑删除产品分类并写入删除审计字段。 */
    @Update("""
            UPDATE crm_product_category
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);

    /** 批量替换子孙分类的 ancestors 前缀。 */
    @Update("""
            UPDATE crm_product_category
            SET ancestors = CONCAT(#{newPrefix}, SUBSTRING(ancestors, CHAR_LENGTH(#{oldPrefix}) + 1)),
                updater = #{operator},
                update_time = #{updateTime}
            WHERE deleted_millis = 0
              AND (ancestors = #{oldPrefix} OR ancestors LIKE CONCAT(#{oldPrefix}, ',%'))
            """)
    int replaceDescendantAncestorsPrefix(@Param("oldPrefix") String oldPrefix,
                                         @Param("newPrefix") String newPrefix,
                                         @Param("operator") long operator,
                                         @Param("updateTime") Instant updateTime);

    /** 查询指定分类及其全部未删除子孙分类的 ID 列表。 */
    @Select("""
            SELECT id
            FROM crm_product_category
            WHERE deleted_millis = 0
              AND (id = #{categoryId}
                   OR ancestors LIKE CONCAT('%,', #{categoryId})
                   OR ancestors LIKE CONCAT('%,', #{categoryId}, ',%'))
            """)
    List<Long> selectSelfAndDescendantIds(@Param("categoryId") long categoryId);
}
