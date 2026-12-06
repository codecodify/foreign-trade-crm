package com.codecodify.crm.core.modules.opportunity.pipeline.domain.model;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.opportunity.OpportunityErrorCodes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 外贸商机（Opportunity）领域聚合根：
 * 组合 {@link OpportunityStage} 与 {@link OpportunityForecast}，
 * 维护阶段与赢率调整、结束状态不可变、输单原因必填、主管重开及最近有效活动时间刷新规则。
 */
public final class Opportunity {

    public enum Change {
        NAME,
        CONTACT,
        STAGE_AND_CLOSE,
        FORECAST,
        OWNERSHIP,
        LAST_ACTIVITY,
        REMARK
    }

    private static final int MAX_NAME_LEN = 255;
    private static final int MAX_LOSE_REASON_LEN = 255;
    private static final int MAX_REMARK_LEN = 1_000;

    private final Long id;
    private String name;
    private final long customerId;
    private Long contactId;
    private OpportunityStage stage;
    private OpportunityForecast forecast;
    private String loseReason;
    private Instant closeTime;
    private long ownerUserId;
    private Long deptId;
    private Instant lastActivityTime;
    private String remark;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Opportunity(
            Long id,
            String name,
            long customerId,
            Long contactId,
            OpportunityStage stage,
            OpportunityForecast forecast,
            String loseReason,
            Instant closeTime,
            long ownerUserId,
            Long deptId,
            Instant lastActivityTime,
            String remark) {
        this.id = id;
        this.name = normalizeRequiredName(name);
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (contactId != null && contactId <= 0L) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
        this.customerId = customerId;
        this.contactId = contactId;
        this.stage = Objects.requireNonNull(stage, "stage 不能为空");
        this.forecast = Objects.requireNonNull(forecast, "forecast 不能为空");
        this.loseReason = normalizeOptional(loseReason, "loseReason", MAX_LOSE_REASON_LEN);
        if (stage.isReasonRequired() && this.loseReason == null) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_LOSE_REASON_REQUIRED);
        }
        this.closeTime = closeTime;
        if (ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        this.ownerUserId = ownerUserId;
        this.deptId = deptId;
        this.lastActivityTime = Objects.requireNonNull(lastActivityTime, "lastActivityTime 不能为空");
        this.remark = normalizeOptional(remark, "remark", MAX_REMARK_LEN);
    }

    /** 创建待持久化的新商机。 */
    public static Opportunity create(
            String name,
            long customerId,
            Long contactId,
            OpportunityStage stage,
            OpportunityForecast forecast,
            String loseReason,
            long ownerUserId,
            Long deptId,
            Instant now,
            String remark) {
        Instant initialCloseTime = stage.isClosed() ? now : null;
        return new Opportunity(
                null,
                name,
                customerId,
                contactId,
                stage,
                forecast,
                loseReason,
                initialCloseTime,
                ownerUserId,
                deptId,
                now,
                remark);
    }

    /** 从持久化行恢复已存在的商机聚合。 */
    public static Opportunity restore(
            long id,
            String name,
            long customerId,
            Long contactId,
            OpportunityStage stage,
            OpportunityForecast forecast,
            String loseReason,
            Instant closeTime,
            long ownerUserId,
            Long deptId,
            Instant lastActivityTime,
            String remark) {
        if (id <= 0L) {
            throw new InvalidParameterException("商机 ID 必须大于 0");
        }
        return new Opportunity(
                id,
                name,
                customerId,
                contactId,
                stage,
                forecast,
                loseReason,
                closeTime,
                ownerUserId,
                deptId,
                lastActivityTime,
                remark);
    }

    /** 局部更新进行中商机的基础资料与预测金额。 */
    public void updateProfile(
            FieldChange<String> nameChange,
            FieldChange<Long> contactIdChange,
            FieldChange<String> currencyChange,
            FieldChange<BigDecimal> expectedAmountChange,
            FieldChange<Integer> winRateChange,
            FieldChange<LocalDate> expectedCloseDateChange,
            FieldChange<String> remarkChange,
            Instant now) {
        stage.assertEditable();

        nameChange.ifSupplied(v -> {
            String normalized = normalizeRequiredName(v);
            if (!Objects.equals(this.name, normalized)) {
                this.name = normalized;
                changes.add(Change.NAME);
            }
        });

        contactIdChange.ifSupplied(v -> {
            if (v != null && v <= 0L) {
                throw new InvalidParameterException("contactId 必须大于 0");
            }
            if (!Objects.equals(this.contactId, v)) {
                this.contactId = v;
                changes.add(Change.CONTACT);
            }
        });

        boolean forecastSupplied = currencyChange.supplied()
                || expectedAmountChange.supplied()
                || winRateChange.supplied()
                || expectedCloseDateChange.supplied();
        if (forecastSupplied) {
            int nextWinRate = winRateChange.supplied()
                    ? stage.resolveEffectiveWinRate(winRateChange.orElseNull())
                    : forecast.winRate();
            OpportunityForecast nextForecast = new OpportunityForecast(
                    currencyChange.supplied() ? currencyChange.orElseNull() : forecast.currency(),
                    expectedAmountChange.supplied() ? expectedAmountChange.orElseNull() : forecast.expectedAmount(),
                    nextWinRate,
                    expectedCloseDateChange.supplied() ? expectedCloseDateChange.orElseNull() : forecast.expectedCloseDate());
            if (!Objects.equals(this.forecast, nextForecast)) {
                this.forecast = nextForecast;
                changes.add(Change.FORECAST);
            }
        }

        remarkChange.ifSupplied(v -> {
            String normalized = normalizeOptional(v, "remark", MAX_REMARK_LEN);
            if (!Objects.equals(this.remark, normalized)) {
                this.remark = normalized;
                changes.add(Change.REMARK);
            }
        });

        if (!changes.isEmpty()) {
            touchActivity(now);
        }
    }

    /** 推进或结束商机阶段（自动同步阶段赢率、校验输单/无效原因并刷新活动时间）。 */
    public void advanceStage(
            OpportunityStage targetStage,
            Integer customWinRate,
            String reason,
            Instant now) {
        stage.assertTransitionTo(targetStage);
        String normalizedReason = normalizeOptional(reason, "loseReason", MAX_LOSE_REASON_LEN);
        if (targetStage.isReasonRequired() && normalizedReason == null) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_LOSE_REASON_REQUIRED);
        }

        int nextWinRate = targetStage.resolveEffectiveWinRate(customWinRate);
        this.stage = targetStage;
        this.loseReason = targetStage.isReasonRequired() ? normalizedReason : null;
        this.closeTime = targetStage.isClosed() ? now : null;
        this.forecast = forecast.withWinRate(nextWinRate);
        changes.add(Change.STAGE_AND_CLOSE);
        changes.add(Change.FORECAST);
        touchActivity(now);
    }

    /** 主管将已输单或已无效的商机重新打开（恢复至需求确认阶段，赢率 10%）。 */
    public void reopen(Instant now) {
        stage.assertReopenable();
        this.stage = OpportunityStage.REQUIREMENT_CONFIRM;
        this.loseReason = null;
        this.closeTime = null;
        this.forecast = forecast.withWinRate(OpportunityStage.REQUIREMENT_CONFIRM.defaultWinRate());
        changes.add(Change.STAGE_AND_CLOSE);
        changes.add(Change.FORECAST);
        touchActivity(now);
    }

    /** 当替换商机产品明细后，同步更新商机预计金额并刷新活动时间。 */
    public void syncAmountFromItems(BigDecimal itemsTotalAmount, Instant now) {
        stage.assertEditable();
        OpportunityForecast nextForecast = forecast.withExpectedAmount(itemsTotalAmount);
        if (!Objects.equals(this.forecast, nextForecast)) {
            this.forecast = nextForecast;
            changes.add(Change.FORECAST);
        }
        touchActivity(now);
    }

    /** 刷新商机最近一次有效活动时间（重置阶段停滞计时）。 */
    public void touchActivity(Instant activityTime) {
        Objects.requireNonNull(activityTime, "activityTime 不能为空");
        if (this.lastActivityTime == null || activityTime.isAfter(this.lastActivityTime)) {
            this.lastActivityTime = activityTime;
            changes.add(Change.LAST_ACTIVITY);
        }
    }

    /** 转移进行中商机的负责人。 */
    public void transferOwnership(long newOwnerUserId, Long newDeptId) {
        stage.assertEditable();
        if (newOwnerUserId <= 0L) {
            throw new InvalidParameterException("newOwnerUserId 必须大于 0");
        }
        if (this.ownerUserId != newOwnerUserId || !Objects.equals(this.deptId, newDeptId)) {
            this.ownerUserId = newOwnerUserId;
            this.deptId = newDeptId;
            changes.add(Change.OWNERSHIP);
        }
    }

    private static String normalizeRequiredName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("商机名称不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_NAME_LEN) {
            throw new InvalidParameterException("商机名称长度不能超过 " + MAX_NAME_LEN + " 个字符");
        }
        return trimmed;
    }

    private static String normalizeOptional(String raw, String field, int maxLength) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new InvalidParameterException(field + " 长度不能超过 " + maxLength + " 个字符");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("商机尚未持久化，无持久化 ID");
        }
        return id;
    }

    public String name() {
        return name;
    }

    public long customerId() {
        return customerId;
    }

    public Long contactId() {
        return contactId;
    }

    public OpportunityStage stage() {
        return stage;
    }

    public OpportunityForecast forecast() {
        return forecast;
    }

    public String currency() {
        return forecast.currency();
    }

    public BigDecimal expectedAmount() {
        return forecast.expectedAmount();
    }

    public int winRate() {
        return forecast.winRate();
    }

    public BigDecimal weightedAmount() {
        return forecast.weightedAmount();
    }

    public LocalDate expectedCloseDate() {
        return forecast.expectedCloseDate();
    }

    public String loseReason() {
        return loseReason;
    }

    public Instant closeTime() {
        return closeTime;
    }

    public long ownerUserId() {
        return ownerUserId;
    }

    public Long deptId() {
        return deptId;
    }

    public Instant lastActivityTime() {
        return lastActivityTime;
    }

    public String remark() {
        return remark;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }
}
