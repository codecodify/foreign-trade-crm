package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCreateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerUpdateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.ContactQueryPort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Contact;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerLevel;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerStage;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.ContactRepository;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberDto;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客户应用服务单元测试：建档与首联系人、负责人状态校验、删除约束与脱敏 CSV 导出。
 */
class CustomerApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-21T09:00:00Z");

    private final CustomerRepository customerRepository = mock(CustomerRepository.class);
    private final CustomerQueryPort customerQueries = mock(CustomerQueryPort.class);
    private final ContactRepository contactRepository = mock(ContactRepository.class);
    private final ContactQueryPort contactQueries = mock(ContactQueryPort.class);
    private final CustomerReferenceDeleteGuard deleteGuard = mock(CustomerReferenceDeleteGuard.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final SensitiveFormatter sensitiveFormatter = mock(SensitiveFormatter.class);
    private final CustomerAuditOperatorResolver operatorResolver = () -> 10L;
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private CustomerApplicationService service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenAnswer(_ -> new SimpleTransactionStatus());
        var validator = new CustomerProfileValidator(Validation.buildDefaultValidatorFactory().getValidator());
        var accessAuthorizer = new CustomerAccessAuthorizer(
                customerRepository, userApi, deptApi, permissionChecker, dataPermissionApi, operatorResolver);
        var csvExporter = new CustomerCsvExporter(sensitiveFormatter);
        service = new CustomerApplicationService(
                customerRepository, customerQueries, contactRepository, contactQueries,
                List.of(deleteGuard), Optional.empty(), Optional.empty(), currentUserAccessor, dataPermissionApi,
                operatorResolver, validator, accessAuthorizer, csvExporter, new CustomerCsvImporter(),
                new CustomerWriteTransactions(tm), clock);
    }

    @Test
    void createCustomerWithInitialContactSetsPrimaryContactAndResolvesOwnerDept() {
        when(userApi.getUser(10L)).thenReturn(Optional.of(
                new UserDto(10L, "sales1", "张业务", 100L, "s1@crm.com", "13800000000", 0)));
        when(deptApi.getDept(100L)).thenReturn(Optional.of(
                new DeptDto(100L, 0L, "外贸一部", 10L, 0)));
        when(customerRepository.create(any(), eq(10L), eq(NOW))).thenReturn(5001L);
        when(contactRepository.create(any(), eq(10L), eq(NOW))).thenReturn(6001L);

        long id = service.createCustomer(new CustomerCreateCommand(
                "Acme Tools GmbH", "https://www.acme.de", "DE", "B", "INQUIRY",
                "EXHIBITION", "VIP, Germany", null, null, "展会客户",
                new CustomerCreateCommand.InitialContact(
                        "Hans", "Buyer", "hans@acme.de", "+49 123456", "+49 123456", "首联系人")));

        assertThat(id).isEqualTo(5001L);
        ArgumentCaptor<Customer> customerCaptor = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).create(customerCaptor.capture(), eq(10L), eq(NOW));
        assertThat(customerCaptor.getValue().ownerUserId()).isEqualTo(10L);
        assertThat(customerCaptor.getValue().deptId()).isEqualTo(100L);
        assertThat(customerCaptor.getValue().domain()).isEqualTo("acme.de");

        ArgumentCaptor<Contact> contactCaptor = ArgumentCaptor.forClass(Contact.class);
        verify(contactRepository).create(contactCaptor.capture(), eq(10L), eq(NOW));
        assertThat(contactCaptor.getValue().customerId()).isEqualTo(5001L);
        assertThat(contactCaptor.getValue().primaryContact()).isTrue();
        assertThat(contactCaptor.getValue().emailDomain()).isEqualTo("acme.de");
    }

    @Test
    void createCustomerRejectsDisabledOwnerOrMaskedInitialContact() {
        when(userApi.getUser(10L)).thenReturn(Optional.of(
                new UserDto(10L, "disabled", "停用员工", 100L, null, null, 1)));

        assertThatThrownBy(() -> service.createCustomer(new CustomerCreateCommand(
                "Acme Ltd", null, null, null, null, null, null, 10L, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID);

        assertThatThrownBy(() -> service.createCustomer(new CustomerCreateCommand(
                "Acme Ltd", null, null, null, null, null, null, 10L, null, null,
                new CustomerCreateCommand.InitialContact(
                        "Hans", null, "h***@acme.de", null, null, null))))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CONTACT_MASKED_VALUE_REJECTED);
    }

    @Test
    void deleteCustomerEnforcesContactsAndBizReferenceGuardsAndCleansMembers() {
        Customer customer = Customer.restore(
                5001L, "Acme", "acme", null, null, "US",
                CustomerLevel.C, CustomerStage.POTENTIAL, null, null,
                10L, 100L, NOW, null, null, null, 0L, false, false, null, null, null);
        when(customerRepository.lockById(5001L)).thenReturn(Optional.of(customer));

        when(contactRepository.existsActiveByCustomerIdForUpdate(5001L)).thenReturn(true);
        assertThatThrownBy(() -> service.deleteCustomer(5001L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_HAS_CONTACTS);

        when(contactRepository.existsActiveByCustomerIdForUpdate(5001L)).thenReturn(false);
        when(deleteGuard.hasActiveReferenceForUpdate(5001L)).thenReturn(true);
        assertThatThrownBy(() -> service.deleteCustomer(5001L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_REFERENCED_BY_BIZ);

        when(deleteGuard.hasActiveReferenceForUpdate(5001L)).thenReturn(false);
        when(customerRepository.delete(5001L, 10L, NOW)).thenReturn(true);
        when(dataPermissionApi.getMembers("customer", 5001L))
                .thenReturn(List.of(new BizMemberDto(20L, 10)));

        service.deleteCustomer(5001L);
        verify(dataPermissionApi).removeMember("customer", 5001L, 20L);
    }

    @Test
    void exportCustomersCsvAlwaysMasksPrimaryContactSensitiveColumns() {
        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(10L, 100L, Set.of("customer:customer:export"), Set.of("SALES_MANAGER"), false)));
        CustomerView customer = new CustomerView(
                5001L, "Acme, \"Global\" Ltd.", "https://acme.de", "acme.de", "DE",
                "B", "INQUIRY", "WEBSITE", "VIP,DE", 10L, 100L, NOW,
                null, null, null, 0L, false, false, null, null, "备注", NOW, null, null);
        ContactView primary = new ContactView(
                6001L, 5001L, "Hans", "Buyer", "hans@acme.de", "13812345678", "+49 1701234567",
                true, null, NOW);
        when(customerQueries.listCustomersForExport(any(), eq(10L), eq(2000)))
                .thenReturn(List.of(customer));
        when(contactQueries.findPrimariesByCustomerIds(List.of(5001L)))
                .thenReturn(Map.of(5001L, primary));
        when(sensitiveFormatter.format(SensitiveType.EMAIL, "hans@acme.de", MaskingMode.ALWAYS_MASKED, "customer:contact:plain"))
                .thenReturn("h***@acme.de");
        when(sensitiveFormatter.format(SensitiveType.MOBILE, "13812345678", MaskingMode.ALWAYS_MASKED, "customer:contact:plain"))
                .thenReturn("138****5678");
        when(sensitiveFormatter.format(SensitiveType.WHATSAPP, "+49 1701234567", MaskingMode.ALWAYS_MASKED, "customer:contact:plain"))
                .thenReturn("+49 170****4567");

        String csv = service.exportCustomersCsv(CustomerPageQuery.defaultQuery());
        assertThat(csv).contains("客户ID,客户名称,网站,国家/地区,客户等级,客户阶段,客户来源,标签,负责人ID,是否成交,主联系人,主联系人邮箱,主联系人电话,主联系人WhatsApp");
        assertThat(csv).contains("5001,\"Acme, \"\"Global\"\" Ltd.\",https://acme.de,DE,B,INQUIRY,WEBSITE,\"VIP,DE\",10,false,Hans,h***@acme.de,138****5678,+49 170****4567");
        assertThat(csv).doesNotContain("hans@acme.de", "13812345678", "1701234567");
    }

    @Test
    void updateCustomerRejectsPoolCustomerAsReadOnly() {
        Customer poolCustomer = Customer.restore(
                5002L, "Pool Co", "pool", null, null, "US",
                CustomerLevel.C, CustomerStage.POTENTIAL, null, null,
                null, null, null, 10L, NOW, "退回公海", 0L, false, false, null, null, null);
        when(customerRepository.lockById(5002L)).thenReturn(Optional.of(poolCustomer));

        CustomerUpdateCommand cmd = new CustomerUpdateCommand(
                5002L, FieldChange.of("New Name"), FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent());

        assertThatThrownBy(() -> service.updateCustomer(cmd))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_IN_POOL_READ_ONLY);
    }
}
