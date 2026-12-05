package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserTokenPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 在线状态与工作时间的判断规则，含工作日、时区与个人覆盖。 */
@ExtendWith(MockitoExtension.class)
class OnlineStatusServiceTest {

    @Mock UserQueryPort queries;
    @Mock UserTokenPort tokens;

    OnlineStatusService service;
    WorkTimeProperties properties;

    @BeforeEach
    void setUp() {
        properties = new WorkTimeProperties();
        service = new OnlineStatusService(queries, Optional.of(tokens), properties);
    }

    private static UserView view(LocalTime workStart, int status) {
        return new UserView(9L, "admin", "管理员", 100L, null, null,
                workStart, workStart == null ? null : workStart.plusHours(8), false, status, null,
                Instant.parse("2026-10-25T08:00:00Z"));
    }

    @Test
    void onlineRequiresEnabledAccountAndActiveToken() {
        when(queries.getUser(1L)).thenReturn(Optional.of(view((LocalTime) null, 0)));
        when(tokens.hasActiveToken(1L)).thenReturn(true);
        assertThat(service.isOnline(1L)).isTrue();

        when(tokens.hasActiveToken(1L)).thenReturn(false);
        assertThat(service.isOnline(1L)).isFalse();

        when(queries.getUser(2L)).thenReturn(Optional.of(view((LocalTime) null, 1)));
        assertThat(service.isOnline(2L)).isFalse();

        when(queries.getUser(3L)).thenReturn(Optional.empty());
        assertThat(service.isOnline(3L)).isFalse();
    }

    @Test
    void onlineUserIdsIntersectEnabledAndTokenHolders() {
        when(queries.findEnabledIds(Set.of(1L, 2L, 3L))).thenReturn(Set.of(1L, 2L));
        when(tokens.filterOnlineUserIds(Set.of(1L, 2L))).thenReturn(Set.of(2L, 3L));
        assertThat(service.getOnlineUserIds(java.util.List.of(1L, 2L, 3L))).containsExactly(2L);
        assertThat(service.getOnlineUserIds(null)).isEmpty();
        assertThat(service.getOnlineUserIds(java.util.List.of())).isEmpty();
    }

    @Test
    void workTimeRangeFollowsGlobalWithoutPersonalOverride() {
        when(queries.getUser(9L)).thenReturn(Optional.of(view((LocalTime) null, 0)));
        var range = service.getWorkTimeRange(9L);
        assertThat(range.start()).isEqualTo(LocalTime.of(9, 0));
        assertThat(range.end()).isEqualTo(LocalTime.of(18, 0));
        assertThat(range.zoneId()).isEqualTo(ZoneId.of("Asia/Shanghai"));
        assertThat(range.overridden()).isFalse();
    }

    @Test
    void workTimeRangeReflectsPersonalOverride() {
        when(queries.getUser(9L)).thenReturn(Optional.of(view(LocalTime.of(8, 0), 0)));
        var range = service.getWorkTimeRange(9L);
        assertThat(range.start()).isEqualTo(LocalTime.of(8, 0));
        assertThat(range.end()).isEqualTo(LocalTime.of(16, 0));
        assertThat(range.zoneId()).isEqualTo(ZoneId.of("Asia/Shanghai"));
        assertThat(range.overridden()).isTrue();
    }

    @Test
    void workTimeRangeRejectsMissingUser() {
        when(queries.getUser(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getWorkTimeRange(9L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
    }

    @Test
    void workTimeUsesConfiguredZoneInsteadOfServerDefault() {
        when(queries.getUser(9L)).thenReturn(Optional.of(view((LocalTime) null, 0)));
        // 2026-10-26 01:30 UTC = 周一 09:30 Asia/Shanghai：工作时间内。
        assertThat(service.isInWorkTime(9L, Instant.parse("2026-10-26T01:30:00Z"))).isTrue();
        // 2026-10-26 10:30 UTC = 周一 18:30 Asia/Shanghai：班次结束之后。
        assertThat(service.isInWorkTime(9L, Instant.parse("2026-10-26T10:30:00Z"))).isFalse();
        // 2026-10-26 00:59 UTC = 周一 08:59 Asia/Shanghai：班次开始之前。
        assertThat(service.isInWorkTime(9L, Instant.parse("2026-10-26T00:59:00Z"))).isFalse();
    }

    @Test
    void weekendIsNeverWorkTime() {
        when(queries.getUser(9L)).thenReturn(Optional.of(view((LocalTime) null, 0)));
        // 2026-10-31 为周六（Asia/Shanghai）。
        assertThat(service.isInWorkTime(9L, Instant.parse("2026-10-31T02:00:00Z"))).isFalse();
    }

    @Test
    void personalOverrideOnlyReplacesStartAndEnd() {
        when(queries.getUser(9L)).thenReturn(Optional.of(view(LocalTime.of(8, 0), 0)));
        // 周六按全局工作日仍为休息日，个人覆盖不改变工作日。
        assertThat(service.isInWorkTime(9L, Instant.parse("2026-10-31T02:00:00Z"))).isFalse();
        // 周一 08:30 Asia/Shanghai：个人班次已开始。
        assertThat(service.isInWorkTime(9L, Instant.parse("2026-10-26T00:30:00Z"))).isTrue();
    }

    @Test
    void missingOrDisabledUserIsNeverInWorkTime() {
        when(queries.getUser(1L)).thenReturn(Optional.empty());
        assertThat(service.isInWorkTime(1L, Instant.now())).isFalse();
        when(queries.getUser(2L)).thenReturn(Optional.of(view((LocalTime) null, 1)));
        assertThat(service.isInWorkTime(2L, Instant.now())).isFalse();
        verifyNoInteractions(tokens);
    }

    @Test
    void configuredWorkDaysAndZoneAreHonoured() {
        properties.setWorkDays(java.util.EnumSet.of(java.time.DayOfWeek.SATURDAY));
        properties.setZoneId(ZoneId.of("UTC"));
        when(queries.getUser(9L)).thenReturn(Optional.of(view((LocalTime) null, 0)));
        // 周六 10:00 UTC：按调整后的全局规则为工作时间。
        assertThat(service.isInWorkTime(9L, Instant.parse("2026-10-31T10:00:00Z"))).isTrue();
        // 周一 10:00 UTC：不再是工作日。
        assertThat(service.isInWorkTime(9L, Instant.parse("2026-10-26T10:00:00Z"))).isFalse();
    }

    @Test
    void workScheduleTakesShiftFromPersonalOverrideOrGlobalDefault() {
        when(queries.getUser(9L)).thenReturn(Optional.of(view(LocalTime.of(8, 0), 0)));
        var personal = service.getWorkSchedule(9L);
        assertThat(personal.start()).isEqualTo(LocalTime.of(8, 0));
        assertThat(personal.end()).isEqualTo(LocalTime.of(16, 0));

        when(queries.getUser(10L)).thenReturn(Optional.of(new UserView(10L, "sales", "业务员", 100L, null, null,
                null, null, false, 0, null, Instant.parse("2026-10-25T08:00:00Z"))));
        var global = service.getWorkSchedule(10L);
        assertThat(global.start()).isEqualTo(LocalTime.of(9, 0));
        assertThat(global.end()).isEqualTo(LocalTime.of(18, 0));

        // 工作日与时区始终沿用全局配置，个人覆盖只改班次起止
        assertThat(personal.workDays()).isEqualTo(global.workDays())
                .containsExactlyInAnyOrder(java.time.DayOfWeek.values()[0], java.time.DayOfWeek.values()[1],
                        java.time.DayOfWeek.values()[2], java.time.DayOfWeek.values()[3],
                        java.time.DayOfWeek.values()[4]);
        assertThat(personal.zoneId()).isEqualTo(ZoneId.of("Asia/Shanghai"));
        assertThat(service.getGlobalWorkSchedule()).isEqualTo(global);

        when(queries.getUser(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getWorkSchedule(404L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
    }

    @Test
    void workSchedulesBatchSkipsMissingUsersAndEmptyInput() {
        when(queries.getUsers(java.util.List.of(9L, 10L))).thenReturn(java.util.List.of(
                view(LocalTime.of(8, 0), 0),
                new UserView(10L, "sales", "业务员", 100L, null, null,
                        null, null, false, 1, null, Instant.parse("2026-10-25T08:00:00Z"))));

        var schedules = service.getWorkSchedules(java.util.List.of(9L, 10L));

        // 禁用用户仍返回作息，供历史单据按其班次统计
        assertThat(schedules).containsOnlyKeys(9L, 10L);
        assertThat(schedules.get(9L).start()).isEqualTo(LocalTime.of(8, 0));
        assertThat(schedules.get(10L).start()).isEqualTo(LocalTime.of(9, 0));
        assertThat(service.getWorkSchedules(null)).isEmpty();
        assertThat(service.getWorkSchedules(java.util.List.of())).isEmpty();
        verifyNoInteractions(tokens);
    }

}
