package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactCreateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactUpdateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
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
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客户联系人应用服务单元测试：主联系人唯一性、自动递补及防遮罩回写校验。
 */
class ContactApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-21T10:00:00Z");

    private final CustomerRepository customerRepository = mock(CustomerRepository.class);
    private final CustomerQueryPort customerQueries = mock(CustomerQueryPort.class);
    private final ContactRepository contactRepository = mock(ContactRepository.class);
    private final ContactQueryPort contactQueries = mock(ContactQueryPort.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final CustomerAuditOperatorResolver operatorResolver = () -> 10L;
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private ContactApplicationService service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenAnswer(_ -> new SimpleTransactionStatus());
        var validator = new CustomerProfileValidator(Validation.buildDefaultValidatorFactory().getValidator());
        var accessAuthorizer = new CustomerAccessAuthorizer(
                customerRepository, userApi, deptApi, permissionChecker, dataPermissionApi, operatorResolver);
        service = new ContactApplicationService(
                accessAuthorizer, customerQueries, contactRepository, contactQueries,
                Optional.empty(), operatorResolver, validator, new CustomerWriteTransactions(tm), clock);

        Customer privateCustomer = Customer.restore(
                1001L, "Acme", "acme", null, null, "DE",
                CustomerLevel.C, CustomerStage.POTENTIAL, null, null,
                10L, 100L, NOW, null, null, null, 0L, false, false, null, null, null);
        when(customerRepository.lockById(1001L)).thenReturn(Optional.of(privateCustomer));
    }

    @Test
    void firstContactOfCustomerIsAutomaticallyMarkedAsPrimary() {
        when(contactRepository.lockActiveByCustomerId(1001L)).thenReturn(List.of());
        when(contactRepository.create(any(), eq(10L), eq(NOW))).thenReturn(2001L);

        long id = service.createContact(new ContactCreateCommand(
                1001L, "First Contact", "CEO", "ceo@acme.de", "13800138000", null, false, null));

        assertThat(id).isEqualTo(2001L);
        ArgumentCaptor<Contact> captor = ArgumentCaptor.forClass(Contact.class);
        verify(contactRepository).create(captor.capture(), eq(10L), eq(NOW));
        assertThat(captor.getValue().primaryContact()).isTrue();
    }

    @Test
    void creatingSecondContactWithPrimaryTrueDemotesExistingPrimary() {
        Contact existingPrimary = Contact.restore(
                2001L, 1001L, "First", null, null, null, null, null, null, null, null, true, null);
        when(contactRepository.lockActiveByCustomerId(1001L)).thenReturn(List.of(existingPrimary));
        when(contactRepository.create(any(), eq(10L), eq(NOW))).thenReturn(2002L);

        service.createContact(new ContactCreateCommand(
                1001L, "Second", null, null, null, null, true, null));

        assertThat(existingPrimary.primaryContact()).isFalse();
        verify(contactRepository).update(existingPrimary, 10L, NOW);
    }

    @Test
    void deletingPrimaryContactPromotesEarliestRemainingContact() {
        ContactView primaryView = new ContactView(
                2001L, 1001L, "First", null, null, null, null, true, null, NOW);
        Contact primaryDomain = Contact.restore(
                2001L, 1001L, "First", null, null, null, null, null, null, null, null, true, null);
        Contact secondDomain = Contact.restore(
                2002L, 1001L, "Second", null, null, null, null, null, null, null, null, false, null);
        Contact thirdDomain = Contact.restore(
                2003L, 1001L, "Third", null, null, null, null, null, null, null, null, false, null);

        when(contactQueries.getContact(2001L)).thenReturn(Optional.of(primaryView));
        when(contactRepository.lockById(2001L)).thenReturn(Optional.of(primaryDomain));
        when(contactRepository.delete(2001L, 10L, NOW)).thenReturn(true);
        when(contactRepository.lockActiveByCustomerId(1001L)).thenReturn(List.of(secondDomain, thirdDomain));

        service.deleteContact(2001L);

        assertThat(secondDomain.primaryContact()).isTrue();
        assertThat(thirdDomain.primaryContact()).isFalse();
        verify(contactRepository).update(secondDomain, 10L, NOW);
    }

    @Test
    void setPrimaryContactSwitchesPrimaryAndRejectsCustomerMismatch() {
        ContactView secondView = new ContactView(
                2002L, 1001L, "Second", null, null, null, null, false, null, NOW);
        Contact firstDomain = Contact.restore(
                2001L, 1001L, "First", null, null, null, null, null, null, null, null, true, null);
        Contact secondDomain = Contact.restore(
                2002L, 1001L, "Second", null, null, null, null, null, null, null, null, false, null);

        when(contactQueries.getContact(2002L)).thenReturn(Optional.of(secondView));
        when(contactRepository.lockActiveByCustomerId(1001L)).thenReturn(List.of(firstDomain, secondDomain));

        assertThatThrownBy(() -> service.setPrimaryContact(2002L, 9999L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CONTACT_CUSTOMER_MISMATCH);

        service.setPrimaryContact(2002L, 1001L);
        assertThat(firstDomain.primaryContact()).isFalse();
        assertThat(secondDomain.primaryContact()).isTrue();
        verify(contactRepository).update(firstDomain, 10L, NOW);
        verify(contactRepository).update(secondDomain, 10L, NOW);
    }

    @Test
    void createAndUpdateRejectMaskedAsteriskInEmailMobileAndWhatsapp() {
        for (ContactCreateCommand badCreate : List.of(
                new ContactCreateCommand(1001L, "A", null, "c***@abc.com", null, null, false, null),
                new ContactCreateCommand(1001L, "A", null, null, "138****5678", null, false, null),
                new ContactCreateCommand(1001L, "A", null, null, null, "+86 138****5678", false, null))) {
            assertThatThrownBy(() -> service.createContact(badCreate))
                    .isInstanceOf(BusinessException.class)
                    .extracting(ex -> ((BusinessException) ex).getErrorCode())
                    .isEqualTo(CustomerErrorCodes.CONTACT_MASKED_VALUE_REJECTED);
        }

        for (ContactUpdateCommand badUpdate : List.of(
                new ContactUpdateCommand(2001L, FieldChange.absent(), FieldChange.absent(),
                        FieldChange.of("c***@abc.com"), FieldChange.absent(), FieldChange.absent(), FieldChange.absent()),
                new ContactUpdateCommand(2001L, FieldChange.absent(), FieldChange.absent(),
                        FieldChange.absent(), FieldChange.of("138****5678"), FieldChange.absent(), FieldChange.absent()),
                new ContactUpdateCommand(2001L, FieldChange.absent(), FieldChange.absent(),
                        FieldChange.absent(), FieldChange.absent(), FieldChange.of("+49****1234"), FieldChange.absent()))) {
            assertThatThrownBy(() -> service.updateContact(badUpdate))
                    .isInstanceOf(BusinessException.class)
                    .extracting(ex -> ((BusinessException) ex).getErrorCode())
                    .isEqualTo(CustomerErrorCodes.CONTACT_MASKED_VALUE_REJECTED);
        }
    }
}
