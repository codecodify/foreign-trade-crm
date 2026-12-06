package com.codecodify.crm.core.modules.activity.task.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/**
 * 销售待办任务表（{@code crm_activity_task}）MyBatis-Plus Mapper。
 */
@Mapper
public interface ActivityTaskMapper extends BaseMapper<ActivityTaskPO> {

    /** 按主键加行锁读取未删除的待办任务。 */
    @Select("""
            SELECT *
            FROM crm_activity_task
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    ActivityTaskPO selectByIdForUpdate(@Param("id") long id);

    /** 按主键读取单条未删除待办任务（由应用层执行 DataPermissionApi 读权限校验）。 */
    @Select("""
            SELECT *
            FROM crm_activity_task
            WHERE id = #{id} AND deleted_millis = 0
            """)
    ActivityTaskPO selectRawById(@Param("id") long id);

    /** 逻辑删除待办任务并写入删除审计字段。 */
    @Update("""
            UPDATE crm_activity_task
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);

    /** 客户转移时将该客户下原负责人尚未完成的待办任务（status = 0）批量转交给新负责人。 */
    @Update("""
            <script>
            UPDATE crm_activity_task
            SET assignee_user_id = #{toUserId},
                dept_id = #{toDeptId},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{customerId}
              AND status = 0
              AND deleted_millis = 0
              <if test="fromUserId != null">
                AND assignee_user_id = #{fromUserId}
              </if>
            </script>
            """)
    int transferPendingTasksByCustomer(@Param("customerId") long customerId,
                                       @Param("fromUserId") Long fromUserId,
                                       @Param("toUserId") long toUserId,
                                       @Param("toDeptId") Long toDeptId,
                                       @Param("operator") long operator,
                                       @Param("updateTime") Instant updateTime);

    /** 客户合并时将被合并源客户名下的全部未删除待办任务归并至保留主客户。 */
    @Update("""
            UPDATE crm_activity_task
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
    int rebindCustomerTasks(@Param("sourceCustomerId") long sourceCustomerId,
                            @Param("targetCustomerId") long targetCustomerId,
                            @Param("operator") long operator,
                            @Param("updateTime") Instant updateTime);

    /** 加锁查询指定客户下是否存在未删除的待办任务（供删除客户前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_activity_task
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerIdForUpdate(@Param("customerId") long customerId);

    /** 加锁查询指定业务对象（biz_type + biz_id）下是否存在未删除的待办任务（供删除业务单据前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_activity_task
            WHERE biz_type = #{bizType}
              AND biz_id = #{bizId}
              AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByBizForUpdate(@Param("bizType") String bizType,
                                      @Param("bizId") long bizId);

    /** 统计指定执行人在 [startInclusive, endExclusive) 时间区间内到期的待处理任务数量（供提醒中心使用）。 */
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM crm_activity_task
            WHERE assignee_user_id = #{assigneeUserId}
              AND status = 0
              AND deleted_millis = 0
              <if test="startInclusive != null">
                AND due_time &gt;= #{startInclusive}
              </if>
              <if test="endExclusive != null">
                AND due_time &lt; #{endExclusive}
              </if>
            </script>
            """)
    long countPendingByAssigneeAndDueWindow(@Param("assigneeUserId") long assigneeUserId,
                                            @Param("startInclusive") Instant startInclusive,
                                            @Param("endExclusive") Instant endExclusive);

    /** 分页查询指定执行人在 [startInclusive, endExclusive) 时间区间内到期的待处理任务（按 due_time 升序）。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_activity_task
            WHERE assignee_user_id = #{assigneeUserId}
              AND status = 0
              AND deleted_millis = 0
              <if test="startInclusive != null">
                AND due_time &gt;= #{startInclusive}
              </if>
              <if test="endExclusive != null">
                AND due_time &lt; #{endExclusive}
              </if>
            ORDER BY due_time ASC, id ASC
            LIMIT #{offset}, #{limit}
            </script>
            """)
    List<ActivityTaskPO> selectPendingByAssigneeAndDueWindow(@Param("assigneeUserId") long assigneeUserId,
                                                             @Param("startInclusive") Instant startInclusive,
                                                             @Param("endExclusive") Instant endExclusive,
                                                             @Param("offset") int offset,
                                                             @Param("limit") int limit);

    /** 统计指定执行人名下尚未完成的待处理任务数量（用于员工离职交接盘点）。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_activity_task
            WHERE assignee_user_id = #{assigneeUserId}
              AND status = 0
              AND deleted_millis = 0
            """)
    long countPendingByAssignee(@Param("assigneeUserId") long assigneeUserId);

    /** 员工离职一键交接：将被交接人名下尚未完成的全部待办任务转交给接收人。 */
    @Update("""
            UPDATE crm_activity_task
            SET assignee_user_id = #{targetUserId},
                dept_id = #{targetDeptId},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE assignee_user_id = #{fromUserId}
              AND status = 0
              AND deleted_millis = 0
            """)
    int reassignPendingByAssignee(@Param("fromUserId") long fromUserId,
                                  @Param("targetUserId") long targetUserId,
                                  @Param("targetDeptId") Long targetDeptId,
                                  @Param("operator") long operator,
                                  @Param("updateTime") Instant updateTime);
}
