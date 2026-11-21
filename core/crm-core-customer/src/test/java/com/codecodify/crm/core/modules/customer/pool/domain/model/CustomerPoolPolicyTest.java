package com.codecodify.crm.core.modules.customer.pool.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link CustomerPoolPolicy} 与 {@link OwnerActionType} 单元测试：
 * 覆盖按客户等级计算未跟进截止时刻、未成交截止时刻、即将进公海预警窗口、
 * 原负责人冷却期边界、私海持有/锁定/月领取上限与自然月跨月时区计算。
 */
class CustomerPoolPolicyTest {

    private static final Instant BASE_TIME = Instant.parse("2026-10-01T00:00:00Z");

    @Test
    void computesFollowAndDealExpireDeadlinesByLevel() {
        CustomerPoolPolicy policy = CustomerPoolPolicy.defaultPolicy();

        assertThat(policy.followExpireDaysFor("A")).isEqualTo(60);
        assertThat(policy.followExpireDaysFor("B")).isEqualTo(30);
        assertThat(policy.followExpireDaysFor("C")).isEqualTo(15);
        assertThat(policy.followExpireDaysFor("D")).isEqualTo(15);
        assertThat(policy.followExpireDaysFor("E")).isEqualTo(30);
        assertThat(policy.followExpireDaysFor(null)).isEqualTo(30);

        // C 级客户未跟进天数为 15 天，若 contactLastTime 比 ownerTime 晚，取 max(ownerTime, contactLastTime)
        Instant contactTime = BASE_TIME.plus(Duration.ofDays(5));
        Instant expectedFollowExpire = contactTime.plus(Duration.ofDays(15));
        assertThat(policy.followExpireAt("C", BASE_TIME, contactTime)).isEqualTo(expectedFollowExpire);

        // 未成交回收截止时间基于 ownerTime + 90 天
        assertThat(policy.dealExpireAt(BASE_TIME)).isEqualTo(BASE_TIME.plus(Duration.ofDays(90)));
        assertThat(policy.earliestExpireAt("C", BASE_TIME, contactTime)).isEqualTo(expectedFollowExpire);
    }

    @Test
    void detectsExpiredAndExpiringSoonCustomersAndExemptsDealtOrLockedOrDisabled() {
        CustomerPoolPolicy policy = CustomerPoolPolicy.defaultPolicy();
        // C 级客户 ownerTime = BASE_TIME，无跟进记录，15 天后到期，预警提前 3 天（第 12 天进入预警窗口）
        Instant day11 = BASE_TIME.plus(Duration.ofDays(11));
        Instant day12 = BASE_TIME.plus(Duration.ofDays(12));
        Instant day15 = BASE_TIME.plus(Duration.ofDays(15));

        assertThat(policy.isExpiringSoon("C", false, false, BASE_TIME, null, day11)).isFalse();
        assertThat(policy.isExpiringSoon("C", false, false, BASE_TIME, null, day12)).isTrue();
        assertThat(policy.isExpired("C", false, false, BASE_TIME, null, day12)).isFalse();
        assertThat(policy.isExpired("C", false, false, BASE_TIME, null, day15)).isTrue();

        // 已成交或已锁定客户豁免预警与自动回收
        assertThat(policy.isExpired("C", true, false, BASE_TIME, null, day15)).isFalse();
        assertThat(policy.isExpired("C", false, true, BASE_TIME, null, day15)).isFalse();
        assertThat(policy.isExpiringSoon("C", true, false, BASE_TIME, null, day12)).isFalse();
        assertThat(policy.isExpiringSoon("C", false, true, BASE_TIME, null, day12)).isFalse();

        // SOHO 模式关闭公海开关时，全部豁免
        CustomerPoolPolicy disabledPolicy = new CustomerPoolPolicy(
                false, 30, 90, CustomerPoolPolicy.DEFAULT_LEVEL_FOLLOW_DAYS_JSON,
                3, 15, 300, false, 20, 50);
        assertThat(disabledPolicy.isExpired("C", false, false, BASE_TIME, null, day15)).isFalse();
        assertThat(disabledPolicy.isExpiringSoon("C", false, false, BASE_TIME, null, day12)).isFalse();
    }

    @Test
    void enforcesOriginalOwnerCooldownWindow() {
        CustomerPoolPolicy policy = CustomerPoolPolicy.defaultPolicy(); // cooldownDays = 15
        Instant poolEntered = BASE_TIME;
        Instant withinCooldown = poolEntered.plus(Duration.ofDays(15)).minusSeconds(1);
        Instant afterCooldown = poolEntered.plus(Duration.ofDays(15));

        // 原负责人 100L 在冷却期内自行领回被拒绝
        assertThatThrownBy(() -> policy.assertNotInCooldown(100L, 100L, poolEntered, withinCooldown))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_CLAIM_IN_COOLDOWN.code());

        // 满 15 天后原负责人可领回；其他员工 200L 在冷却期内也可随时领取
        policy.assertNotInCooldown(100L, 100L, poolEntered, afterCooldown);
        policy.assertNotInCooldown(200L, 100L, poolEntered, withinCooldown);
    }

    @Test
    void enforcesOwnerLockAndMonthlyClaimQuotas() {
        CustomerPoolPolicy policy = new CustomerPoolPolicy(
                true, 30, 90, CustomerPoolPolicy.DEFAULT_LEVEL_FOLLOW_DAYS_JSON,
                3, 15, 2, false, 1, 2);

        policy.assertOwnerQuotaAvailable(1L, 1);
        assertThatThrownBy(() -> policy.assertOwnerQuotaAvailable(2L, 1))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_OWNER_LIMIT_EXCEEDED.code());

        policy.assertLockQuotaAvailable(0L);
        assertThatThrownBy(() -> policy.assertLockQuotaAvailable(1L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_LOCK_LIMIT_EXCEEDED.code());

        policy.assertMonthlyClaimQuotaAvailable(1L);
        assertThatThrownBy(() -> policy.assertMonthlyClaimQuotaAvailable(2L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_MONTHLY_CLAIM_LIMIT_EXCEEDED.code());
    }

    @Test
    void computesNaturalYearMonthAcrossTimeZones() {
        // UTC 2026-10-31 16:30:00 对应 Asia/Shanghai (UTC+8) 的 2026-11-01 00:30:00
        Instant crossMonthInstant = Instant.parse("2026-10-31T16:30:00Z");
        assertThat(CustomerPoolPolicy.computeYearMonth(crossMonthInstant, ZoneId.of("UTC")))
                .isEqualTo(202610);
        assertThat(CustomerPoolPolicy.computeYearMonth(crossMonthInstant, ZoneId.of("Asia/Shanghai")))
                .isEqualTo(202611);
    }

    @Test
    void rejectsInvalidLevelJsonOrOutOfRangeParameters() {
        assertThatThrownBy(() -> new CustomerPoolPolicy(
                true, 30, 90, "{\"Z\":10}", 3, 15, 300, false, 20, 50))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> new CustomerPoolPolicy(
                true, 0, 90, CustomerPoolPolicy.DEFAULT_LEVEL_FOLLOW_DAYS_JSON, 3, 15, 300, false, 20, 50))
                .isInstanceOf(InvalidParameterException.class);
        assertThat(OwnerActionType.fromCode(4)).isEqualTo(OwnerActionType.AUTO_RECYCLE);
    }
}
