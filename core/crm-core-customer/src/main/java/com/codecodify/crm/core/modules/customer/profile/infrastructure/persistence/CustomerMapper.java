package com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 客户表数据访问接口，负责 crm_customer 的查询、行锁读取与逻辑删除。
 */
@Mapper
public interface CustomerMapper extends BaseMapper<CustomerPO> {

    /** 按主键加行锁读取未删除客户，不存在时返回 null。 */
    @Select("""
            SELECT *
            FROM crm_customer
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    CustomerPO selectByIdForUpdate(@Param("id") long id);

    /** 按主键无锁读取未删除客户，供详情查询（随后由应用层执行 DataPermissionApi 校验）及跨模块 API 使用。 */
    @Select("""
            SELECT *
            FROM crm_customer
            WHERE id = #{id} AND deleted_millis = 0
            """)
    CustomerPO selectRawById(@Param("id") long id);

    /** 按主键集合批量读取未删除客户，按 ID 升序。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_customer
            WHERE deleted_millis = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            ORDER BY id
            </script>
            """)
    List<CustomerPO> selectRawByIds(@Param("ids") Collection<Long> ids);

    /** 供系统内部 API 回写成交状态、等级与跟进时间（调用方已在同事务内锁定该客户行）。 */
    @Update("""
            UPDATE crm_customer
            SET level = #{level},
                deal_status = #{dealStatus},
                contact_last_time = #{contactLastTime},
                contact_next_time = #{contactNextTime},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int updateSystemStateById(@Param("id") long id,
                              @Param("level") String level,
                              @Param("dealStatus") boolean dealStatus,
                              @Param("contactLastTime") Instant contactLastTime,
                              @Param("contactNextTime") Instant contactNextTime,
                              @Param("operator") long operator,
                              @Param("updateTime") Instant updateTime);

    /** 逻辑删除客户并写入删除审计字段，返回影响行数。 */
    @Update("""
            UPDATE crm_customer
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);
}
