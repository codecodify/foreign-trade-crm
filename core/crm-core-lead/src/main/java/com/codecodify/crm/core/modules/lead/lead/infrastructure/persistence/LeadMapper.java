package com.codecodify.crm.core.modules.lead.lead.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;

/**
 * 外贸线索表（{@code crm_lead}）MyBatis-Plus Mapper。
 */
@Mapper
public interface LeadMapper extends BaseMapper<LeadPO> {

    /** 按主键读取未删除的外贸线索（供详情查询与跨模块 LeadApi 使用，由应用层执行读权限校验）。 */
    @Select("""
            SELECT *
            FROM crm_lead
            WHERE id = #{id} AND deleted_millis = 0
            """)
    LeadPO selectRawById(@Param("id") long id);

    /** 按主键加行锁读取未删除的外贸线索。 */
    @Select("""
            SELECT *
            FROM crm_lead
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    LeadPO selectByIdForUpdate(@Param("id") long id);

    /** 逻辑删除线索并写入删除审计字段。 */
    @Update("""
            UPDATE crm_lead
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
