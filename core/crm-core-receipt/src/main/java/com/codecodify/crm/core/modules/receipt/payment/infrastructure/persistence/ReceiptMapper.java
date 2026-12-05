package com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 外贸销售回款单表（{@code crm_receipt}）MyBatis-Plus Mapper。
 */
@Mapper
public interface ReceiptMapper extends BaseMapper<ReceiptPO> {

    /** 按主键读取未删除的回款单（由应用层执行读权限校验）。 */
    @Select("""
            SELECT *
            FROM crm_receipt
            WHERE id = #{id} AND deleted_millis = 0
            """)
    ReceiptPO selectRawById(@Param("id") long id);

    /** 按主键加行锁读取未删除的回款单。 */
    @Select("""
            SELECT *
            FROM crm_receipt
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    ReceiptPO selectByIdForUpdate(@Param("id") long id);

    /** 查询指定销售订单下全部未删除的回款单（按收款日期与主键升序）。 */
    @Select("""
            SELECT *
            FROM crm_receipt
            WHERE order_id = #{orderId} AND deleted_millis = 0
            ORDER BY receipt_date ASC, id ASC
            """)
    List<ReceiptPO> selectByOrderId(@Param("orderId") long orderId);

    /** 汇总指定销售订单下已审批通过（status = 2）的回款总金额（只读查询）。 */
    @Select("""
            SELECT COALESCE(SUM(amount), 0)
            FROM crm_receipt
            WHERE order_id = #{orderId}
              AND status = 2
              AND deleted_millis = 0
            """)
    BigDecimal sumApprovedAmountByOrderId(@Param("orderId") long orderId);

    /**
     * 加锁汇总指定销售订单下全部未删除且非驳回（{@code status IN (0, 1, 2)}，即草稿 + 审批中 + 已通过）回款单的冲抵金额之和
     * （excludeReceiptId 非 null 时排除自身），供防超收硬校验使用。
     */
    @Select("""
            <script>
            SELECT COALESCE(SUM(amount), 0)
            FROM crm_receipt
            WHERE order_id = #{orderId}
              AND status IN (0, 1, 2)
              AND deleted_millis = 0
              <if test="excludeReceiptId != null">
              AND id != #{excludeReceiptId}
              </if>
            FOR UPDATE
            </script>
            """)
    BigDecimal sumOccupiedAmountByOrderForUpdate(@Param("orderId") long orderId,
                                                 @Param("excludeReceiptId") Long excludeReceiptId);

    /** 加锁查询指定客户名下是否存在未删除的回款单（供删除客户前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_receipt
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerIdForUpdate(@Param("customerId") long customerId);

    /** 加锁查询指定销售订单名下是否存在未删除的回款单（供删除或取消订单前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_receipt
            WHERE order_id = #{orderId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByOrderIdForUpdate(@Param("orderId") long orderId);

    /** 客户转移时将该客户下原负责人尚未审批通过（status != 2）的回款单批量移交给新负责人。 */
    @Update("""
            <script>
            UPDATE crm_receipt
            SET owner_user_id = #{toUserId},
                dept_id = #{toDeptId},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{customerId}
              AND status != 2
              AND deleted_millis = 0
              <if test="fromUserId != null">
              AND owner_user_id = #{fromUserId}
              </if>
            </script>
            """)
    int transferUnapprovedByCustomer(@Param("customerId") long customerId,
                                     @Param("fromUserId") Long fromUserId,
                                     @Param("toUserId") long toUserId,
                                     @Param("toDeptId") Long toDeptId,
                                     @Param("operator") long operator,
                                     @Param("updateTime") Instant updateTime);

    /** 重复客户合并时将被合并源客户名下的回款单归并到保留主客户名下。 */
    @Update("""
            <script>
            UPDATE crm_receipt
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
    int rebindCustomerReceipts(@Param("sourceCustomerId") long sourceCustomerId,
                               @Param("targetCustomerId") long targetCustomerId,
                               @Param("targetOwnerUserId") Long targetOwnerUserId,
                               @Param("targetDeptId") Long targetDeptId,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime);

    /** 逻辑删除回款单并写入删除审计字段。 */
    @Update("""
            UPDATE crm_receipt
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
     * 供看板统计：按币种汇总指定时间区间内审批通过的回款。
     * 本语句与下面两条统计语句都不登记数据权限豁免，数据权限拦截器会按当前登录用户的范围追加行级条件。
     */
    @Select("""
            SELECT currency AS currency, COUNT(*) AS itemCount, COALESCE(SUM(amount), 0) AS amount,
                   COALESCE(SUM(amount * exchange_rate), 0) AS mainCurrencyAmount
            FROM crm_receipt
            WHERE deleted_millis = 0
              AND status = 2
              AND approve_time >= #{startTime}
              AND approve_time < #{endTime}
            GROUP BY currency
            ORDER BY currency ASC
            """)
    List<CurrencyAmountRow> selectApprovedAmountRows(@Param("startTime") Instant startTime,
                                                     @Param("endTime") Instant endTime);

    /** 供看板统计：按币种汇总指定时刻之前审批通过的回款（期末累计已回款）。 */
    @Select("""
            SELECT currency AS currency, COUNT(*) AS itemCount, COALESCE(SUM(amount), 0) AS amount,
                   COALESCE(SUM(amount * exchange_rate), 0) AS mainCurrencyAmount
            FROM crm_receipt
            WHERE deleted_millis = 0
              AND status = 2
              AND approve_time < #{endTime}
            GROUP BY currency
            ORDER BY currency ASC
            """)
    List<CurrencyAmountRow> selectReceivedAmountRows(@Param("endTime") Instant endTime);

    /**
     * 供看板统计：指定时间区间内审批通过的回款按负责人汇总，
     * 金额按各回款单到账时锁定的汇率折算到主币种后降序排列。
     */
    @Select("""
            SELECT owner_user_id AS ownerUserId,
                   COUNT(*) AS itemCount,
                   COALESCE(SUM(amount * exchange_rate), 0) AS mainCurrencyAmount
            FROM crm_receipt
            WHERE deleted_millis = 0
              AND status = 2
              AND approve_time >= #{startTime}
              AND approve_time < #{endTime}
            GROUP BY owner_user_id
            ORDER BY mainCurrencyAmount DESC, ownerUserId ASC
            LIMIT #{limit}
            """)
    List<OwnerAmountRow> selectOwnerRankingRows(@Param("startTime") Instant startTime,
                                                @Param("endTime") Instant endTime,
                                                @Param("limit") int limit);

    /** 看板回款按币种汇总统计行（mainCurrencyAmount 为按到账汇率折算到主币种的金额）。 */
    record CurrencyAmountRow(
            String currency, long itemCount, BigDecimal amount, BigDecimal mainCurrencyAmount) {
    }

    /** 看板回款按负责人汇总统计行（金额已折算到主币种）。 */
    record OwnerAmountRow(long ownerUserId, long itemCount, BigDecimal mainCurrencyAmount) {
    }
}
