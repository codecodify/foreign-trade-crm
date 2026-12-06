package com.codecodify.crm.core.modules.opportunity.pipeline.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.opportunity.OpportunityErrorCodes;

import java.util.Locale;
import java.util.Objects;

/**
 * 外贸商机阶段与默认赢率枚举（对齐业务规则手册 §2.4、§3.5）：
 * <ul>
 *     <li>{@link #REQUIREMENT_CONFIRM} - 需求确认（默认赢率 10%）</li>
 *     <li>{@link #QUOTED} - 已报价（默认赢率 30%）</li>
 *     <li>{@link #SAMPLING} - 样品中（默认赢率 50%）</li>
 *     <li>{@link #NEGOTIATION} - 谈判（默认赢率 70%）</li>
 *     <li>{@link #WON} - 赢单（结束状态，固定赢率 100%）</li>
 *     <li>{@link #LOST} - 输单（结束状态，固定赢率 0%，必填原因）</li>
 *     <li>{@link #INVALID} - 无效（结束状态，固定赢率 0%，必填原因）</li>
 * </ul>
 */
public enum OpportunityStage {

    REQUIREMENT_CONFIRM(10, false, false),
    QUOTED(30, false, false),
    SAMPLING(50, false, false),
    NEGOTIATION(70, false, false),
    WON(100, true, false),
    LOST(0, true, true),
    INVALID(0, true, true);

    private final int defaultWinRate;
    private final boolean closed;
    private final boolean reasonRequired;

    OpportunityStage(int defaultWinRate, boolean closed, boolean reasonRequired) {
        this.defaultWinRate = defaultWinRate;
        this.closed = closed;
        this.reasonRequired = reasonRequired;
    }

    public int defaultWinRate() {
        return defaultWinRate;
    }

    public boolean isClosed() {
        return closed;
    }

    public boolean isReasonRequired() {
        return reasonRequired;
    }

    public static OpportunityStage fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("stage 不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "REQUIREMENT_CONFIRM" -> REQUIREMENT_CONFIRM;
            case "QUOTED" -> QUOTED;
            case "SAMPLING" -> SAMPLING;
            case "NEGOTIATION" -> NEGOTIATION;
            case "WON" -> WON;
            case "LOST" -> LOST;
            case "INVALID" -> INVALID;
            default -> throw new InvalidParameterException(
                    "stage 非法，仅支持 REQUIREMENT_CONFIRM、QUOTED、SAMPLING、NEGOTIATION、WON、LOST、INVALID");
        };
    }

    public static OpportunityStage fromCodeOrDefault(String raw) {
        return (raw == null || raw.isBlank()) ? REQUIREMENT_CONFIRM : fromCode(raw);
    }

    /** 校验当前阶段允许修改基础资料、替换产品明细或转移负责人。 */
    public void assertEditable() {
        if (this.closed) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_END_STAGE_IMMUTABLE);
        }
    }

    /** 校验允许从当前阶段流转到目标阶段。 */
    public void assertTransitionTo(OpportunityStage targetStage) {
        Objects.requireNonNull(targetStage, "targetStage 不能为空");
        if (this == targetStage) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_STAGE_UNCHANGED);
        }
        if (this.closed) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_END_STAGE_IMMUTABLE);
        }
    }

    /**
     * 计算当前阶段的有效赢率：
     * 结束阶段（WON=100, LOST=0, INVALID=0）固定锁定赢率；进行中阶段支持自定义赢率覆盖（0..100）。
     */
    public int resolveEffectiveWinRate(Integer customWinRate) {
        if (this.closed || customWinRate == null) {
            return defaultWinRate;
        }
        if (customWinRate < 0 || customWinRate > 100) {
            throw new InvalidParameterException("winRate 必须在 0 到 100 之间");
        }
        return customWinRate;
    }

    /** 校验当前商机处于输单或无效状态，允许由主管重新打开。 */
    public void assertReopenable() {
        if (this != LOST && this != INVALID) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_CLOSED_CANNOT_REOPEN);
        }
    }
}
