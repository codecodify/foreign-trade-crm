package com.codecodify.crm.core.modules.activity.followup.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 销售跟进记录表（{@code crm_follow_up}）MyBatis-Plus Mapper。
 */
@Mapper
public interface FollowUpMapper extends BaseMapper<FollowUpPO> {

    /** 按主键加行锁读取未删除的跟进记录。 */
    @Select("""
            SELECT *
            FROM crm_follow_up
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    FollowUpPO selectByIdForUpdate(@Param("id") long id);

    /** 加锁查询指定客户下是否存在未删除的跟进记录（供删除客户前置保护使用）。 */
    @Select("""
            SELECT id
            FROM crm_follow_up
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerIdForUpdate(@Param("customerId") long customerId);

    /** 加锁查询指定业务对象（biz_type + biz_id）下是否存在未删除的跟进记录（供删除业务单据前置保护使用）。 */
    @Select("""
            SELECT id
            FROM crm_follow_up
            WHERE biz_type = #{bizType}
              AND biz_id = #{bizId}
              AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByBizForUpdate(@Param("bizType") String bizType,
                                      @Param("bizId") long bizId);

    /** 逻辑删除跟进记录并写入删除审计字段。 */
    @Update("""
            UPDATE crm_follow_up
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);

    /** 将源业务对象（如线索或被合并客户）名下的全部未删除跟进记录批量迁移至目标业务对象与客户。 */
    @Update("""
            UPDATE crm_follow_up
            SET biz_type = #{targetBizType},
                biz_id = #{targetBizId},
                customer_id = #{targetCustomerId},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE biz_type = #{sourceBizType}
              AND biz_id = #{sourceBizId}
              AND deleted_millis = 0
            """)
    int migrateByBiz(@Param("sourceBizType") String sourceBizType,
                     @Param("sourceBizId") long sourceBizId,
                     @Param("targetBizType") String targetBizType,
                     @Param("targetBizId") long targetBizId,
                     @Param("targetCustomerId") Long targetCustomerId,
                     @Param("operator") long operator,
                     @Param("updateTime") Instant updateTime);

    /** 客户合并时将源客户名下的全部关联跟进记录（含商机等挂载在源客户下的跟进）归并至保留主客户。 */
    @Update("""
            UPDATE crm_follow_up
            SET customer_id = #{targetCustomerId},
                biz_id = CASE WHEN biz_type = 'customer' AND biz_id = #{sourceCustomerId}
                              THEN #{targetCustomerId}
                              ELSE biz_id
                         END,
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{sourceCustomerId}
              AND deleted_millis = 0
            """)
    int rebindCustomerFollowUps(@Param("sourceCustomerId") long sourceCustomerId,
                                @Param("targetCustomerId") long targetCustomerId,
                                @Param("operator") long operator,
                                @Param("updateTime") Instant updateTime);

    /** 统计指定员工在给定时间区间 [startTime, endTime) 内的有效跟进次数。 */
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM crm_follow_up
            WHERE owner_user_id = #{ownerUserId}
              AND deleted_millis = 0
              <if test="startTime != null">
                AND follow_up_time &gt;= #{startTime}
              </if>
              <if test="endTime != null">
                AND follow_up_time &lt; #{endTime}
              </if>
            </script>
            """)
    long countByOwnerAndTimeRange(@Param("ownerUserId") long ownerUserId,
                                  @Param("startTime") Instant startTime,
                                  @Param("endTime") Instant endTime);

    /**
     * 供看板统计：指定时间区间内到期的跟进计划数，计划以每条跟进记录登记的下次联系时间计。
     * 本表不自动做数据权限过滤，范围由应用层解析后传入：deptIds 为 null 表示全部数据，
     * 否则只统计记录人是本人、或记录人当时所属部门在给定范围内的记录。
     */
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM crm_follow_up p
            WHERE p.deleted_millis = 0
              AND p.next_contact_time &gt;= #{startTime}
              AND p.next_contact_time &lt; #{endTime}
              <if test="deptIds != null">
              AND (p.owner_user_id = #{currentUserId}
                <if test="!deptIds.isEmpty()">
                OR p.dept_id IN
                <foreach collection="deptIds" item="deptId" open="(" separator="," close=")">#{deptId}</foreach>
                </if>
              )
              </if>
            </script>
            """)
    long countDuePlans(@Param("startTime") Instant startTime,
                       @Param("endTime") Instant endTime,
                       @Param("currentUserId") long currentUserId,
                       @Param("deptIds") Collection<Long> deptIds);

    /**
     * 供看板统计：到期的跟进计划中已完成的数量。计划登记之后、截止 endTime，同一业务对象（biz_type + biz_id）
     * 又产生了跟进记录即视为完成；范围规则与 {@link #countDuePlans} 一致。
     */
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM crm_follow_up p
            WHERE p.deleted_millis = 0
              AND p.next_contact_time &gt;= #{startTime}
              AND p.next_contact_time &lt; #{endTime}
              <if test="deptIds != null">
              AND (p.owner_user_id = #{currentUserId}
                <if test="!deptIds.isEmpty()">
                OR p.dept_id IN
                <foreach collection="deptIds" item="deptId" open="(" separator="," close=")">#{deptId}</foreach>
                </if>
              )
              </if>
              AND EXISTS (
                  SELECT 1
                  FROM crm_follow_up f
                  WHERE f.deleted_millis = 0
                    AND f.biz_type = p.biz_type
                    AND f.biz_id = p.biz_id
                    AND f.follow_up_time &gt; p.follow_up_time
                    AND f.follow_up_time &lt; #{endTime}
              )
            </script>
            """)
    long countDonePlans(@Param("startTime") Instant startTime,
                        @Param("endTime") Instant endTime,
                        @Param("currentUserId") long currentUserId,
                        @Param("deptIds") Collection<Long> deptIds);

    /** 按业务类型与业务记录 ID 查询全部未删除跟进记录（按跟进时间倒序、ID 倒序）。 */
    @Select("""
            SELECT *
            FROM crm_follow_up
            WHERE biz_type = #{bizType}
              AND biz_id = #{bizId}
              AND deleted_millis = 0
            ORDER BY follow_up_time DESC, id DESC
            """)
    List<FollowUpPO> selectByBiz(@Param("bizType") String bizType,
                                 @Param("bizId") long bizId);
}
