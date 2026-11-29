package com.codecodify.crm.core.modules.lead.lead.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.lead.LeadErrorCodes;

import java.time.Instant;

/**
 * 外贸线索生命周期状态枚举（对齐业务规则手册 §2.2）：
 * <ul>
 *     <li>{@code 0} - 未跟进（{@link #UNFOLLOWED}）</li>
 *     <li>{@code 1} - 跟进中（{@link #FOLLOWING}）</li>
 *     <li>{@code 2} - 已转化（{@link #TRANSFORMED}）</li>
 *     <li>{@code 3} - 无效（{@link #INVALID}）</li>
 * </ul>
 */
public enum LeadStatus {

    UNFOLLOWED(0),
    FOLLOWING(1),
    TRANSFORMED(2),
    INVALID(3);

    private final int code;

    LeadStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static LeadStatus fromCode(int code) {
        return switch (code) {
            case 0 -> UNFOLLOWED;
            case 1 -> FOLLOWING;
            case 2 -> TRANSFORMED;
            case 3 -> INVALID;
            default -> throw new InvalidParameterException("status 非法，仅支持 0（未跟进）、1（跟进中）、2（已转化）、3（无效）");
        };
    }

    public static LeadStatus fromCodeOrDefault(Integer code) {
        return code == null ? UNFOLLOWED : fromCode(code);
    }

    /** 校验线索允许修改基础资料或转移负责人。 */
    public void assertEditable() {
        switch (this) {
            case TRANSFORMED -> throw new BusinessException(LeadErrorCodes.LEAD_ALREADY_TRANSFORMED);
            case INVALID -> throw new BusinessException(LeadErrorCodes.LEAD_INVALID_CANNOT_OPERATE);
            case UNFOLLOWED, FOLLOWING -> {
            }
        }
    }

    /** 校验线索允许写跟进记录并计算写跟进后的新状态（未跟进 -> 跟进中）。 */
    public LeadStatus statusAfterFollowUp() {
        return switch (this) {
            case UNFOLLOWED, FOLLOWING -> FOLLOWING;
            case TRANSFORMED -> throw new BusinessException(LeadErrorCodes.LEAD_ALREADY_TRANSFORMED);
            case INVALID -> throw new BusinessException(LeadErrorCodes.LEAD_INVALID_CANNOT_OPERATE);
        };
    }

    /** 校验线索允许执行“一键转客户”。 */
    public void assertTransformable() {
        switch (this) {
            case UNFOLLOWED, FOLLOWING -> {
            }
            case TRANSFORMED -> throw new BusinessException(LeadErrorCodes.LEAD_ALREADY_TRANSFORMED);
            case INVALID -> throw new BusinessException(LeadErrorCodes.LEAD_INVALID_CANNOT_OPERATE);
        }
    }

    /** 校验线索允许标记为无效。 */
    public void assertDisqualifiable() {
        switch (this) {
            case UNFOLLOWED, FOLLOWING -> {
            }
            case TRANSFORMED -> throw new BusinessException(LeadErrorCodes.LEAD_ALREADY_TRANSFORMED);
            case INVALID -> throw new BusinessException(LeadErrorCodes.LEAD_INVALID_CANNOT_OPERATE);
        }
    }

    /** 校验线索处于无效状态并计算主管恢复后的状态（若已有最近跟进时间则恢复为跟进中，否则恢复为未跟进）。 */
    public LeadStatus statusAfterReopen(Instant contactLastTime) {
        if (this != INVALID) {
            throw new BusinessException(LeadErrorCodes.LEAD_NOT_INVALID_CANNOT_REOPEN);
        }
        return contactLastTime != null ? FOLLOWING : UNFOLLOWED;
    }

    /** 校验线索允许逻辑删除（已转化的线索保留溯源，禁止删除）。 */
    public void assertDeletable() {
        if (this == TRANSFORMED) {
            throw new BusinessException(LeadErrorCodes.LEAD_ALREADY_TRANSFORMED);
        }
    }
}
