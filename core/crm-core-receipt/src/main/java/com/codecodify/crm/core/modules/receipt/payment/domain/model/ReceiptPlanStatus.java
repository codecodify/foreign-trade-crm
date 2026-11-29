package com.codecodify.crm.core.modules.receipt.payment.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.receipt.ReceiptErrorCodes;

import java.util.Objects;

/**
 * 外贸回款计划状态枚举（遵循 Tell, Don't Ask 原则）。
 */
public enum ReceiptPlanStatus {

    /** 0 - 待回款。 */
    PENDING(0, "待回款"),

    /** 1 - 已完成（关联的回款单审批通过后自动完成）。 */
    COMPLETED(1, "已完成");

    private final int code;
    private final String label;

    ReceiptPlanStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static ReceiptPlanStatus fromCode(int code) {
        return switch (code) {
            case 0 -> PENDING;
            case 1 -> COMPLETED;
            default -> throw new InvalidParameterException("不支持的回款计划状态码：" + code);
        };
    }

    /** 校验回款计划尚未绑定有效回款单且尚未完成，允许修改或删除。 */
    public void assertUnboundAndEditable(Long boundReceiptId) {
        if (this == COMPLETED || boundReceiptId != null) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_ALREADY_BOUND);
        }
    }

    /** 校验回款计划允许绑定到指定回款单（一个计划只能对应一笔回款，对齐业务规则手册 §2.7）。 */
    public void assertBindableTo(Long existingBoundReceiptId, Long candidateReceiptId) {
        if (this == COMPLETED) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_ALREADY_BOUND);
        }
        if (existingBoundReceiptId != null && !Objects.equals(existingBoundReceiptId, candidateReceiptId)) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_ALREADY_BOUND);
        }
    }
}
