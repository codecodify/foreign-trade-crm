package com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanView;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPaymentType;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlan;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlanStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 外贸销售订单分期回款计划表（{@code crm_receipt_plan}）持久化实体。
 */
@Getter
@Setter
@TableName("crm_receipt_plan")
public class ReceiptPlanPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long customerId;
    private Long orderId;
    private Integer periodNo;
    private String paymentType;
    private String currency;
    private BigDecimal plannedAmount;
    private LocalDate plannedDate;
    private Integer remindDays;
    private Long receiptId;
    private Integer status;
    private Long ownerUserId;
    private Long deptId;
    private String remark;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    private Long deletedMillis;

    public ReceiptPlanPO() {
    }

    static ReceiptPlanPO fromNew(ReceiptPlan plan, long operator, Instant now) {
        ReceiptPlanPO po = new ReceiptPlanPO();
        po.setCustomerId(plan.customerId());
        po.setOrderId(plan.orderId());
        po.setPeriodNo(plan.periodNo());
        po.setPaymentType(plan.paymentType().name());
        po.setCurrency(plan.currency());
        po.setPlannedAmount(plan.plannedAmount());
        po.setPlannedDate(plan.plannedDate());
        po.setRemindDays(plan.remindDays());
        po.setReceiptId(plan.receiptId());
        po.setStatus(plan.status().code());
        po.setOwnerUserId(plan.ownerUserId());
        po.setDeptId(plan.deptId());
        po.setRemark(plan.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    ReceiptPlan toDomain() {
        return ReceiptPlan.restore(
                id,
                customerId,
                orderId,
                periodNo,
                ReceiptPaymentType.fromCode(paymentType),
                currency,
                plannedAmount,
                plannedDate,
                remindDays != null ? remindDays : ReceiptPlan.DEFAULT_REMIND_DAYS,
                receiptId,
                ReceiptPlanStatus.fromCode(status),
                ownerUserId,
                deptId,
                remark);
    }

    ReceiptPlanView toView() {
        return new ReceiptPlanView(
                id,
                customerId,
                null,
                orderId,
                periodNo,
                paymentType,
                currency,
                plannedAmount,
                plannedDate,
                remindDays != null ? remindDays : ReceiptPlan.DEFAULT_REMIND_DAYS,
                receiptId,
                status,
                ownerUserId,
                null,
                deptId,
                remark,
                createTime);
    }
}
