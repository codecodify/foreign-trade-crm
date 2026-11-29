package com.codecodify.crm.core.modules.inquiry.inbox.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/**
 * 外贸询盘收件箱表（{@code crm_inquiry}）MyBatis-Plus Mapper。
 */
@Mapper
public interface InquiryMapper extends BaseMapper<InquiryPO> {

    /** 按主键读取未删除的外贸询盘（由应用层执行读权限校验）。 */
    @Select("""
            SELECT *
            FROM crm_inquiry
            WHERE id = #{id} AND deleted_millis = 0
            """)
    InquiryPO selectRawById(@Param("id") long id);

    /** 按主键加行锁读取未删除的外贸询盘。 */
    @Select("""
            SELECT *
            FROM crm_inquiry
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    InquiryPO selectByIdForUpdate(@Param("id") long id);

    /**
     * 原子条件更新抢单（仅当询盘处于 status = 2 待分配且 owner_user_id IS NULL 时更新成功）。
     */
    @Update("""
            UPDATE crm_inquiry
            SET status = 3,
                owner_user_id = #{ownerUserId},
                dept_id = #{deptId},
                assign_rule = 'CLAIMED',
                assign_time = #{assignTime},
                sla_deadline_time = #{slaDeadlineTime},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND status = 2
              AND owner_user_id IS NULL
              AND deleted_millis = 0
            """)
    int claimPendingInquiryConditionally(@Param("id") long id,
                                         @Param("ownerUserId") long ownerUserId,
                                         @Param("deptId") Long deptId,
                                         @Param("assignTime") Instant assignTime,
                                         @Param("slaDeadlineTime") Instant slaDeadlineTime,
                                         @Param("operator") long operator,
                                         @Param("updateTime") Instant updateTime);

    /** 统计指定负责人名下处于已分配（status = 3）尚未首次回复的待处理询盘条数。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_inquiry
            WHERE owner_user_id = #{ownerUserId}
              AND status = 3
              AND first_reply_at IS NULL
              AND deleted_millis = 0
            """)
    long countPendingReplyByOwner(@Param("ownerUserId") long ownerUserId);

    /** 统计公共待领询盘抢单池（status = 2 AND owner_user_id IS NULL）条数。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_inquiry
            WHERE status = 2
              AND owner_user_id IS NULL
              AND deleted_millis = 0
            """)
    long countPendingPoolInquiries();

    /** 分页查询公共待领询盘抢单池（status = 2 AND owner_user_id IS NULL）列表。 */
    @Select("""
            SELECT *
            FROM crm_inquiry
            WHERE status = 2
              AND owner_user_id IS NULL
              AND deleted_millis = 0
            ORDER BY id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<InquiryPO> selectPendingPoolInquiries(@Param("offset") int offset,
                                               @Param("limit") int limit);

    /** 统计指定负责人名下处于首次回复 SLA 预警或已超时的待回复询盘条数（供提醒中心汇总角标使用）。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_inquiry
            WHERE owner_user_id = #{ownerUserId}
              AND status = 3
              AND first_reply_at IS NULL
              AND sla_deadline_time IS NOT NULL
              AND sla_deadline_time <= #{thresholdTime}
              AND deleted_millis = 0
            """)
    long countSlaWarningByOwner(@Param("ownerUserId") long ownerUserId,
                                @Param("thresholdTime") Instant thresholdTime);

    /** 分页查询指定负责人名下处于首次回复 SLA 预警或已超时的待回复询盘列表（按 SLA 截止时间升序）。 */
    @Select("""
            SELECT *
            FROM crm_inquiry
            WHERE owner_user_id = #{ownerUserId}
              AND status = 3
              AND first_reply_at IS NULL
              AND sla_deadline_time IS NOT NULL
              AND sla_deadline_time <= #{thresholdTime}
              AND deleted_millis = 0
            ORDER BY sla_deadline_time ASC, id ASC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<InquiryPO> selectSlaWarningByOwner(@Param("ownerUserId") long ownerUserId,
                                            @Param("thresholdTime") Instant thresholdTime,
                                            @Param("offset") int offset,
                                            @Param("limit") int limit);

    /** 逻辑删除询盘并写入删除审计字段。 */
    @Update("""
            UPDATE crm_inquiry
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
