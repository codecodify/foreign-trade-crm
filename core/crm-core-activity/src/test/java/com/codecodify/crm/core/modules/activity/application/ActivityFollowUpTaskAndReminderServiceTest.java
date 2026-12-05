package com.codecodify.crm.core.modules.activity.application;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;
import com.codecodify.crm.core.modules.activity.api.ReminderProvider;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderItemDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderPageDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderType;
import com.codecodify.crm.core.modules.activity.followup.application.FollowUpApplicationService;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpCreateCommand;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPlanStatisticsView;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpUpdateCommand;
import com.codecodify.crm.core.modules.activity.followup.application.port.FollowUpQueryPort;
import com.codecodify.crm.core.modules.activity.followup.application.port.FollowUpTaskCreationPort;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUp;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpBizType;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpTarget;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpWay;
import com.codecodify.crm.core.modules.activity.followup.domain.repository.FollowUpRepository;
import com.codecodify.crm.core.modules.activity.reminder.application.ReminderApplicationService;
import com.codecodify.crm.core.modules.activity.reminder.application.dto.ReminderSummaryView;
import com.codecodify.crm.core.modules.activity.support.audit.ActivityAuditOperatorResolver;
import com.codecodify.crm.core.modules.activity.support.transaction.ActivityWriteTransactions;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.DataScopeDto;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.lang.reflect.Constructor;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FollowUpApplicationService} 与 {@link ReminderApplicationService} 单元测试。
 */
class ActivityFollowUpTaskAndReminderServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-22T10:00:00Z");

    private final FollowUpRepository followUpRepository = mock(FollowUpRepository.class);
    private final FollowUpQueryPort followUpQueries = mock(FollowUpQueryPort.class);
    private final FollowUpTaskCreationPort taskCreationPort = mock(FollowUpTaskCreationPort.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final ContactApi contactApi = mock(ContactApi.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final UserApi userApi = mock(UserApi.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private FollowUpApplicationService followUpService;

    @BeforeEach
    void setUp() throws Exception {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new ActivityWriteTransactions(tm);
        ActivityAuditOperatorResolver operatorResolver = () -> 10L;

        Class<?> authorizerClass = Class.forName(
                "com.codecodify.crm.core.modules.activity.followup.application.FollowUpTargetAuthorizer");
        Constructor<?> authorizerCtor = authorizerClass.getDeclaredConstructor(
                CustomerApi.class, ContactApi.class, DataPermissionApi.class,
                PermissionChecker.class, CurrentUserAccessor.class);
        authorizerCtor.setAccessible(true);
        Object authorizer = authorizerCtor.newInstance(
                customerApi, contactApi, dataPermissionApi, permissionChecker, currentUserAccessor);

        Constructor<FollowUpApplicationService> serviceCtor =
                (Constructor<FollowUpApplicationService>) FollowUpApplicationService.class.getDeclaredConstructors()[0];
        serviceCtor.setAccessible(true);
        followUpService = serviceCtor.newInstance(
                followUpRepository, followUpQueries, Optional.of(taskCreationPort), List.of(), authorizer,
                customerApi, contactApi, userApi, dataPermissionApi, operatorResolver, writeTransactions, clock);

        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(10L, 100L, Set.of("activity:follow-up:create"), Set.of("SALES"), false)));
    }

    @Test
    void createFollowUpAdvancesCustomerTimesAndSpawnsNextTask() {
        Instant nextContact = NOW.plus(Duration.ofDays(3));
        CustomerDto privateCustomer = new CustomerDto(
                500L, "Rhine Industrial GmbH", "https://rhine.de", "rhine.de",
                "DE", "B", "INQUIRY", "EXHIBITION", "VIP", 10L, 100L,
                false, false, null, null, null, NOW.minus(Duration.ofDays(10)));
        when(customerApi.lockCustomer(500L)).thenReturn(Optional.of(privateCustomer));
        when(followUpRepository.create(any(), eq(10L), eq(NOW))).thenReturn(9001L);

        long id = followUpService.createFollowUp(new FollowUpCreateCommand(
                "customer", 500L, 500L, 600L, "WHATSAPP",
                "与采购总监确认样品参数，约定三天后回访",
                NOW, nextContact, true, null));

        assertThat(id).isEqualTo(9001L);
        // 新增跟进先锁客户行、再写跟进记录；不走不带锁的客户查询
        InOrder lockOrder = inOrder(customerApi, followUpRepository);
        lockOrder.verify(customerApi).lockCustomer(500L);
        lockOrder.verify(followUpRepository).create(any(), eq(10L), eq(NOW));
        verify(customerApi, never()).getCustomer(anyLong());
        verify(contactApi).validateContactBelongsToCustomer(600L, 500L);
        verify(customerApi).recordCustomerFollowUp(500L, NOW, nextContact);
        verify(taskCreationPort).createNextFollowUpTask(
                eq(9001L), eq("customer"), eq(500L), eq(500L), eq(600L),
                eq("跟进客户：Rhine Industrial GmbH"),
                eq("与采购总监确认样品参数，约定三天后回访"),
                eq(nextContact), eq(10L), eq(100L));
    }

    @Test
    void createFollowUpRejectsPoolCustomerAndUpdateRejectsNonAuthorCollaborator() {
        CustomerDto poolCustomer = new CustomerDto(
                501L, "Pool Customer Co", null, null,
                "US", "C", "POTENTIAL", null, null, null, null,
                false, false, null, null, null, NOW.minus(Duration.ofDays(20)));
        when(customerApi.lockCustomer(501L)).thenReturn(Optional.of(poolCustomer));

        assertThatThrownBy(() -> followUpService.createFollowUp(new FollowUpCreateCommand(
                "customer", 501L, 501L, null, "EMAIL", "公海客户尝试写跟进",
                NOW, null, false, null)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ActivityErrorCodes.FOLLOW_UP_CUSTOMER_IN_POOL_READ_ONLY.code());

        // 他人（userId = 20L）撰写的跟进记录，当前登录人（userId = 10L）非作者且非上级主管时拒绝修改
        FollowUp otherUsersFollowUp = FollowUp.restore(
                8001L,
                new FollowUpTarget(FollowUpBizType.CUSTOMER, 500L, 500L, null),
                FollowUpWay.EMAIL,
                "原始跟进内容",
                NOW.minus(Duration.ofHours(2)),
                null,
                20L,
                200L);
        when(followUpRepository.lockById(8001L)).thenReturn(Optional.of(otherUsersFollowUp));
        doThrow(new AccessDeniedException("非上级主管"))
                .when(dataPermissionApi)
                .checkWritePermission(
                        new ResourcePermissionContext("follow_up_owner_scope", 8001L, 20L, 200L),
                        "activity:follow-up:update");

        assertThatThrownBy(() -> followUpService.updateFollowUp(new FollowUpUpdateCommand(
                8001L,
                FieldChange.absent(),
                FieldChange.of("企图篡改他人跟进"),
                FieldChange.absent(),
                FieldChange.absent())))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ActivityErrorCodes.FOLLOW_UP_MODIFY_FORBIDDEN.code());
    }

    @Test
    void reminderServiceAggregatesProvidersAndRejectsDuplicateTypeRegistration() {
        ReminderProvider p1 = new StubReminderProvider(ReminderType.TODAY_TASK, 3L);
        ReminderProvider p2 = new StubReminderProvider(ReminderType.OVERDUE_TASK, 2L);
        ReminderApplicationService reminderService = new ReminderApplicationService(
                List.of(p1, p2), currentUserAccessor);

        ReminderSummaryView summary = reminderService.getSummary();
        assertThat(summary.totalCount()).isEqualTo(5L);
        assertThat(summary.countsByType()).containsEntry("TODAY_TASK", 3L)
                .containsEntry("OVERDUE_TASK", 2L);

        assertThatThrownBy(() -> new ReminderApplicationService(
                List.of(p1, new StubReminderProvider(ReminderType.TODAY_TASK, 1L)),
                currentUserAccessor))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void followUpStatisticsPassTheResolvedDataScopeToTheQuery() {
        Instant start = Instant.parse("2026-11-01T00:00:00Z");
        Instant end = Instant.parse("2026-12-01T00:00:00Z");
        // 业务主管：只统计本人、或记录人当时所属部门在数据范围内的跟进计划
        when(dataPermissionApi.resolveDataScope("activity:follow-up:query"))
                .thenReturn(new DataScopeDto(true, false, Set.of(100L, 101L), 10L));
        when(followUpQueries.getPlanStatistics(start, end, 10L, Set.of(100L, 101L)))
                .thenReturn(new FollowUpPlanStatisticsView(12L, 9L));

        assertThat(followUpService.getFollowUpStatisticsRaw(start, end))
                .isEqualTo(new FollowUpPlanStatisticsView(12L, 9L));
    }

    @Test
    void followUpStatisticsSkipOwnerFilterForAllAccessAndRejectMissingPermission() {
        Instant start = Instant.parse("2026-11-01T00:00:00Z");
        Instant end = Instant.parse("2026-12-01T00:00:00Z");
        // 老板：全部数据范围，不再按记录人过滤
        when(dataPermissionApi.resolveDataScope("activity:follow-up:query"))
                .thenReturn(new DataScopeDto(true, true, Set.of(), 1L));
        when(followUpQueries.getPlanStatistics(start, end, 1L, null))
                .thenReturn(new FollowUpPlanStatisticsView(3L, 3L));
        assertThat(followUpService.getFollowUpStatisticsRaw(start, end))
                .isEqualTo(new FollowUpPlanStatisticsView(3L, 3L));

        // 缺少跟进查询权限：直接拒绝，不发起统计
        clearInvocations(followUpQueries);
        when(dataPermissionApi.resolveDataScope("activity:follow-up:query"))
                .thenReturn(new DataScopeDto(false, false, Set.of(), 10L));
        assertThatThrownBy(() -> followUpService.getFollowUpStatisticsRaw(start, end))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(followUpQueries);

        // 统计区间无效
        assertThatThrownBy(() -> followUpService.getFollowUpStatisticsRaw(end, start))
                .isInstanceOf(InvalidParameterException.class);
    }

    private record StubReminderProvider(ReminderType reminderType, long count) implements ReminderProvider {

        @Override
        public long countReminders(long currentUserId) {
            return count;
        }

        @Override
        public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
            return new ReminderPageDto(count, List.of(
                    new ReminderItemDto(reminderType, "activity_task", 1L, 100L, "测试提醒", "说明", NOW)));
        }
    }
}
