package com.codecodify.crm.core.modules.quotation.quote.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.quotation.QuotationErrorCodes;

/**
 * 外贸报价单状态枚举（对齐业务规则手册 §2.5）：
 * <ul>
 *     <li>{@code 0} - 草稿（{@link #DRAFT}）</li>
 *     <li>{@code 1} - 待审批（{@link #PENDING_APPROVAL}）</li>
 *     <li>{@code 2} - 已批准（{@link #APPROVED}）</li>
 *     <li>{@code 3} - 已驳回（{@link #REJECTED}）</li>
 *     <li>{@code 4} - 已发送（{@link #SENT}）</li>
 *     <li>{@code 5} - 客户已确认（{@link #CONFIRMED}）</li>
 *     <li>{@code 6} - 已转形式发票 PI（{@link #CONVERTED_PI}）</li>
 * </ul>
 */
public enum QuotationStatus {

    DRAFT(0),
    PENDING_APPROVAL(1),
    APPROVED(2),
    REJECTED(3),
    SENT(4),
    CONFIRMED(5),
    CONVERTED_PI(6);

    private final int code;

    QuotationStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static QuotationStatus fromCode(int code) {
        return switch (code) {
            case 0 -> DRAFT;
            case 1 -> PENDING_APPROVAL;
            case 2 -> APPROVED;
            case 3 -> REJECTED;
            case 4 -> SENT;
            case 5 -> CONFIRMED;
            case 6 -> CONVERTED_PI;
            default -> throw new InvalidParameterException(
                    "status 非法，仅支持 0（草稿）、1（待审批）、2（已批准）、3（已驳回）、4（已发送）、5（客户已确认）、6（已转PI）");
        };
    }

    public static QuotationStatus fromCodeOrDefault(Integer code) {
        return code == null ? DRAFT : fromCode(code);
    }

    /** 校验报价单允许修改价格、条款与产品明细（仅草稿与已驳回可编辑；审批后锁定）。 */
    public void assertEditable() {
        if (this != DRAFT && this != REJECTED) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_EDITABLE);
        }
    }

    /** 校验报价单允许提交并计算提交后的目标状态（触发红线进待审批，未触发红线直接免审进已批准）。 */
    public QuotationStatus statusOnSubmit(boolean approvalRequired) {
        if (this != DRAFT && this != REJECTED) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_SUBMITTABLE);
        }
        return approvalRequired ? PENDING_APPROVAL : APPROVED;
    }

    /** 校验报价单处于待审批状态，允许主管审批通过或驳回。 */
    public void assertPendingApproval() {
        if (this != PENDING_APPROVAL) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_PENDING_APPROVAL);
        }
    }

    /** 校验报价单允许撤回至草稿（待审批或已批准但尚未发送/转 PI）。 */
    public void assertWithdrawable() {
        if (this != PENDING_APPROVAL && this != APPROVED) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_WITHDRAWABLE);
        }
    }

    /** 校验报价单处于已批准状态，允许标记为已发送。 */
    public void assertSendable() {
        if (this != APPROVED) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_APPROVED_CANNOT_SEND_OR_CONFIRM);
        }
    }

    /** 校验报价单允许登记客户已确认（已批准或已发送）。 */
    public void assertConfirmable() {
        if (this != APPROVED && this != SENT) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_APPROVED_CANNOT_SEND_OR_CONFIRM);
        }
    }

    /** 校验报价单允许一键生成形式发票 PI（已批准、已发送或客户已确认）。 */
    public void assertConvertibleToPi() {
        if (this != APPROVED && this != SENT && this != CONFIRMED) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_CANNOT_CONVERT_PI);
        }
    }

    /** 校验报价单允许逻辑删除（仅草稿与已驳回状态可删）。 */
    public void assertDeletable() {
        if (this != DRAFT && this != REJECTED) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_DELETABLE);
        }
    }
}
