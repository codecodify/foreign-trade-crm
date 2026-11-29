package com.codecodify.crm.core.modules.receipt.payment.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.receipt.ReceiptErrorCodes;

/**
 * 外贸回款单审批状态枚举（对齐业务规则手册 §2.7，遵循 Tell, Don't Ask 原则）。
 */
public enum ReceiptStatus {

    /** 0 - 草稿（新建或撤回，可编辑、可删除）。 */
    DRAFT(0, "草稿"),

    /** 1 - 审批中（提交后待财务、主管或老板审批）。 */
    PENDING_APPROVAL(1, "审批中"),

    /** 2 - 已通过（审批通过，终态锁定不可再修改、撤回或删除）。 */
    APPROVED(2, "已通过"),

    /** 3 - 已驳回（审批不通过，修改保存后回到草稿，允许修改或删除）。 */
    REJECTED(3, "已驳回");

    private final int code;
    private final String label;

    ReceiptStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static ReceiptStatus fromCode(int code) {
        return switch (code) {
            case 0 -> DRAFT;
            case 1 -> PENDING_APPROVAL;
            case 2 -> APPROVED;
            case 3 -> REJECTED;
            default -> throw new InvalidParameterException("不支持的回款单审批状态码：" + code);
        };
    }

    /** 校验回款单尚未审批通过（已审批通过的回款单严禁修改、撤回或删除，对齐 §2.7）。 */
    public void assertNotApprovedImmutable() {
        if (this == APPROVED) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_APPROVED_IMMUTABLE);
        }
    }

    /** 校验回款单允许编辑（仅草稿或已驳回可编辑）。 */
    public void assertEditable() {
        assertNotApprovedImmutable();
        if (this != DRAFT && this != REJECTED) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_EDITABLE);
        }
    }

    /** 校验回款单允许提交审批（仅草稿或已驳回可提交）。 */
    public void assertSubmittable() {
        assertNotApprovedImmutable();
        if (this != DRAFT && this != REJECTED) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_SUBMITTABLE);
        }
    }

    /** 校验回款单当前处于审批中状态。 */
    public void assertPendingApproval() {
        if (this != PENDING_APPROVAL) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_PENDING_APPROVAL);
        }
    }

    /** 校验回款单允许撤回至草稿（仅审批中可撤回）。 */
    public void assertWithdrawable() {
        assertNotApprovedImmutable();
        if (this != PENDING_APPROVAL) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_WITHDRAWABLE);
        }
    }

    /** 校验回款单允许删除（仅草稿或已驳回可删除，已审批通过严禁删除）。 */
    public void assertDeletable() {
        assertNotApprovedImmutable();
        if (this != DRAFT && this != REJECTED) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_EDITABLE);
        }
    }
}
