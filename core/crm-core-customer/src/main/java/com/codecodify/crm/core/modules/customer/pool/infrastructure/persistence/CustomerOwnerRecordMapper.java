package com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.Instant;
import java.util.Collection;

/**
 * 客户归属变更流水表（{@code crm_customer_owner_record}）MyBatis-Plus Mapper。
 */
@Mapper
public interface CustomerOwnerRecordMapper extends BaseMapper<CustomerOwnerRecordPO> {

    /**
     * 供看板公海周转统计：指定时间区间内、动作类型在给定范围内且变更前负责人在给定用户范围内的流水数。
     * 本表不按负责人列做数据权限过滤，用户范围由应用层按当前登录用户的数据范围解析后传入；userIds 为 null 表示不过滤。
     */
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM crm_customer_owner_record
            WHERE create_time &gt;= #{startTime}
              AND create_time &lt; #{endTime}
              AND action_type IN
              <foreach collection="actionTypes" item="actionType" open="(" separator="," close=")">#{actionType}</foreach>
              <if test="userIds != null">
              AND from_user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">#{userId}</foreach>
              </if>
            </script>
            """)
    long countByFromUser(@Param("actionTypes") Collection<Integer> actionTypes,
                         @Param("startTime") Instant startTime,
                         @Param("endTime") Instant endTime,
                         @Param("userIds") Collection<Long> userIds);

    /** 供看板公海周转统计：指定时间区间内、动作类型在给定范围内且变更后负责人在给定用户范围内的流水数。 */
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM crm_customer_owner_record
            WHERE create_time &gt;= #{startTime}
              AND create_time &lt; #{endTime}
              AND action_type IN
              <foreach collection="actionTypes" item="actionType" open="(" separator="," close=")">#{actionType}</foreach>
              <if test="userIds != null">
              AND to_user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">#{userId}</foreach>
              </if>
            </script>
            """)
    long countByToUser(@Param("actionTypes") Collection<Integer> actionTypes,
                       @Param("startTime") Instant startTime,
                       @Param("endTime") Instant endTime,
                       @Param("userIds") Collection<Long> userIds);

    /**
     * 供看板公海周转统计：指定时间区间内被领取、且当前已成交的客户数（按客户去重）。
     * 以受数据权限保护的 crm_customer 为主表，客户一侧的范围由数据权限拦截器按当前登录用户追加条件；
     * 领取人范围由应用层传入，userIds 为 null 表示不过滤。
     */
    @Select("""
            <script>
            SELECT COUNT(DISTINCT r.customer_id)
            FROM crm_customer c
            INNER JOIN crm_customer_owner_record r ON r.customer_id = c.id
            WHERE c.deleted_millis = 0
              AND c.deal_status = 1
              AND r.action_type = 2
              AND r.create_time &gt;= #{startTime}
              AND r.create_time &lt; #{endTime}
              <if test="userIds != null">
              AND r.to_user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">#{userId}</foreach>
              </if>
            </script>
            """)
    long countClaimedThenDealt(@Param("startTime") Instant startTime,
                               @Param("endTime") Instant endTime,
                               @Param("userIds") Collection<Long> userIds);
}
