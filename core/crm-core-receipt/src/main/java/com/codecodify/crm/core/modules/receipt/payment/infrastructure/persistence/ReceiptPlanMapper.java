package com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸销售订单分期回款计划表（{@code crm_receipt_plan}）MyBatis-Plus Mapper。
 */
@Mapper
public interface ReceiptPlanMapper extends BaseMapper<ReceiptPlanPO> {

    /** 按主键读取未删除的回款计划（由应用层执行读权限校验）。 */
    @Select("""
            SELECT *
            FROM crm_receipt_plan
            WHERE id = #{id} AND deleted_millis = 0
            """)
    ReceiptPlanPO selectRawById(@Param("id") long id);

    /** 按主键加行锁读取未删除的回款计划。 */
    @Select("""
            SELECT *
            FROM crm_receipt_plan
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    ReceiptPlanPO selectByIdForUpdate(@Param("id") long id);

    /** 查询指定销售订单下全部未删除的回款计划（按期数与主键升序）。 */
    @Select("""
            SELECT *
            FROM crm_receipt_plan
            WHERE order_id = #{orderId} AND deleted_millis = 0
            ORDER BY period_no ASC, id ASC
            """)
    List<ReceiptPlanPO> selectByOrderId(@Param("orderId") long orderId);

    /** 加锁汇总指定销售订单下全部未删除回款计划的计划金额之和（excludePlanId 非 null 时排除自身）。 */
    @Select("""
            <script>
            SELECT COALESCE(SUM(planned_amount), 0)
            FROM crm_receipt_plan
            WHERE order_id = #{orderId}
              AND deleted_millis = 0
              <if test="excludePlanId != null">
              AND id != #{excludePlanId}
              </if>
            FOR UPDATE
            </script>
            """)
    BigDecimal sumActivePlannedAmountByOrderForUpdate(@Param("orderId") long orderId,
                                                      @Param("excludePlanId") Long excludePlanId);

    /** 加锁查询指定客户名下是否存在未删除的回款计划（供删除客户前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_receipt_plan
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerIdForUpdate(@Param("customerId") long customerId);

    /** 加锁查询指定销售订单名下是否存在未删除的回款计划（供删除或取消订单前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_receipt_plan
            WHERE order_id = #{orderId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByOrderIdForUpdate(@Param("orderId") long orderId);

    /** 统计指定负责人名下处于待回款（status = 0）且计划回款日期 <= thresholdDate 的回款计划条数。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_receipt_plan
            WHERE owner_user_id = #{ownerUserId}
              AND status = 0
              AND deleted_millis = 0
              AND planned_date <= #{thresholdDate}
            """)
    long countDueByOwner(@Param("ownerUserId") long ownerUserId,
                         @Param("thresholdDate") LocalDate thresholdDate);

    /** 分页查询指定负责人名下处于待回款且计划回款日期 <= thresholdDate 的回款计划列表（按计划回款日期升序）。 */
    @Select("""
            SELECT *
            FROM crm_receipt_plan
            WHERE owner_user_id = #{ownerUserId}
              AND status = 0
              AND deleted_millis = 0
              AND planned_date <= #{thresholdDate}
            ORDER BY planned_date ASC, period_no ASC, id ASC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<ReceiptPlanPO> selectDueByOwner(@Param("ownerUserId") long ownerUserId,
                                         @Param("thresholdDate") LocalDate thresholdDate,
                                         @Param("offset") int offset,
                                         @Param("limit") int limit);

    /** 客户转移时将该客户下原负责人尚未完成的回款计划（status = 0）批量移交给新负责人。 */
    @Update("""
            <script>
            UPDATE crm_receipt_plan
            SET owner_user_id = #{toUserId},
                dept_id = #{toDeptId},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{customerId}
              AND status = 0
              AND deleted_millis = 0
              <if test="fromUserId != null">
              AND owner_user_id = #{fromUserId}
              </if>
            </script>
            """)
    int transferPendingByCustomer(@Param("customerId") long customerId,
                                  @Param("fromUserId") Long fromUserId,
                                  @Param("toUserId") long toUserId,
                                  @Param("toDeptId") Long toDeptId,
                                  @Param("operator") long operator,
                                  @Param("updateTime") Instant updateTime);

    /** 重复客户合并时将被合并源客户名下的回款计划归并到保留主客户名下。 */
    @Update("""
            <script>
            UPDATE crm_receipt_plan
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
    int rebindCustomerPlans(@Param("sourceCustomerId") long sourceCustomerId,
                            @Param("targetCustomerId") long targetCustomerId,
                            @Param("targetOwnerUserId") Long targetOwnerUserId,
                            @Param("targetDeptId") Long targetDeptId,
                            @Param("operator") long operator,
                            @Param("updateTime") Instant updateTime);

    /** 逻辑删除回款计划并写入删除审计字段。 */
    @Update("""
            UPDATE crm_receipt_plan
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
