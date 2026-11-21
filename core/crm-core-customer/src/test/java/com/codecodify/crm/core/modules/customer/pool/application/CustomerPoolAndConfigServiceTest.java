package com.codecodify.crm.core.modules.customer.pool.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolAssignCommand;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolClaimCommand;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolConfigUpdateCommand;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolPutBackCommand;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerClaimLogPort;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerOwnerRecordPort;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerPoolConfigPort;
import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;
import com.codecodify.crm.core.modules.customer.pool.domain.model.OwnerActionType;
import com.codecodify.crm.core.modules.customer.pool.domain.repository.CustomerPoolConfigRepository;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.ContactQueryPort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerLevel;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerStage;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberDto;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CustomerPoolService} 与 {@link CustomerPoolConfigService} 单元测试。
 */
class CustomerPoolAndConfigServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-21T10:00:00Z");

    private final CustomerRepository customerRepository = mock(CustomerRepository.class);
    private final CustomerQueryPort customerQueries = mock(CustomerQueryPort.class);
    private final ContactQueryPort contactQueries = mock(ContactQueryPort.class);
    private final CustomerPoolConfigRepository configRepository = mock(CustomerPoolConfigRepository.class);
    private final CustomerPoolConfigPort configPort = mock(CustomerPoolConfigPort.class);
    private final CustomerOwnerRecordPort ownerRecordPort = mock(CustomerOwnerRecordPort.class);
    private final CustomerClaimLogPort claimLogPort = mock(CustomerClaimLogPort.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private CustomerPoolService poolService;
    private CustomerPoolConfigService configService;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new CustomerWriteTransactions(tm);
        CustomerAuditOperatorResolver operatorResolver = () -> 10L;
        var quotaValidator = new CustomerQuotaValidator(
                configRepository, customerRepository, claimLogPort, currentUserAccessor,
                userApi, deptApi, Optional.empty(), clock);

        poolService = new CustomerPoolService(
                customerRepository, customerQueries, contactQueries, ownerRecordPort, claimLogPort,
                quotaValidator, dataPermissionApi, userApi, operatorResolver, writeTransactions, clock);
        configService = new CustomerPoolConfigService(
                configRepository, configPort, operatorResolver, writeTransactions, clock);

        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(10L, 100L, Set.of("customer:pool:claim"), Set.of("SALES"), false)));
        when(userApi.getUser(10L)).thenReturn(Optional.of(
                new UserDto(10L, "sales1", "Sales One", 100L, null, null, 0)));
        when(deptApi.getDept(100L)).thenReturn(Optional.of(
                new DeptDto(100L, 0L, "Sales Dept", 10L, 0)));
        when(configRepository.lockPolicy()).thenReturn(CustomerPoolPolicy.defaultPolicy());
    }

    @Test
    void claimsPoolCustomerAndAppendsOwnerRecordAndMonthlyLog() {
        Customer poolCustomer = Customer.restore(
                500L, "Nordic Marine AS", "nordicmarine", "https://nordicmarine.no", "nordicmarine.no",
                "NO", CustomerLevel.B, CustomerStage.POTENTIAL, "Exhibition", null,
                null, null, null, 20L, NOW.minus(Duration.ofDays(20)), "手动退回", 0L,
                false, false, null, null, null);
        when(customerRepository.lockById(500L)).thenReturn(Optional.of(poolCustomer));
        when(customerRepository.countActivePrivateByOwner(10L, false)).thenReturn(5L);
        when(claimLogPort.countMonthlyClaims(10L, 202611)).thenReturn(3L);
        when(customerRepository.claimFromPoolConditionally(500L, 10L, 100L, NOW, 10L, NOW)).thenReturn(true);

        poolService.claimCustomer(new PoolClaimCommand(500L));

        verify(ownerRecordPort).appendRecord(500L, OwnerActionType.CLAIM.code(), null, 10L, 10L, "公海领取", NOW);
        verify(claimLogPort).appendClaimLog(500L, 10L, 202611, NOW);
    }

    @Test
    void claimRejectsWhenOriginalOwnerStillInCooldown() {
        Customer poolCustomer = Customer.restore(
                500L, "Nordic Marine AS", "nordicmarine", null, null,
                "NO", CustomerLevel.B, CustomerStage.POTENTIAL, null, null,
                null, null, null, 10L, NOW.minus(Duration.ofDays(5)), "手动退回", 0L,
                false, false, null, null, null);
        when(customerRepository.lockById(500L)).thenReturn(Optional.of(poolCustomer));

        assertThatThrownBy(() -> poolService.claimCustomer(new PoolClaimCommand(500L)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_CLAIM_IN_COOLDOWN.code());
        verify(customerRepository, never()).claimFromPoolConditionally(anyLong(), anyLong(), any(), any(), anyLong(), any());
    }

    @Test
    void supervisorAssignBypassesCooldownAndMonthlyLimit() {
        Customer poolCustomer = Customer.restore(
                500L, "Nordic Marine AS", "nordicmarine", null, null,
                "NO", CustomerLevel.B, CustomerStage.POTENTIAL, null, null,
                null, null, null, 10L, NOW.minus(Duration.ofDays(2)), "手动退回", 0L,
                false, false, null, null, null);
        when(customerRepository.lockById(500L)).thenReturn(Optional.of(poolCustomer));
        when(customerRepository.countActivePrivateByOwner(10L, false)).thenReturn(10L);
        when(customerRepository.claimFromPoolConditionally(500L, 10L, 100L, NOW, 10L, NOW)).thenReturn(true);

        poolService.assignCustomer(new PoolAssignCommand(500L, 10L, "主管指派跟进"));

        verify(ownerRecordPort).appendRecord(500L, OwnerActionType.ASSIGN.code(), null, 10L, 10L, "主管指派跟进", NOW);
        verify(claimLogPort, never()).appendClaimLog(anyLong(), anyLong(), eq(202611), any());
    }

    @Test
    void putBackRejectsLockedCustomerAndClearsMembersOnSuccess() {
        Customer lockedCustomer = Customer.restore(
                600L, "Locked GmbH", "locked", null, null,
                "DE", CustomerLevel.B, CustomerStage.POTENTIAL, null, null,
                10L, 100L, NOW.minus(Duration.ofDays(10)), null, null, null, 0L,
                false, true, null, null, null);
        when(customerRepository.lockById(600L)).thenReturn(Optional.of(lockedCustomer));

        assertThatThrownBy(() -> poolService.putBackToPool(new PoolPutBackCommand(600L, "无法联系")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_LOCKED_CANNOT_PUT_POOL.code());

        Customer unlockedCustomer = Customer.restore(
                601L, "Unlocked GmbH", "unlocked", null, null,
                "DE", CustomerLevel.B, CustomerStage.POTENTIAL, null, null,
                10L, 100L, NOW.minus(Duration.ofDays(10)), null, null, null, 0L,
                false, false, null, null, null);
        when(customerRepository.lockById(601L)).thenReturn(Optional.of(unlockedCustomer));
        when(customerRepository.putBackToPool(any(), eq(10L), eq(NOW))).thenReturn(true);
        when(dataPermissionApi.getMembers("customer", 601L))
                .thenReturn(List.of(new BizMemberDto(99L, 20)));

        poolService.putBackToPool(new PoolPutBackCommand(601L, "客户暂无采购计划"));

        verify(dataPermissionApi).removeMember("customer", 601L, 99L);
        verify(ownerRecordPort).appendRecord(
                601L, OwnerActionType.PUT_BACK.code(), 10L, null, 10L, "客户暂无采购计划", NOW);
    }

    @Test
    void autoRecycleRecyclesExpiredPrivateCustomerWithSystemOperatorZero() {
        Instant expiredOwnerTime = NOW.minus(Duration.ofDays(40)); // B 级 30 天未跟进到期
        CustomerView expiredView = new CustomerView(
                700L, "Expired Corp", null, null, "US", "B", "POTENTIAL",
                null, null, 10L, 100L, expiredOwnerTime, null, null, null, 0L,
                false, false, null, null, null, expiredOwnerTime, null, null);
        Customer expiredDomain = Customer.restore(
                700L, "Expired Corp", "expired", null, null, "US", CustomerLevel.B, CustomerStage.POTENTIAL,
                null, null, 10L, 100L, expiredOwnerTime, null, null, null, 0L,
                false, false, null, null, null);

        when(customerQueries.listRecycleCandidates(any(Integer.class))).thenReturn(List.of(expiredView));
        when(customerRepository.lockById(700L)).thenReturn(Optional.of(expiredDomain));
        when(customerRepository.putBackToPool(any(), eq(0L), eq(NOW))).thenReturn(true);
        when(dataPermissionApi.getMembers("customer", 700L)).thenReturn(List.of());

        int count = poolService.recycleExpiredCustomers(10);

        assertThat(count).isEqualTo(1);
        verify(ownerRecordPort).appendRecord(
                700L, OwnerActionType.AUTO_RECYCLE.code(), 10L, null, 0L, "超时自动回收", NOW);
    }

    @Test
    void updatesPoolConfigPolicy() {
        configService.updateConfig(new PoolConfigUpdateCommand(
                true, 45, 120, "{\"A\":90,\"B\":45,\"C\":20,\"D\":15,\"E\":30}",
                5, 20, 500, true, 30, 80));

        verify(configRepository).savePolicy(any(CustomerPoolPolicy.class), eq(10L), eq(NOW));
    }
}
