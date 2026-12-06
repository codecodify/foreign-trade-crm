package com.codecodify.crm.core.modules.inquiry.inbox.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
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

    /** 加锁查询指定客户名下是否存在未删除的询盘（供删除客户前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_inquiry
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerForUpdate(@Param("customerId") long customerId);

    /** 加锁查询指定产品是否仍被未删除的询盘引用（供删除产品前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_inquiry
            WHERE product_id = #{productId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByProductForUpdate(@Param("productId") long productId);

    /** 加锁查询指定线索是否仍被未删除的询盘引用（供删除线索前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_inquiry
            WHERE lead_id = #{leadId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByLeadForUpdate(@Param("leadId") long leadId);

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

    /** 重复客户合并时将被合并源客户名下的询盘归并到保留主客户名下。 */
    @Update("""
            <script>
            UPDATE crm_inquiry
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
    int rebindCustomerInquiries(@Param("sourceCustomerId") long sourceCustomerId,
                                @Param("targetCustomerId") long targetCustomerId,
                                @Param("targetOwnerUserId") Long targetOwnerUserId,
                                @Param("targetDeptId") Long targetDeptId,
                                @Param("operator") long operator,
                                @Param("updateTime") Instant updateTime);

    /**
     * 供看板统计：汇总指定时间区间内新建的询盘。本语句不登记数据权限豁免，
     * 数据权限拦截器会按当前登录用户的范围追加行级条件，结果只包含其可见的询盘。
     */
    @Select("""
            SELECT COUNT(*) AS createdCount,
                   COALESCE(SUM(CASE WHEN status = 6 THEN 1 ELSE 0 END), 0) AS ignoredCount,
                   COALESCE(SUM(CASE WHEN status <> 6 AND grade <> 'SPAM' THEN 1 ELSE 0 END), 0) AS validCount,
                   COALESCE(SUM(CASE WHEN status = 5 THEN 1 ELSE 0 END), 0) AS convertedCount,
                   COALESCE(SUM(CASE WHEN first_reply_at IS NOT NULL THEN 1 ELSE 0 END), 0) AS repliedCount,
                   ROUND(AVG(CASE WHEN first_reply_at IS NOT NULL AND status <> 6 AND grade <> 'SPAM'
                                  THEN UNIX_TIMESTAMP(first_reply_at) - UNIX_TIMESTAMP(create_time) END), 3)
                       AS avgFirstReplySeconds
            FROM crm_inquiry
            WHERE deleted_millis = 0
              AND create_time >= #{startTime}
              AND create_time < #{endTime}
            """)
    InquiryStatisticsRow selectStatisticsRow(@Param("startTime") Instant startTime,
                                             @Param("endTime") Instant endTime);

    /**
     * 看板询盘概览统计行。平均首响时长只统计有效询盘（未忽略且分级不是垃圾），按自然时间的秒数计，
     * 没有已回复的有效询盘时为 null。
     */
    record InquiryStatisticsRow(
            long createdCount,
            long ignoredCount,
            long validCount,
            long convertedCount,
            long repliedCount,
            BigDecimal avgFirstReplySeconds) {
    }

    /**
     * 供看板统计：取出指定时间区间内已登记首次回复的有效询盘（未忽略且分级不是垃圾）的负责人、创建时刻与首次回复时刻，
     * 供应用层按各负责人的工作作息计算工作时间内的首响时长。与 selectStatisticsRow 一样受数据权限拦截器过滤。
     */
    @Select("""
            SELECT owner_user_id AS ownerUserId, create_time AS createTime, first_reply_at AS firstReplyAt
            FROM crm_inquiry
            WHERE deleted_millis = 0
              AND first_reply_at IS NOT NULL
              AND status <> 6
              AND grade <> 'SPAM'
              AND create_time >= #{startTime}
              AND create_time < #{endTime}
            """)
    List<InquiryFirstReplyRow> selectFirstReplyRows(@Param("startTime") Instant startTime,
                                                     @Param("endTime") Instant endTime);

    /** 看板询盘首响时长计算行。 */
    record InquiryFirstReplyRow(Long ownerUserId, Instant createTime, Instant firstReplyAt) {
    }

    /** 统计指定负责人名下处于已分配或已回复（status IN (3, 4)）的进行中询盘条数（用于员工离职交接盘点）。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_inquiry
            WHERE owner_user_id = #{ownerUserId}
              AND status IN (3, 4)
              AND deleted_millis = 0
            """)
    long countActiveByOwner(@Param("ownerUserId") long ownerUserId);

    /** 员工离职一键交接：将被交接人名下的进行中询盘全量转交给接收人。 */
    @Update("""
            UPDATE crm_inquiry
            SET owner_user_id = #{targetUserId},
                dept_id = #{targetDeptId},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE owner_user_id = #{fromUserId}
              AND status IN (3, 4)
              AND deleted_millis = 0
            """)
    int reassignActiveByOwner(@Param("fromUserId") long fromUserId,
                              @Param("targetUserId") long targetUserId,
                              @Param("targetDeptId") Long targetDeptId,
                              @Param("operator") long operator,
                              @Param("updateTime") Instant updateTime);
}
