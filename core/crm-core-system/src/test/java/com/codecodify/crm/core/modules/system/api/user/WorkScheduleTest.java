package com.codecodify.crm.core.modules.system.api.user;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link WorkSchedule#workingSecondsBetween} 按工作日、班次与时区计算工作秒数的规则。
 * 以下时刻均按 Asia/Shanghai（UTC+8）解释，默认班次 9:00–18:00、工作日周一至周五。
 */
class WorkScheduleTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final Set<DayOfWeek> MONDAY_TO_FRIDAY = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
    private static final WorkSchedule DEFAULT =
            new WorkSchedule(MONDAY_TO_FRIDAY, SHANGHAI, LocalTime.of(9, 0), LocalTime.of(18, 0));

    @Test
    void countsOnlyThePartInsideTheShiftOnWorkdays() {
        // 周一 10:00 → 14:00：4 小时
        assertThat(DEFAULT.workingSecondsBetween(
                Instant.parse("2026-11-30T02:00:00Z"), Instant.parse("2026-11-30T06:00:00Z"))).isEqualTo(4 * 3600L);
        // 周一 08:00 → 10:00：班次 9 点才开始，只算 1 小时
        assertThat(DEFAULT.workingSecondsBetween(
                Instant.parse("2026-11-30T00:00:00Z"), Instant.parse("2026-11-30T02:00:00Z"))).isEqualTo(3600L);
        // 周一 19:00 → 次日 08:00：整段都在下班后，0 秒
        assertThat(DEFAULT.workingSecondsBetween(
                Instant.parse("2026-11-30T11:00:00Z"), Instant.parse("2026-12-01T00:00:00Z"))).isZero();
    }

    @Test
    void crossingMidnightAndWeekendOnlyKeepsWorkingHours() {
        // 周一 17:00 → 周二 10:00：周一 1 小时 + 周二 1 小时
        assertThat(DEFAULT.workingSecondsBetween(
                Instant.parse("2026-11-30T09:00:00Z"), Instant.parse("2026-12-01T02:00:00Z"))).isEqualTo(2 * 3600L);
        // 周五 17:00 → 下周一 10:00：周六周日不计，仍是 2 小时
        assertThat(DEFAULT.workingSecondsBetween(
                Instant.parse("2026-12-04T09:00:00Z"), Instant.parse("2026-12-07T02:00:00Z"))).isEqualTo(2 * 3600L);
        // 整整一周：5 个工作日 × 9 小时
        assertThat(DEFAULT.workingSecondsBetween(
                Instant.parse("2026-11-30T01:00:00Z"), Instant.parse("2026-12-07T01:00:00Z"))).isEqualTo(5 * 9 * 3600L);
    }

    @Test
    void respectsPersonalShiftAndReturnsZeroForEmptyOrReversedInterval() {
        WorkSchedule evening = new WorkSchedule(MONDAY_TO_FRIDAY, SHANGHAI, LocalTime.of(14, 0), LocalTime.of(22, 0));
        // 个人晚班 14:00–22:00：周一 09:00 → 16:00 只算 14:00–16:00 的 2 小时
        assertThat(evening.workingSecondsBetween(
                Instant.parse("2026-11-30T01:00:00Z"), Instant.parse("2026-11-30T08:00:00Z"))).isEqualTo(2 * 3600L);

        Instant at = Instant.parse("2026-11-30T02:00:00Z");
        assertThat(DEFAULT.workingSecondsBetween(at, at)).isZero();
        assertThat(DEFAULT.workingSecondsBetween(at.plusSeconds(60), at)).isZero();
    }

    @Test
    void rejectsShiftThatIsEmptyOrCrossesMidnight() {
        assertThatThrownBy(() -> new WorkSchedule(MONDAY_TO_FRIDAY, SHANGHAI, LocalTime.of(9, 0), LocalTime.of(9, 0)))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> new WorkSchedule(MONDAY_TO_FRIDAY, SHANGHAI, LocalTime.of(22, 0), LocalTime.of(6, 0)))
                .isInstanceOf(InvalidParameterException.class);
    }
}
