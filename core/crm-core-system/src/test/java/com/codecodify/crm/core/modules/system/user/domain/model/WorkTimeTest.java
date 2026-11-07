package com.codecodify.crm.core.modules.system.user.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 个人工作时间值对象的成对与先后规则。 */
class WorkTimeTest {

    @Test
    void followGlobalKeepsNullPairWithoutOverride() {
        assertThat(WorkTime.FOLLOW_GLOBAL.overridden()).isFalse();
        assertThatThrownBy(WorkTime.FOLLOW_GLOBAL::requireStart)
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void halfSuppliedPairIsRejected() {
        assertThatThrownBy(() -> new WorkTime(LocalTime.of(9, 0), null))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_WORK_TIME_INVALID));
        assertThatThrownBy(() -> new WorkTime(null, LocalTime.of(18, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_WORK_TIME_INVALID));
    }

    @Test
    void overnightOrEqualRangeIsRejected() {
        assertThatThrownBy(() -> new WorkTime(LocalTime.of(18, 0), LocalTime.of(9, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_WORK_TIME_INVALID));
        assertThatThrownBy(() -> new WorkTime(LocalTime.of(9, 0), LocalTime.of(9, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_WORK_TIME_INVALID));
    }

    @Test
    void validOverrideExposesBothEnds() {
        WorkTime workTime = new WorkTime(LocalTime.of(8, 30), LocalTime.of(17, 30));
        assertThat(workTime.overridden()).isTrue();
        assertThat(workTime.requireStart()).isEqualTo(LocalTime.of(8, 30));
        assertThat(workTime.requireEnd()).isEqualTo(LocalTime.of(17, 30));
    }

    @Test
    void fractionalSecondsCannotCollapseToEqualTimesAfterPersistence() {
        for (var pair : new LocalTime[][]{
                {LocalTime.parse("09:00:00.100"), LocalTime.parse("09:00:00.200")},
                {LocalTime.parse("09:00:00.000000001"), LocalTime.of(18, 0)},
                {LocalTime.of(9, 0), LocalTime.parse("18:00:00.100")}}) {
            assertThatThrownBy(() -> new WorkTime(pair[0], pair[1]))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_WORK_TIME_INVALID));
        }
        assertThat(new WorkTime(LocalTime.of(9, 0, 1), LocalTime.of(9, 0, 2)).overridden()).isTrue();
    }
}
