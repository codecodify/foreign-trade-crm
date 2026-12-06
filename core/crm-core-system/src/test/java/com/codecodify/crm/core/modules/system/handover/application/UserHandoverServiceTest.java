package com.codecodify.crm.core.modules.system.handover.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.handover.CustomerHandoverStrategy;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverParticipant;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverRequest;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverResult;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import com.codecodify.crm.core.modules.system.handover.application.dto.UserHandoverExecuteCommand;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 员工离职工作一键交接服务单元测试。
 */
class UserHandoverServiceTest {

    private final UserApi userApi = mock(UserApi.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final UserOffboardingHandoverParticipant taskParticipant = mock(UserOffboardingHandoverParticipant.class);
    private final UserOffboardingHandoverParticipant customerParticipant = mock(UserOffboardingHandoverParticipant.class);
    private UserHandoverService service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenAnswer(_ -> new SimpleTransactionStatus());
        when(taskParticipant.bizType()).thenReturn("activity_task");
        when(taskParticipant.displayName()).thenReturn("待处理任务");
        when(customerParticipant.bizType()).thenReturn("customer");
        when(customerParticipant.displayName()).thenReturn("私海客户");
        // 注册顺序故意把 task 放在 customer 前面，验证服务内按确定顺序先交接客户再交接任务
        service = new UserHandoverService(
                userApi,
                currentUserAccessor,
                List.of(taskParticipant, customerParticipant),
                new SystemWriteTransactions(tm));
    }

    @Test
    void executeRejectsSameSourceAndTargetUser() {
        assertThatThrownBy(() -> service.execute(new UserHandoverExecuteCommand(
                20L, 20L, "TRANSFER_TO_USER", true, "离职")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(SystemErrorCodes.USER_HANDOVER_SAME_USER));
    }

    @Test
    void executeRejectsDisablingCurrentLoggedInUser() {
        when(currentUserAccessor.getCurrentUser())
                .thenReturn(Optional.of(new LoginUser(1L, null, Set.of("BOSS"), Set.of(), false)));

        assertThatThrownBy(() -> service.execute(new UserHandoverExecuteCommand(
                1L, 2L, "TRANSFER_TO_USER", true, "自禁用测试")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(SystemErrorCodes.USER_HANDOVER_SELF_DISABLE_FORBIDDEN));
    }

    @Test
    void executeRunsCustomerBeforeTasksAndDisablesSourceUser() {
        when(currentUserAccessor.getCurrentUser())
                .thenReturn(Optional.of(new LoginUser(1L, null, Set.of("BOSS"), Set.of(), false)));
        when(userApi.getUser(20L)).thenReturn(Optional.of(
                new UserDto(20L, "leaving", "张离职", 100L, null, null, 0)));
        when(userApi.getUser(30L)).thenReturn(Optional.of(
                new UserDto(30L, "receiver", "李接手", 200L, null, null, 0)));
        when(customerParticipant.handover(any())).thenReturn(
                new UserOffboardingHandoverResult("customer", "私海客户", 4L));
        when(taskParticipant.handover(any())).thenReturn(
                new UserOffboardingHandoverResult("activity_task", "待处理任务", 2L));

        var result = service.execute(new UserHandoverExecuteCommand(
                20L, 30L, "TRANSFER_TO_USER", true, "员工离职交接"));

        assertThat(result.sourceUserDisabled()).isTrue();
        assertThat(result.totalTransferredCount()).isEqualTo(6L);
        InOrder order = inOrder(customerParticipant, taskParticipant, userApi);
        order.verify(customerParticipant).handover(
                new UserOffboardingHandoverRequest(20L, 30L, 200L, CustomerHandoverStrategy.TRANSFER_TO_USER, "员工离职交接"));
        order.verify(taskParticipant).handover(any());
        order.verify(userApi).disableUser(20L);
        verify(userApi).disableUser(20L);
    }
}
