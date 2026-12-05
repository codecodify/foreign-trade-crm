package com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 外贸商机主表（{@code crm_opportunity}）MyBatis-Plus Mapper。
 */
@Mapper
public interface OpportunityMapper extends BaseMapper<OpportunityPO> {

    /** 按主键读取未删除的外贸商机（由应用层执行读权限校验）。 */
    @Select("""
            SELECT *
            FROM crm_opportunity
            WHERE id = #{id} AND deleted_millis = 0
            """)
    OpportunityPO selectRawById(@Param("id") long id);

    /** 按主键加行锁读取未删除的外贸商机。 */
    @Select("""
            SELECT *
            FROM crm_opportunity
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    OpportunityPO selectByIdForUpdate(@Param("id") long id);

    /** 加锁查询指定客户名下是否存在未删除的商机（供删除客户前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_opportunity
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerIdForUpdate(@Param("customerId") long customerId);

    /** 客户转移事务内级联移交该客户名下原负责人的进行中商机。 */
    @Update("""
            <script>
            UPDATE crm_opportunity
            SET owner_user_id = #{toUserId},
                dept_id = #{toDeptId},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{customerId}
              AND deleted_millis = 0
              AND stage NOT IN ('WON', 'LOST', 'INVALID')
              <if test="fromUserId != null">
              AND owner_user_id = #{fromUserId}
              </if>
            </script>
            """)
    int transferOpenByCustomer(@Param("customerId") long customerId,
                               @Param("fromUserId") Long fromUserId,
                               @Param("toUserId") long toUserId,
                               @Param("toDeptId") Long toDeptId,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime);

    /** 重复客户合并事务内将被合并源客户名下的商机归并到保留主客户名下。 */
    @Update("""
            <script>
            UPDATE crm_opportunity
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
    int rebindCustomerOpportunities(@Param("sourceCustomerId") long sourceCustomerId,
                                    @Param("targetCustomerId") long targetCustomerId,
                                    @Param("targetOwnerUserId") Long targetOwnerUserId,
                                    @Param("targetDeptId") Long targetDeptId,
                                    @Param("operator") long operator,
                                    @Param("updateTime") Instant updateTime);

    /** 统计指定负责人名下超过停滞阈值时间未产生有效活动的进行中商机条数。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_opportunity
            WHERE owner_user_id = #{ownerUserId}
              AND deleted_millis = 0
              AND stage NOT IN ('WON', 'LOST', 'INVALID')
              AND last_activity_time <= #{thresholdTime}
            """)
    long countStagnantByOwner(@Param("ownerUserId") long ownerUserId,
                              @Param("thresholdTime") Instant thresholdTime);

    /** 分页查询指定负责人名下超过停滞阈值时间未产生有效活动的进行中商机列表。 */
    @Select("""
            SELECT *
            FROM crm_opportunity
            WHERE owner_user_id = #{ownerUserId}
              AND deleted_millis = 0
              AND stage NOT IN ('WON', 'LOST', 'INVALID')
              AND last_activity_time <= #{thresholdTime}
            ORDER BY last_activity_time ASC, id ASC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<OpportunityPO> selectStagnantByOwner(@Param("ownerUserId") long ownerUserId,
                                              @Param("thresholdTime") Instant thresholdTime,
                                              @Param("offset") int offset,
                                              @Param("limit") int limit);

    /** 逻辑删除商机并写入删除审计字段。 */
    @Update("""
            UPDATE crm_opportunity
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);

    /**
     * 供看板统计：按阶段与币种汇总当前进行中的商机（不含已结束的赢单、输单、无效）。
     * 本语句不登记数据权限豁免，数据权限拦截器会按当前登录用户的范围追加行级条件。
     */
    @Select("""
            SELECT stage AS stage, currency AS currency,
                   COUNT(*) AS opportunityCount,
                   COALESCE(SUM(expected_amount), 0) AS expectedAmount,
                   ROUND(COALESCE(SUM(expected_amount * win_rate / 100), 0), 4) AS weightedAmount
            FROM crm_opportunity
            WHERE deleted_millis = 0
              AND stage NOT IN ('WON', 'LOST', 'INVALID')
              AND create_time < #{asOfTime}
            GROUP BY stage, currency
            ORDER BY stage ASC, currency ASC
            """)
    List<OpportunityFunnelRow> selectFunnelRows(@Param("asOfTime") Instant asOfTime);

    /** 供看板统计：汇总指定时间区间内结束的赢单与输单商机数量（不计无效），同样受数据权限拦截器过滤。 */
    @Select("""
            SELECT COALESCE(SUM(CASE WHEN stage = 'WON' THEN 1 ELSE 0 END), 0) AS wonCount,
                   COALESCE(SUM(CASE WHEN stage = 'LOST' THEN 1 ELSE 0 END), 0) AS lostCount
            FROM crm_opportunity
            WHERE deleted_millis = 0
              AND stage IN ('WON', 'LOST')
              AND close_time >= #{startTime}
              AND close_time < #{endTime}
            """)
    OpportunityWinLossRow selectWinLossRow(@Param("startTime") Instant startTime,
                                           @Param("endTime") Instant endTime);

    /** 看板商机漏斗统计行：同一阶段、同一币种的商机汇总。 */
    record OpportunityFunnelRow(
            String stage,
            String currency,
            long opportunityCount,
            BigDecimal expectedAmount,
            BigDecimal weightedAmount) {
    }

    /** 看板商机赢单输单统计行。 */
    record OpportunityWinLossRow(long wonCount, long lostCount) {
    }
}
