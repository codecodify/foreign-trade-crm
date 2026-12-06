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

    /** 加锁查询指定客户名下是否存在未删除的线索（供删除客户前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_lead
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerForUpdate(@Param("customerId") long customerId);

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

    /** 重复客户合并时将被合并源客户名下的线索归并到保留主客户名下。 */
    @Update("""
            <script>
            UPDATE crm_lead
            SET customer_id = #{targetCustomerId},
                <if test="targetOwnerUserId != null">
                owner_user_id = #{targetOwnerUserId},
                dept_id = #{targetDeptId},
                </if>
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{sourceCustomerId}
              AND deleted_millis = 0
            </script>
            """)
    int rebindCustomerLeads(@Param("sourceCustomerId") long sourceCustomerId,
                            @Param("targetCustomerId") long targetCustomerId,
                            @Param("targetOwnerUserId") Long targetOwnerUserId,
                            @Param("targetDeptId") Long targetDeptId,
                            @Param("operator") long operator,
                            @Param("updateTime") Instant updateTime);

    /** 统计指定负责人名下尚未转化且未作废的线索数量（用于员工离职交接盘点）。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_lead
            WHERE owner_user_id = #{ownerUserId}
              AND status IN (0, 1)
              AND deleted_millis = 0
            """)
    long countActiveByOwner(@Param("ownerUserId") long ownerUserId);

    /** 员工离职一键交接：将该员工名下尚未转化且未作废的线索全量转交给接收人。 */
    @Update("""
            UPDATE crm_lead
            SET owner_user_id = #{targetUserId},
                dept_id = #{targetDeptId},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE owner_user_id = #{fromUserId}
              AND status IN (0, 1)
              AND deleted_millis = 0
            """)
    int reassignActiveByOwner(@Param("fromUserId") long fromUserId,
                              @Param("targetUserId") long targetUserId,
                              @Param("targetDeptId") Long targetDeptId,
                              @Param("operator") long operator,
                              @Param("updateTime") Instant updateTime);
}
