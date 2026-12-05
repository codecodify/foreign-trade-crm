package com.codecodify.crm.core.modules.receipt.payment.application.port;

import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPageQuery;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPageView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanPageQuery;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanPageView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptStatisticsView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptView;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 外贸回款单与回款计划只读查询端口。
 */
public interface ReceiptQueryPort {

    /** 按主键查询单条未删除回款单视图。 */
    Optional<ReceiptView> getReceipt(long id);

    /** 分页查询回款单列表（受部门数据权限拦截器约束）。 */
    ReceiptPageView getReceiptPage(ReceiptPageQuery query);

    /** 查询指定销售订单下全部未删除的回款单列表。 */
    List<ReceiptView> listReceiptsByOrderId(long orderId);

    /** 汇总指定销售订单下已审批通过（{@code status = 2}）的回款总金额。 */
    BigDecimal sumApprovedReceiptAmountByOrderId(long orderId);

    /** 按主键查询单条未删除回款计划视图。 */
    Optional<ReceiptPlanView> getReceiptPlan(long id);

    /** 分页查询回款计划列表（受部门数据权限拦截器约束）。 */
    ReceiptPlanPageView getReceiptPlanPage(ReceiptPlanPageQuery query);

    /** 查询指定销售订单下全部未删除的回款计划列表。 */
    List<ReceiptPlanView> listPlansByOrderId(long orderId);

    /** 统计指定负责人名下处于待回款（{@code status = 0}）且计划日期在预警截止日期之前（即将到期或已逾期）的回款计划数量。 */
    long countDueReceiptPlans(long ownerUserId, LocalDate warningThresholdDate);

    /** 分页查询指定负责人名下处于待回款且计划日期在预警截止日期之前的回款计划列表。 */
    ReceiptPlanPageView getDueReceiptPlanPage(
            long ownerUserId,
            LocalDate warningThresholdDate,
            int pageNo,
            int pageSize);

    /** 加锁查询指定客户名下是否仍存在未删除的回款计划或回款单（供删除客户前的关联检查使用）。 */
    boolean existsActiveByCustomerIdForUpdate(long customerId);

    /** 加锁查询指定销售订单名下是否仍存在未删除的回款计划或回款单（供删除或取消销售订单前的关联检查使用）。 */
    boolean existsActiveByOrderIdForUpdate(long orderId);

    /** 汇总期内审批通过回款、期末累计已回款与负责人排行（供看板统计，受数据权限拦截器按当前用户范围过滤）。 */
    ReceiptStatisticsView getStatistics(Instant startTime, Instant endTime, int rankingLimit);
}
