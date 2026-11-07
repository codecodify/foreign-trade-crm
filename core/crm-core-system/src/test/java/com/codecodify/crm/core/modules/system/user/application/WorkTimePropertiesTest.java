package com.codecodify.crm.core.modules.system.user.application;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 独立验证真实配置绑定与初始化，不启动扫描、连接池或数据库。 */
class WorkTimePropertiesTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void defaultsAndConfiguredWholeSecondRangeBindSuccessfully() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            var properties = context.getBean(WorkTimeProperties.class);
            assertThat(properties.getStart()).isEqualTo(LocalTime.of(9, 0));
            assertThat(properties.getEnd()).isEqualTo(LocalTime.of(18, 0));
            assertThat(properties.getZoneId()).isEqualTo(ZoneId.of("Asia/Shanghai"));
        });
        runner.withPropertyValues("crm.system.work-time.start=08:30:01", "crm.system.work-time.end=17:30:02",
                "crm.system.work-time.zone-id=UTC", "crm.system.work-time.work-days=SATURDAY")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    var properties = context.getBean(WorkTimeProperties.class);
                    assertThat(properties.getStart()).isEqualTo(LocalTime.of(8, 30, 1));
                    assertThat(properties.getWorkDays()).containsExactly(DayOfWeek.SATURDAY);
                    assertThat(properties.getZoneId()).isEqualTo(ZoneId.of("UTC"));
                });
    }

    @Test
    void reversedEqualAndFractionalTimesFailDuringStartup() {
        for (String[] overrides : new String[][]{
                {"start=18:00", "end=09:00"}, {"start=09:00", "end=09:00"},
                {"start=09:00:00.100"}, {"end=18:00:00.001"}}) {
            String[] properties = java.util.Arrays.stream(overrides)
                    .map(value -> "crm.system.work-time." + value).toArray(String[]::new);
            runner.withPropertyValues(properties).run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(IllegalArgumentException.class)
                        .hasStackTraceContaining("start < end");
            });
        }
    }

    @Test
    void nullTimesZoneAndWorkDaysAreRejectedAtInitialization() {
        var properties = new WorkTimeProperties();
        properties.setStart(null);
        assertThatThrownBy(properties::afterPropertiesSet).isInstanceOf(IllegalArgumentException.class);
        properties.setStart(LocalTime.of(9, 0));
        properties.setEnd(null);
        assertThatThrownBy(properties::afterPropertiesSet).isInstanceOf(IllegalArgumentException.class);
        properties.setEnd(LocalTime.of(18, 0));
        properties.setZoneId(null);
        assertThatThrownBy(properties::afterPropertiesSet).isInstanceOf(IllegalArgumentException.class);
        properties.setZoneId(ZoneId.of("UTC"));
        properties.setWorkDays(null);
        assertThatThrownBy(properties::afterPropertiesSet).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void configuredWorkDaysCannotBeMutatedThroughCallerCollections() {
        var properties = new WorkTimeProperties();
        var days = new HashSet<>(Set.of(DayOfWeek.MONDAY));
        properties.setWorkDays(days);
        properties.afterPropertiesSet();
        days.clear();
        assertThat(properties.getWorkDays()).containsExactly(DayOfWeek.MONDAY);
        assertThatThrownBy(() -> properties.getWorkDays().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties(WorkTimeProperties.class)
    static class PropertiesConfiguration {
    }
}
