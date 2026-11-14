package com.codecodify.crm.core.modules.system.user.adapter.api;

import com.codecodify.crm.core.modules.system.api.user.WorkTimeRangeDto;
import com.codecodify.crm.core.modules.system.user.application.OnlineStatusService;
import com.codecodify.crm.core.modules.system.user.application.dto.WorkTimeView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/** 在线状态公开 API 测试：校验时区补充与不可变集合返回。 */
@ExtendWith(MockitoExtension.class)
class OnlineStatusApiImplTest {

    @Mock OnlineStatusService onlineStatusService;

    @InjectMocks OnlineStatusApiImpl api;

    @Test
    void workTimeRangeCarriesConfiguredZone() {
        when(onlineStatusService.getWorkTimeRange(9L))
                .thenReturn(new WorkTimeView(LocalTime.of(8, 30), LocalTime.of(17, 30),
                        ZoneId.of("Asia/Shanghai"), true));
        WorkTimeRangeDto dto = api.getWorkTimeRange(9L, LocalDate.of(2026, 10, 26));
        assertThat(dto.start()).isEqualTo(LocalTime.of(8, 30));
        assertThat(dto.end()).isEqualTo(LocalTime.of(17, 30));
        assertThat(dto.overridden()).isTrue();
        assertThat(dto.zoneId()).isEqualTo(ZoneId.of("Asia/Shanghai"));
    }

    @Test
    void onlineDelegationReturnsImmutableSnapshot() {
        when(onlineStatusService.isOnline(9L)).thenReturn(true);
        assertThat(api.isOnline(9L)).isTrue();

        var input = new java.util.HashSet<>(Set.of(1L, 2L));
        when(onlineStatusService.getOnlineUserIds(input)).thenReturn(input);
        Set<Long> result = api.getOnlineUserIds(input);
        input.clear();
        assertThat(result).containsExactlyInAnyOrder(1L, 2L);
        assertThatThrownBy(result::clear).isInstanceOf(UnsupportedOperationException.class);

        when(onlineStatusService.getOnlineUserIds(List.of())).thenReturn(Set.of());
        assertThat(api.getOnlineUserIds(List.of())).isEmpty();
    }

    @Test
    void inWorkTimeDelegatesUntouched() {
        Instant instant = Instant.parse("2026-10-26T01:30:00Z");
        when(onlineStatusService.isInWorkTime(9L, instant)).thenReturn(true);
        assertThat(api.isInWorkTime(9L, instant)).isTrue();
    }
}
