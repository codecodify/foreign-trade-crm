package com.codecodify.crm.core.modules.activity.reminder.application;

import com.codecodify.crm.core.modules.activity.api.ReminderProvider;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderItemDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderPageDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderType;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskView;
import com.codecodify.crm.core.modules.activity.task.application.port.ActivityTaskQueryPort;
import com.codecodify.crm.core.modules.system.api.user.OnlineStatusApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * 待办任务内置提醒提供者（包内可见）：提供 {@link ReminderType#TODAY_TASK} 与 {@link ReminderType#OVERDUE_TASK}。
 */
final class TaskReminderProviders {

    private static final String BIZ_TYPE_TASK = "activity_task";

    private TaskReminderProviders() {
    }

    static ZoneId resolveWorkZone(
            long currentUserId,
            Instant now,
            Optional<OnlineStatusApi> onlineStatusApi,
            Clock clock) {
        if (currentUserId <= 0L) {
            return clock.getZone();
        }
        return onlineStatusApi
                .map(api -> api.getWorkTimeRange(currentUserId, LocalDate.ofInstant(now, clock.getZone())).zoneId())
                .orElseGet(clock::getZone);
    }

    @Component
    @RequiredArgsConstructor
    static final class TodayTaskReminderProvider implements ReminderProvider {

        private final ActivityTaskQueryPort taskQueries;
        private final Optional<OnlineStatusApi> onlineStatusApi;
        private final Clock clock;

        @Override
        public ReminderType reminderType() {
            return ReminderType.TODAY_TASK;
        }

        @Override
        public long countReminders(long currentUserId) {
            if (currentUserId <= 0L) {
                return 0L;
            }
            Instant now = clock.instant();
            ZoneId zone = resolveWorkZone(currentUserId, now, onlineStatusApi, clock);
            LocalDate today = now.atZone(zone).toLocalDate();
            Instant todayStart = today.atStartOfDay(zone).toInstant();
            Instant tomorrowStart = today.plusDays(1).atStartOfDay(zone).toInstant();
            return taskQueries.countPendingByAssigneeAndDueWindow(currentUserId, todayStart, tomorrowStart);
        }

        @Override
        public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
            if (currentUserId <= 0L) {
                return new ReminderPageDto(0L, List.of());
            }
            Instant now = clock.instant();
            ZoneId zone = resolveWorkZone(currentUserId, now, onlineStatusApi, clock);
            LocalDate today = now.atZone(zone).toLocalDate();
            Instant todayStart = today.atStartOfDay(zone).toInstant();
            Instant tomorrowStart = today.plusDays(1).atStartOfDay(zone).toInstant();

            long total = taskQueries.countPendingByAssigneeAndDueWindow(currentUserId, todayStart, tomorrowStart);
            if (total == 0L) {
                return new ReminderPageDto(0L, List.of());
            }
            int offset = Math.max(0, (pageNo - 1) * pageSize);
            List<ReminderItemDto> items = taskQueries.listPendingByAssigneeAndDueWindow(
                            currentUserId, todayStart, tomorrowStart, offset, pageSize)
                    .stream()
                    .map(t -> toReminderItem(ReminderType.TODAY_TASK, t, "今日到期未完成待办"))
                    .toList();
            return new ReminderPageDto(total, items);
        }
    }

    @Component
    @RequiredArgsConstructor
    static final class OverdueTaskReminderProvider implements ReminderProvider {

        private final ActivityTaskQueryPort taskQueries;
        private final Clock clock;

        @Override
        public ReminderType reminderType() {
            return ReminderType.OVERDUE_TASK;
        }

        @Override
        public long countReminders(long currentUserId) {
            if (currentUserId <= 0L) {
                return 0L;
            }
            return taskQueries.countPendingByAssigneeAndDueWindow(currentUserId, null, clock.instant());
        }

        @Override
        public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
            if (currentUserId <= 0L) {
                return new ReminderPageDto(0L, List.of());
            }
            Instant now = clock.instant();
            long total = taskQueries.countPendingByAssigneeAndDueWindow(currentUserId, null, now);
            if (total == 0L) {
                return new ReminderPageDto(0L, List.of());
            }
            int offset = Math.max(0, (pageNo - 1) * pageSize);
            List<ReminderItemDto> items = taskQueries.listPendingByAssigneeAndDueWindow(
                            currentUserId, null, now, offset, pageSize)
                    .stream()
                    .map(t -> toReminderItem(ReminderType.OVERDUE_TASK, t, "待办任务已逾期"))
                    .toList();
            return new ReminderPageDto(total, items);
        }
    }

    private static ReminderItemDto toReminderItem(
            ReminderType type,
            ActivityTaskView task,
            String defaultSubtitle) {
        String subtitle = (task.content() != null && !task.content().isBlank())
                ? task.content()
                : defaultSubtitle;
        return new ReminderItemDto(
                type,
                BIZ_TYPE_TASK,
                task.id(),
                task.customerId(),
                task.title(),
                subtitle,
                task.dueTime());
    }
}
