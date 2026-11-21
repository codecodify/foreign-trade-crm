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
 * 客户联系人表数据访问接口，负责 crm_contact 的查询、行锁读取与逻辑删除。
 */
@Mapper
public interface ContactMapper extends BaseMapper<ContactPO> {

    /** 按主键加行锁读取未删除联系人，不存在时返回 null。 */
    @Select("""
            SELECT *
            FROM crm_contact
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    ContactPO selectByIdForUpdate(@Param("id") long id);

    /** 加锁查询指定客户下是否存在未删除联系人（返回首条命中 ID）。 */
    @Select("""
            SELECT id
            FROM crm_contact
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerIdForUpdate(@Param("customerId") long customerId);

    /** 按创建时间与 ID 升序加行锁读取指定客户名下的全部未删除联系人。 */
    @Select("""
            SELECT *
            FROM crm_contact
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY create_time ASC, id ASC
            FOR UPDATE
            """)
    List<ContactPO> selectActiveByCustomerIdForUpdate(@Param("customerId") long customerId);

    /** 查询指定客户名下的全部未删除联系人（主联系人优先，其次按创建时间与 ID 升序）。 */
    @Select("""
            SELECT *
            FROM crm_contact
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY primary_contact DESC, create_time ASC, id ASC
            """)
    List<ContactPO> selectByCustomerId(@Param("customerId") long customerId);

    /** 查询指定客户的当前主联系人。 */
    @Select("""
            SELECT *
            FROM crm_contact
            WHERE customer_id = #{customerId} AND primary_contact = 1 AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            """)
    ContactPO selectPrimaryByCustomerId(@Param("customerId") long customerId);

    /** 批量查询多个客户的主联系人列表。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_contact
            WHERE primary_contact = 1 AND deleted_millis = 0 AND customer_id IN
            <foreach collection="customerIds" item="customerId" open="(" separator="," close=")">#{customerId}</foreach>
            ORDER BY id ASC
            </script>
            """)
    List<ContactPO> selectPrimariesByCustomerIds(@Param("customerIds") Collection<Long> customerIds);

    /** 逻辑删除联系人并写入删除审计字段，返回影响行数。 */
    @Update("""
            UPDATE crm_contact
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);

    /** 将被合并源客户名下的全部未删除联系人迁移至保留主客户。 */
    @Update("""
            <script>
            UPDATE crm_contact
            SET customer_id = #{targetCustomerId},
                <if test="clearSourcePrimary">
                  primary_contact = 0,
                </if>
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{sourceCustomerId}
              AND deleted_millis = 0
            </script>
            """)
    int migrateContactsToTargetCustomer(@Param("sourceCustomerId") long sourceCustomerId,
                                        @Param("targetCustomerId") long targetCustomerId,
                                        @Param("clearSourcePrimary") boolean clearSourcePrimary,
                                        @Param("operator") long operator,
                                        @Param("updateTime") Instant updateTime);
}
