package com.codecodify.crm.core.modules.order.contract.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.order.OrderErrorCodes;

/**
 * 销售订单审批状态枚举（对齐业务规则手册 §2.6 与 §3.7，遵循 Tell, Don't Ask 原则）。
 */
public enum OrderApprovalStatus {

    /** 0 - 草稿（新建或撤回，可编辑、可删除）。 */
    DRAFT(0, "草稿"),

    /** 1 - 审批中（提交后待主管或老板审批）。 */
    PENDING_APPROVAL(1, "审批中"),

    /** 2 - 已通过（主管或老板审批通过，允许登记回款、确认锁定或推进履约状态）。 */
    APPROVED(2, "已通过"),

    /** 3 - 已驳回（审批不通过，业务员修改保存后回到草稿重新提交）。 */
    REJECTED(3, "已驳回");

    private final int code;
    private final String label;

    OrderApprovalStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static OrderApprovalStatus fromCode(int code) {
        return switch (code) {
            case 0 -> DRAFT;
            case 1 -> PENDING_APPROVAL;
            case 2 -> APPROVED;
            case 3 -> REJECTED;
            default -> throw new InvalidParameterException("不支持的订单审批状态码：" + code);
        };
    }

    /** 校验当前审批状态允许编辑（仅草稿或已驳回可编辑）。 */
    public void assertEditable() {
        if (this != DRAFT && this != REJECTED) {
            throw new BusinessException(OrderErrorCodes.ORDER_NOT_EDITABLE);
        }
    }

    /** 校验当前审批状态允许提交审批（仅草稿或已驳回可提交）。 */
    public void assertSubmittable() {
        if (this != DRAFT && this != REJECTED) {
            throw new BusinessException(OrderErrorCodes.ORDER_NOT_SUBMITTABLE);
        }
    }

    /** 校验当前处于审批中状态。 */
    public void assertPendingApproval() {
        if (this != PENDING_APPROVAL) {
            throw new BusinessException(OrderErrorCodes.ORDER_NOT_PENDING_APPROVAL);
        }
    }

    /** 校验当前审批状态允许撤回至草稿（审批中或已通过但尚未确认锁定）。 */
    public void assertWithdrawable() {
        if (this != PENDING_APPROVAL && this != APPROVED) {
            throw new BusinessException(OrderErrorCodes.ORDER_NOT_WITHDRAWABLE);
        }
    }

    /** 校验订单已审批通过（未审批通过前不可确认锁定或推进履约状态）。 */
    public void assertApproved() {
        if (this != APPROVED) {
            throw new BusinessException(OrderErrorCodes.ORDER_NOT_APPROVED_CANNOT_OPERATE);
        }
    }

    /** 校验当前审批状态允许删除（仅草稿或已驳回允许删除）。 */
    public void assertDeletable() {
        if (this != DRAFT && this != REJECTED) {
            throw new BusinessException(OrderErrorCodes.ORDER_NOT_DELETABLE);
        }
    }
}
