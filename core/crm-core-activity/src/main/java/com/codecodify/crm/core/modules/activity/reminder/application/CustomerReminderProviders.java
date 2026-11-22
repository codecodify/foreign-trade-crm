package com.codecodify.crm.core.modules.activity.reminder.application;

import com.codecodify.crm.core.modules.activity.api.ReminderProvider;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderItemDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderPageDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderType;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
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
 * 客户跟进与公海预警内置提醒提供者（包内可见）：
 * 通过 {@link CustomerApi} 提供 {@link ReminderType#TODAY_CONTACT_CUSTOMER}、
 * {@link ReminderType#NEVER_FOLLOWED_CUSTOMER} 与 {@link ReminderType#POOL_EXPIRING_CUSTOMER}。
 */
final class CustomerReminderProviders {

    private static final String BIZ_TYPE_CUSTOMER = "customer";

    private CustomerReminderProviders() {
    }

    @Component
    @RequiredArgsConstructor
    static final class TodayContactCustomerReminderProvider implements ReminderProvider {

        private final CustomerApi customerApi;
        private final Optional<OnlineStatusApi> onlineStatusApi;
        private final Clock clock;

        @Override
        public ReminderType reminderType() {
            return ReminderType.TODAY_CONTACT_CUSTOMER;
        }

        @Override
        public long countReminders(long currentUserId) {
            return filterTodayContactCustomers(currentUserId).size();
        }

        @Override
        public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
            List<CustomerDto> matching = filterTodayContactCustomers(currentUserId);
            return paginateCustomers(
                    matching,
                    pageNo,
                    pageSize,
                    ReminderType.TODAY_CONTACT_CUSTOMER,
                    "计划今日联系跟进",
                    CustomerDto::contactNextTime);
        }

        private List<CustomerDto> filterTodayContactCustomers(long currentUserId) {
            if (currentUserId <= 0L) {
                return List.of();
            }
            Instant now = clock.instant();
            ZoneId zone = TaskReminderProviders.resolveWorkZone(currentUserId, now, onlineStatusApi, clock);
            LocalDate today = now.atZone(zone).toLocalDate();
            Instant todayStart = today.atStartOfDay(zone).toInstant();
            Instant tomorrowStart = today.plusDays(1).atStartOfDay(zone).toInstant();

            return customerApi.listOwnedCustomersForReminder(currentUserId).stream()
                    .filter(c -> c.contactNextTime() != null
                            && !c.contactNextTime().isBefore(todayStart)
                            && c.contactNextTime().isBefore(tomorrowStart))
                    .toList();
        }
    }

    @Component
    @RequiredArgsConstructor
    static final class NeverFollowedCustomerReminderProvider implements ReminderProvider {

        private final CustomerApi customerApi;

        @Override
        public ReminderType reminderType() {
            return ReminderType.NEVER_FOLLOWED_CUSTOMER;
        }

        @Override
        public long countReminders(long currentUserId) {
            return filterNeverFollowedCustomers(currentUserId).size();
        }

        @Override
        public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
            List<CustomerDto> matching = filterNeverFollowedCustomers(currentUserId);
            return paginateCustomers(
                    matching,
                    pageNo,
                    pageSize,
                    ReminderType.NEVER_FOLLOWED_CUSTOMER,
                    "建档或领取后尚未产生跟进记录",
                    CustomerDto::createTime);
        }

        private List<CustomerDto> filterNeverFollowedCustomers(long currentUserId) {
            if (currentUserId <= 0L) {
                return List.of();
            }
            return customerApi.listOwnedCustomersForReminder(currentUserId).stream()
                    .filter(c -> c.contactLastTime() == null)
                    .toList();
        }
    }

    @Component
    @RequiredArgsConstructor
    static final class PoolExpiringCustomerReminderProvider implements ReminderProvider {

        private final CustomerApi customerApi;

        @Override
        public ReminderType reminderType() {
            return ReminderType.POOL_EXPIRING_CUSTOMER;
        }

        @Override
        public long countReminders(long currentUserId) {
            if (currentUserId <= 0L) {
                return 0L;
            }
            return customerApi.listExpiringPoolCustomersForReminder().size();
        }

        @Override
        public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
            if (currentUserId <= 0L) {
                return new ReminderPageDto(0L, List.of());
            }
            List<CustomerDto> matching = customerApi.listExpiringPoolCustomersForReminder();
            return paginateCustomers(
                    matching,
                    pageNo,
                    pageSize,
                    ReminderType.POOL_EXPIRING_CUSTOMER,
                    "即将触发超时自动回收进公海，请及时跟进",
                    c -> c.contactLastTime() != null ? c.contactLastTime() : c.createTime());
        }
    }

    private static ReminderPageDto paginateCustomers(
            List<CustomerDto> customers,
            int pageNo,
            int pageSize,
            ReminderType type,
            String subtitle,
            java.util.function.Function<CustomerDto, Instant> timeExtractor) {
        long total = customers.size();
        if (total == 0L) {
            return new ReminderPageDto(0L, List.of());
        }
        int fromIndex = Math.min(customers.size(), Math.max(0, (pageNo - 1) * pageSize));
        int toIndex = Math.min(customers.size(), fromIndex + pageSize);
        List<ReminderItemDto> items = customers.subList(fromIndex, toIndex).stream()
                .map(c -> new ReminderItemDto(
                        type,
                        BIZ_TYPE_CUSTOMER,
                        c.id(),
                        c.id(),
                        c.name(),
                        subtitle,
                        timeExtractor.apply(c)))
                .toList();
        return new ReminderPageDto(total, items);
    }
}
