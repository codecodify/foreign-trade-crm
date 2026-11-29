package com.codecodify.crm.core.modules.inquiry.inbox.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;

import java.time.Instant;

/**
 * 外贸询盘状态枚举（对齐业务规则手册 §2.1）：
 * <ul>
 *     <li>{@code 1} - 已分级（{@link #CLASSIFIED}）：疑似垃圾或待核实分级完成</li>
 *     <li>{@code 2} - 待分配（{@link #PENDING_ASSIGN}）：在待领询盘抢单池中</li>
 *     <li>{@code 3} - 已分配（{@link #ASSIGNED}）：已确定负责人，待首次回复</li>
 *     <li>{@code 4} - 已回复（{@link #REPLIED}）：已登记首次回复</li>
 *     <li>{@code 5} - 已转化（{@link #CONVERTED}）：已转线索或关联已有客户</li>
 *     <li>{@code 6} - 已忽略（{@link #IGNORED}）：已确认为垃圾或推销询盘</li>
 * </ul>
 */
public enum InquiryStatus {

    CLASSIFIED(1),
    PENDING_ASSIGN(2),
    ASSIGNED(3),
    REPLIED(4),
    CONVERTED(5),
    IGNORED(6);

    private final int code;

    InquiryStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static InquiryStatus fromCode(int code) {
        return switch (code) {
            case 1 -> CLASSIFIED;
            case 2 -> PENDING_ASSIGN;
            case 3 -> ASSIGNED;
            case 4 -> REPLIED;
            case 5 -> CONVERTED;
            case 6 -> IGNORED;
            default -> throw new InvalidParameterException(
                    "status 非法，仅支持 1（已分级）、2（待分配）、3（已分配）、4（已回复）、5（已转化）、6（已忽略）");
        };
    }

    public static InquiryStatus fromCodeOrDefault(Integer code) {
        return code == null ? CLASSIFIED : fromCode(code);
    }

    /** 校验询盘允许修改分级建议。 */
    public void assertClassifiable() {
        switch (this) {
            case CONVERTED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_ALREADY_CONVERTED);
            case IGNORED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_IGNORED_CANNOT_OPERATE);
            case CLASSIFIED, PENDING_ASSIGN, ASSIGNED, REPLIED -> {
            }
        }
    }

    /** 校验询盘允许由主管手动分配或重新分配。 */
    public void assertAssignable() {
        switch (this) {
            case CONVERTED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_ALREADY_CONVERTED);
            case IGNORED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_IGNORED_CANNOT_OPERATE);
            case CLASSIFIED, PENDING_ASSIGN, ASSIGNED, REPLIED -> {
            }
        }
    }

    /** 校验询盘允许登记首次回复。 */
    public void assertRepliable(Long ownerUserId, Instant firstReplyAt) {
        switch (this) {
            case CONVERTED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_ALREADY_CONVERTED);
            case IGNORED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_IGNORED_CANNOT_OPERATE);
            case REPLIED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_ALREADY_REPLIED);
            case CLASSIFIED, PENDING_ASSIGN, ASSIGNED -> {
                if (ownerUserId == null) {
                    throw new BusinessException(InquiryErrorCodes.INQUIRY_OWNER_REQUIRED_BEFORE_REPLY);
                }
                if (firstReplyAt != null) {
                    throw new BusinessException(InquiryErrorCodes.INQUIRY_ALREADY_REPLIED);
                }
            }
        }
    }

    /** 校验询盘允许转线索或关联已有客户。 */
    public void assertConvertible(Long ownerUserId) {
        switch (this) {
            case CONVERTED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_ALREADY_CONVERTED);
            case IGNORED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_IGNORED_CANNOT_OPERATE);
            case CLASSIFIED, PENDING_ASSIGN, ASSIGNED, REPLIED -> {
                if (ownerUserId == null) {
                    throw new BusinessException(InquiryErrorCodes.INQUIRY_OWNER_REQUIRED_BEFORE_REPLY);
                }
            }
        }
    }

    /** 校验询盘处于已转化状态并计算主管解除关联后的回退状态。 */
    public InquiryStatus statusAfterUnlink(Instant firstReplyAt, Long ownerUserId) {
        if (this != CONVERTED) {
            throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_CONVERTED_CANNOT_UNLINK);
        }
        if (firstReplyAt != null) {
            return REPLIED;
        }
        return ownerUserId != null ? ASSIGNED : PENDING_ASSIGN;
    }

    /** 校验询盘允许标记为忽略。 */
    public void assertIgnorable() {
        switch (this) {
            case CONVERTED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_ALREADY_CONVERTED);
            case IGNORED -> throw new BusinessException(InquiryErrorCodes.INQUIRY_IGNORED_CANNOT_OPERATE);
            case CLASSIFIED, PENDING_ASSIGN, ASSIGNED, REPLIED -> {
            }
        }
    }

    /** 校验询盘处于已忽略状态并计算人工恢复后的状态。 */
    public InquiryStatus statusAfterRestore(Long ownerUserId, Instant firstReplyAt) {
        if (this != IGNORED) {
            throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_IGNORED_CANNOT_RESTORE);
        }
        if (firstReplyAt != null) {
            return REPLIED;
        }
        return ownerUserId != null ? ASSIGNED : CLASSIFIED;
    }

    /** 校验询盘允许逻辑删除（已转化的询盘保留溯源，禁止删除）。 */
    public void assertDeletable() {
        if (this == CONVERTED) {
            throw new BusinessException(InquiryErrorCodes.INQUIRY_ALREADY_CONVERTED);
        }
    }
}
