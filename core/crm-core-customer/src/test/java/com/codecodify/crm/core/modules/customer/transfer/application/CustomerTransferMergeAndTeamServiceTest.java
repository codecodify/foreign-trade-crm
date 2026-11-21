package com.codecodify.crm.core.modules.customer.transfer.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerOwnerRecordPort;
import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;
import com.codecodify.crm.core.modules.customer.pool.domain.model.OwnerActionType;
import com.codecodify.crm.core.modules.customer.pool.domain.repository.CustomerPoolConfigRepository;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerLevel;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerStage;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.ContactRepository;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.CustomerMergeCommand;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.CustomerTransferCommand;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.OldOwnerPermissionStrategy;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.TeamMemberAddCommand;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberAddCommand;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberDto;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CustomerTeamService}、{@link CustomerTransferService} 与 {@link CustomerMergeService} 单元测试：
 * 覆盖协作成员越权拦截、转移时原负责人三种权限策略转换、合并时主从创建时间顺序与字段补齐规则、以及跨模块扩展点回调。
 */
class CustomerTransferMergeAndTeamServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-21T12:00:00Z");

    private final CustomerRepository customerRepository = mock(CustomerRepository.class);
    private final ContactRepository contactRepository = mock(ContactRepository.class);
    private final CustomerQueryPort customerQueries = mock(CustomerQueryPort.class);
    private final CustomerPoolConfigRepository poolConfigRepository = mock(CustomerPoolConfigRepository.class);
    private final CustomerOwnerRecordPort ownerRecordPort = mock(CustomerOwnerRecordPort.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final CustomerHandoverParticipant opportunityParticipant = mock(CustomerHandoverParticipant.class);
    private final CustomerHandoverParticipant orderParticipant = mock(CustomerHandoverParticipant.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private CustomerTeamService teamService;
    private CustomerTransferService transferService;
    private CustomerMergeService mergeService;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new CustomerWriteTransactions(tm);
        CustomerAuditOperatorResolver operatorResolver = () -> 10L;

        var authorizer = new CustomerOwnershipAuthorizer(
                poolConfigRepository, customerRepository, dataPermissionApi, userApi, deptApi);
        when(poolConfigRepository.lockPolicy()).thenReturn(CustomerPoolPolicy.defaultPolicy());

        when(opportunityParticipant.bizType()).thenReturn("opportunity");
        when(orderParticipant.bizType()).thenReturn("order");
        List<CustomerHandoverParticipant> participants = List.of(opportunityParticipant, orderParticipant);

        teamService = new CustomerTeamService(
                customerRepository, customerQueries, authorizer, dataPermissionApi, userApi, deptApi, writeTransactions);
        transferService = new CustomerTransferService(
                customerRepository, ownerRecordPort, authorizer, dataPermissionApi,
                participants, operatorResolver, writeTransactions, clock);
        mergeService = new CustomerMergeService(
                customerRepository, contactRepository, ownerRecordPort, authorizer, dataPermissionApi,
                participants, operatorResolver, writeTransactions, clock);

        when(userApi.getUser(20L)).thenReturn(Optional.of(
                new UserDto(20L, "sales2", "Sales Two", 200L, null, null, 0)));
        when(userApi.getUser(30L)).thenReturn(Optional.of(
                new UserDto(30L, "sales3", "Sales Three", 200L, null, null, 0)));
        when(deptApi.getDept(200L)).thenReturn(Optional.of(
                new DeptDto(200L, 100L, "Sales Dept Two", 20L, 0)));
    }

    @Test
    void teamServiceRejectsOwnerAsMemberAndBlocksCollaboratorFromManagingTeam() {
        Customer customer = Customer.restore(
                1001L, "Alpha Tools GmbH", "alpha tools", null, null,
                "DE", CustomerLevel.B, CustomerStage.INQUIRY, null, null,
                10L, 100L, NOW.minus(Duration.ofDays(5)), null, null, null, 0L,
                false, false, null, null, null);
        when(customerRepository.lockById(1001L)).thenReturn(Optional.of(customer));
        when(userApi.getUser(10L)).thenReturn(Optional.of(
                new UserDto(10L, "sales1", "Sales One", 100L, null, null, 0)));

        // 1. 不能把当前负责人自己添加为协作成员
        assertThatThrownBy(() -> teamService.addTeamMember(new TeamMemberAddCommand(1001L, 10L, 10)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_OWNER_CANNOT_BE_MEMBER.code());

        // 2. 若当前操作人仅是读写协作成员（getMyPermissionLevel = 10），不具备负责人/上级数据范围，禁止反客为主添加其他成员
        when(dataPermissionApi.getMyPermissionLevel(
                new ResourcePermissionContext("customer", 1001L, 10L, 100L)))
                .thenReturn(10);
        doThrow(new AccessDeniedException("非部门主管"))
                .when(dataPermissionApi)
                .checkWritePermission(
                        new ResourcePermissionContext("customer_owner_scope", 1001L, 10L, 100L),
                        "customer:customer:update");

        assertThatThrownBy(() -> teamService.addTeamMember(new TeamMemberAddCommand(1001L, 20L, 20)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_OWNER_ONLY_OPERATION.code());
    }

    @Test
    void transferAppliesAllThreeOldOwnerPermissionStrategiesAndNotifiesSelectedParticipants() {
        Customer custRemove = Customer.restore(
                2001L, "Remove Strategy Co", "remove strategy", null, null,
                "US", CustomerLevel.B, CustomerStage.POTENTIAL, null, null,
                10L, 100L, NOW.minus(Duration.ofDays(10)), null, null, null, 0L,
                false, true, null, null, null);
        Customer custReadOnly = Customer.restore(
                2002L, "ReadOnly Strategy Co", "readonly strategy", null, null,
                "US", CustomerLevel.B, CustomerStage.POTENTIAL, null, null,
                10L, 100L, NOW.minus(Duration.ofDays(10)), null, null, null, 0L,
                false, false, null, null, null);
        Customer custReadWrite = Customer.restore(
                2003L, "ReadWrite Strategy Co", "readwrite strategy", null, null,
                "US", CustomerLevel.B, CustomerStage.POTENTIAL, null, null,
                10L, 100L, NOW.minus(Duration.ofDays(10)), null, null, null, 0L,
                false, false, null, null, null);

        when(customerRepository.lockById(2001L)).thenReturn(Optional.of(custRemove));
        when(customerRepository.lockById(2002L)).thenReturn(Optional.of(custReadOnly));
        when(customerRepository.lockById(2003L)).thenReturn(Optional.of(custReadWrite));
        when(customerRepository.countActivePrivateByOwner(20L, false)).thenReturn(10L);
        when(customerRepository.transferOwner(any(), eq(10L), eq(NOW))).thenReturn(true);

        // 1. REMOVE 策略 + 仅勾选 opportunity 同步
        transferService.transferCustomers(new CustomerTransferCommand(
                List.of(2001L), 20L, OldOwnerPermissionStrategy.REMOVE, Set.of("opportunity"), "工作交接"));

        assertThat(custRemove.ownerUserId()).isEqualTo(20L);
        assertThat(custRemove.deptId()).isEqualTo(200L);
        assertThat(custRemove.lockStatus()).isFalse();
        verify(dataPermissionApi).removeMember("customer", 2001L, 20L);
        verify(dataPermissionApi).removeMember("customer", 2001L, 10L);
        verify(ownerRecordPort).appendRecord(2001L, OwnerActionType.TRANSFER.code(), 10L, 20L, 10L, "工作交接", NOW);
        verify(opportunityParticipant).onCustomerTransferred(2001L, 10L, 20L, 200L);
        verify(orderParticipant, never()).onCustomerTransferred(eq(2001L), any(), eq(20L), any());

        // 2. READ_ONLY 策略（原负责人转 20 只读协作成员）
        transferService.transferCustomers(new CustomerTransferCommand(
                List.of(2002L), 20L, OldOwnerPermissionStrategy.READ_ONLY, Set.of(), null));
        verify(dataPermissionApi).addMember(new BizMemberAddCommand("customer", 2002L, 10L, 20));

        // 3. READ_WRITE 策略（原负责人转 10 读写协作成员）
        transferService.transferCustomers(new CustomerTransferCommand(
                List.of(2003L), 20L, OldOwnerPermissionStrategy.READ_WRITE, Set.of(), null));
        verify(dataPermissionApi).addMember(new BizMemberAddCommand("customer", 2003L, 10L, 10));
    }

    @Test
    void mergeEnforcesTargetOlderRuleComplementsFieldsMigratesContactsMembersAndCallbacks() {
        Instant olderTime = NOW.minus(Duration.ofDays(30));
        Instant newerTime = NOW.minus(Duration.ofDays(10));
        Instant latestFollowTime = NOW.minus(Duration.ofDays(2));

        Customer olderTarget = Customer.restore(
                3001L, "Target Main GmbH", "target main", null, null,
                null, CustomerLevel.C, CustomerStage.INQUIRY, null, "VIP,德国",
                10L, 100L, olderTime, null, null, null, 0L,
                false, false, olderTime, null, null).withCreateTime(olderTime);

        Customer newerSource = Customer.restore(
                3002L, "Target Main Branch", "target main branch",
                "https://www.target-main.de", "target-main.de",
                "DE", CustomerLevel.A, CustomerStage.DEAL, "EXHIBITION", "德国,光伏",
                20L, 200L, newerTime, null, null, null, 0L,
                true, false, latestFollowTime, null, "源客户重要备注").withCreateTime(newerTime);

        when(customerRepository.lockById(3001L)).thenReturn(Optional.of(olderTarget));
        when(customerRepository.lockById(3002L)).thenReturn(Optional.of(newerSource));
        when(customerRepository.updateMergedTarget(any(), eq(10L), eq(NOW))).thenReturn(true);
        when(customerRepository.delete(3002L, 10L, NOW)).thenReturn(true);
        when(contactRepository.existsActiveByCustomerIdForUpdate(3001L)).thenReturn(true);

        // 若反向把较早的 3001 合并到较晚的 3002，立即被 CUSTOMER_MERGE_TARGET_MUST_BE_OLDER 拒绝
        assertThatThrownBy(() -> mergeService.mergeCustomers(new CustomerMergeCommand(3001L, 3002L, "反向合并")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_MERGE_TARGET_MUST_BE_OLDER.code());

        // 准备协作成员：员工 30 在主客户是只读(20)，在源客户是读写(10)，合并后应升级为读写(10)
        when(dataPermissionApi.getMembers("customer", 3001L))
                .thenReturn(List.of(new BizMemberDto(30L, 20)));
        when(dataPermissionApi.getMembers("customer", 3002L))
                .thenReturn(List.of(new BizMemberDto(30L, 10), new BizMemberDto(10L, 10)));

        // 正向合并：将较晚的 3002 合并入较早的 3001
        mergeService.mergeCustomers(new CustomerMergeCommand(3002L, 3001L, "合并重复建档客户"));

        // 校验主客户空白字段补齐、标签去重并集、等级取高(A)、成交状态与最近跟进时刻汇总
        assertThat(olderTarget.website()).isEqualTo("https://www.target-main.de");
        assertThat(olderTarget.domain()).isEqualTo("target-main.de");
        assertThat(olderTarget.countryCode()).isEqualTo("DE");
        assertThat(olderTarget.source()).isEqualTo("EXHIBITION");
        assertThat(olderTarget.remark()).isEqualTo("源客户重要备注");
        assertThat(olderTarget.tags()).isEqualTo("VIP,德国,光伏");
        assertThat(olderTarget.level()).isEqualTo(CustomerLevel.A);
        assertThat(olderTarget.dealStatus()).isTrue();
        assertThat(olderTarget.contactLastTime()).isEqualTo(latestFollowTime);

        // 校验联系人迁移、协作成员权限取高并清理源客户成员、下游扩展点回调、源客户逻辑删除与合并流水
        verify(contactRepository).migrateContactsToTargetCustomer(3002L, 3001L, true, 10L, NOW);
        verify(dataPermissionApi).addMember(new BizMemberAddCommand("customer", 3001L, 30L, 10));
        verify(dataPermissionApi).removeMember("customer", 3002L, 30L);
        verify(dataPermissionApi).removeMember("customer", 3002L, 10L);
        verify(opportunityParticipant).onCustomerMerged(3002L, 3001L, 10L, 100L);
        verify(orderParticipant).onCustomerMerged(3002L, 3001L, 10L, 100L);
        verify(customerRepository).delete(3002L, 10L, NOW);
        verify(ownerRecordPort).appendRecord(
                3001L, OwnerActionType.MERGE.code(), 20L, 10L, 10L, "合并重复建档客户", NOW);
    }
}
