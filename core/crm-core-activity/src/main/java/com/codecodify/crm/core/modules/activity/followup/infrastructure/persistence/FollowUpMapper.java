package com.codecodify.crm.core.modules.activity.followup.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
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
