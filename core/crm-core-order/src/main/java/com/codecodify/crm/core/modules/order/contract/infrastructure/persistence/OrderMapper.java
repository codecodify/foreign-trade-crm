package com.codecodify.crm.core.modules.order.contract.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 外贸销售订单与合同表（{@code crm_order}）MyBatis-Plus Mapper。
 */
@Mapper
public interface OrderMapper extends BaseMapper<OrderPO> {

    /** 按主键读取未删除的外贸销售订单（由应用层执行读权限校验）。 */
    @Select("""
            SELECT *
            FROM crm_order
            WHERE id = #{id} AND deleted_millis = 0
            """)
    OrderPO selectRawById(@Param("id") long id);

    /** 按主键加行锁读取未删除的外贸销售订单。 */
    @Select("""
            SELECT *
            FROM crm_order
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    OrderPO selectByIdForUpdate(@Param("id") long id);

    /** 加锁查询指定客户名下是否存在未删除的销售订单（供删除客户前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_order
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerIdForUpdate(@Param("customerId") long customerId);

    /** 加锁查询指定商机是否仍被未删除的销售订单引用（供删除商机前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_order
            WHERE opportunity_id = #{opportunityId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByOpportunityIdForUpdate(@Param("opportunityId") long opportunityId);

    /** 加锁查询指定报价单是否仍被未删除的销售订单引用（供删除报价单前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_order
            WHERE quotation_id = #{quotationId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByQuotationIdForUpdate(@Param("quotationId") long quotationId);

    /**
     * 客户转移时将该客户下原负责人的进行中销售订单（未完成且未取消）批量转交给新负责人；
     * 对齐业务规则手册 §3.9 与 §3.10：交接前已审批通过（{@code approval_status = 2}）的订单保留原业绩归属人与原业绩归属部门，
     * 仅尚未审批通过的订单同步转移业绩归属人。
     */
    @Update("""
            <script>
            UPDATE crm_order
            SET owner_user_id = #{toUserId},
                dept_id = #{toDeptId},
                performance_owner_user_id = CASE WHEN approval_status = 2 THEN performance_owner_user_id ELSE #{toUserId} END,
                performance_dept_id = CASE WHEN approval_status = 2 THEN performance_dept_id ELSE #{toDeptId} END,
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{customerId}
              AND deleted_millis = 0
              AND fulfillment_status NOT IN (5, 6)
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

    /** 重复客户合并时将被合并源客户名下的销售订单归并到保留主客户名下。 */
    @Update("""
            <script>
            UPDATE crm_order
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
    int rebindCustomerOrders(@Param("sourceCustomerId") long sourceCustomerId,
                             @Param("targetCustomerId") long targetCustomerId,
                             @Param("targetOwnerUserId") Long targetOwnerUserId,
                             @Param("targetDeptId") Long targetDeptId,
                             @Param("operator") long operator,
                             @Param("updateTime") Instant updateTime);

    /** 逻辑删除销售订单并写入删除审计字段。 */
    @Update("""
            UPDATE crm_order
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
     * 供看板统计：按币种汇总指定时间区间内审批通过且未取消的订单。
     * 本语句与下面两条统计语句都不登记数据权限豁免，数据权限拦截器会按当前登录用户的范围追加行级条件。
     */
    @Select("""
            SELECT currency AS currency, COUNT(*) AS itemCount, COALESCE(SUM(total_amount), 0) AS amount,
                   COALESCE(SUM(total_amount * exchange_rate), 0) AS mainCurrencyAmount
            FROM crm_order
            WHERE deleted_millis = 0
              AND approval_status = 2
              AND fulfillment_status <> 6
              AND approve_time >= #{startTime}
              AND approve_time < #{endTime}
            GROUP BY currency
            ORDER BY currency ASC
            """)
    List<CurrencyAmountRow> selectApprovedAmountRows(@Param("startTime") Instant startTime,
                                                     @Param("endTime") Instant endTime);

    /** 供看板统计：按币种汇总指定时刻之前审批通过且未取消的订单（期末未结订单）。 */
    @Select("""
            SELECT currency AS currency, COUNT(*) AS itemCount, COALESCE(SUM(total_amount), 0) AS amount,
                   COALESCE(SUM(total_amount * exchange_rate), 0) AS mainCurrencyAmount
            FROM crm_order
            WHERE deleted_millis = 0
              AND approval_status = 2
              AND fulfillment_status <> 6
              AND approve_time < #{endTime}
            GROUP BY currency
            ORDER BY currency ASC
            """)
    List<CurrencyAmountRow> selectOutstandingAmountRows(@Param("endTime") Instant endTime);

    /**
     * 供看板统计：指定时间区间内审批通过且未取消的订单按业绩归属人汇总，
     * 金额按各订单建单时锁定的汇率折算到主币种后降序排列。
     */
    @Select("""
            SELECT performance_owner_user_id AS ownerUserId,
                   COUNT(*) AS itemCount,
                   COALESCE(SUM(total_amount * exchange_rate), 0) AS mainCurrencyAmount
            FROM crm_order
            WHERE deleted_millis = 0
              AND approval_status = 2
              AND fulfillment_status <> 6
              AND approve_time >= #{startTime}
              AND approve_time < #{endTime}
            GROUP BY performance_owner_user_id
            ORDER BY mainCurrencyAmount DESC, ownerUserId ASC
            LIMIT #{limit}
            """)
    List<OwnerAmountRow> selectPerformanceRankingRows(@Param("startTime") Instant startTime,
                                                      @Param("endTime") Instant endTime,
                                                      @Param("limit") int limit);

    /**
     * 供看板统计：指定时间区间内审批通过且未取消的订单按业绩归属部门汇总，
     * 金额按各订单建单时锁定的汇率折算到主币种后降序排列；未设置业绩归属部门的订单归为一组。
     */
    @Select("""
            SELECT performance_dept_id AS deptId,
                   COUNT(*) AS itemCount,
                   COALESCE(SUM(total_amount * exchange_rate), 0) AS mainCurrencyAmount
            FROM crm_order
            WHERE deleted_millis = 0
              AND approval_status = 2
              AND fulfillment_status <> 6
              AND approve_time >= #{startTime}
              AND approve_time < #{endTime}
            GROUP BY performance_dept_id
            ORDER BY mainCurrencyAmount DESC, deptId ASC
            """)
    List<DeptAmountRow> selectDeptAmountRows(@Param("startTime") Instant startTime,
                                             @Param("endTime") Instant endTime);

    /** 看板订单按币种汇总统计行（mainCurrencyAmount 为按建单汇率折算到主币种的金额）。 */
    record CurrencyAmountRow(
            String currency, long itemCount, BigDecimal amount, BigDecimal mainCurrencyAmount) {
    }

    /** 看板订单按业绩归属人汇总统计行（金额已折算到主币种）。 */
    record OwnerAmountRow(long ownerUserId, long itemCount, BigDecimal mainCurrencyAmount) {
    }

    /** 看板订单按业绩归属部门汇总统计行（金额已折算到主币种；deptId 为空表示未设置业绩归属部门）。 */
    record DeptAmountRow(Long deptId, long itemCount, BigDecimal mainCurrencyAmount) {
    }
}
