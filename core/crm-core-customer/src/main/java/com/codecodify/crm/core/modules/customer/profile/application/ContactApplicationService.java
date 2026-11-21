package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactCreateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactUpdateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.ContactQueryPort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Contact;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.ContactRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * 客户联系人应用服务，负责联系人新增、编辑、删除、主联系人切换与查询。
 * 所有写操作遵循“先加行锁锁定父表 crm_customer、再读写子表 crm_contact”的加锁顺序。
 */
@Service
@RequiredArgsConstructor
public class ContactApplicationService {

    private final CustomerApplicationService customerService;
    private final CustomerQueryPort customerQueries;
    private final ContactRepository contactRepository;
    private final ContactQueryPort contactQueries;
    private final CustomerAuditOperatorResolver operatorResolver;
    private final CustomerProfileValidator profileValidator;
    private final CustomerWriteTransactions writeTransactions;
    private final Clock clock;

    /**
     * 为指定客户新增联系人：
     * 校验客户处于私海且有写权限；若客户名下尚无联系人，自动将首个联系人设为主联系人；
     * 若已有主联系人且本次指定为主联系人，则同事务将原主联系人降为普通联系人。
     */
    public long createContact(ContactCreateCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        profileValidator.validateContact(
                command.name(), command.title(), command.email(),
                command.mobile(), command.whatsapp(), command.remark());

        return writeTransactions.required(() -> {
            customerService.lockWritablePrivateCustomer(command.customerId());
            List<Contact> existingContacts = contactRepository.lockActiveByCustomerId(command.customerId());
            boolean hasAnyPrimary = existingContacts.stream().anyMatch(Contact::primaryContact);

            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            boolean makePrimary;
            if (existingContacts.isEmpty() || !hasAnyPrimary) {
                makePrimary = true;
            } else if (Boolean.TRUE.equals(command.primaryContact())) {
                makePrimary = true;
                for (Contact existing : existingContacts) {
                    if (existing.primaryContact()) {
                        existing.markPrimary(false);
                        contactRepository.update(existing, operator, now);
                    }
                }
            } else {
                makePrimary = false;
            }

            Contact contact = Contact.create(
                    command.customerId(), command.name(), command.title(),
                    command.email(), command.mobile(), command.whatsapp(),
                    makePrimary, command.remark());
            return contactRepository.create(contact, operator, now);
        });
    }

    /**
     * 局部更新联系人资料：拒绝 '*' 脱敏遮罩值回写，先锁定所属私海客户并校验写权限。
     */
    public boolean updateContact(ContactUpdateCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        profileValidator.validateContact(
                command.name().orElseNull(),
                command.title().orElseNull(),
                command.email().orElseNull(),
                command.mobile().orElseNull(),
                command.whatsapp().orElseNull(),
                command.remark().orElseNull());

        return writeTransactions.required(() -> {
            ContactView view = contactQueries.getContact(command.id())
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND));
            customerService.lockWritablePrivateCustomer(view.customerId());
            Contact contact = contactRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND));
            contact.updateProfile(
                    command.name(), command.title(), command.email(),
                    command.mobile(), command.whatsapp(), command.remark());
            if (!contactRepository.update(contact, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND);
            }
            return true;
        });
    }

    /**
     * 逻辑删除联系人：若被删除的是主联系人且该客户仍有其他未删除联系人，自动将最早创建的剩余联系人提升为主联系人。
     */
    public void deleteContact(long id) {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            ContactView view = contactQueries.getContact(id)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND));
            customerService.lockWritablePrivateCustomer(view.customerId());
            Contact target = contactRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND));
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            long operator = operatorResolver.resolve();
            if (!contactRepository.delete(id, operator, now)) {
                throw new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND);
            }
            if (target.primaryContact()) {
                List<Contact> remaining = contactRepository.lockActiveByCustomerId(target.customerId());
                if (!remaining.isEmpty() && remaining.stream().noneMatch(Contact::primaryContact)) {
                    Contact promoted = remaining.getFirst();
                    promoted.markPrimary(true);
                    contactRepository.update(promoted, operator, now);
                }
            }
        });
    }

    /**
     * 将指定联系人设为所属客户的主联系人，同事务将原主联系人降为普通联系人。
     *
     * @param contactId          目标联系人 ID
     * @param expectedCustomerId 可选校验的所属客户 ID（非 null 且不匹配时抛 CONTACT_CUSTOMER_MISMATCH）
     */
    public boolean setPrimaryContact(long contactId, Long expectedCustomerId) {
        if (contactId <= 0) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
        return writeTransactions.required(() -> {
            ContactView view = contactQueries.getContact(contactId)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND));
            if (expectedCustomerId != null && view.customerId() != expectedCustomerId) {
                throw new BusinessException(CustomerErrorCodes.CONTACT_CUSTOMER_MISMATCH);
            }
            customerService.lockWritablePrivateCustomer(view.customerId());
            List<Contact> contacts = contactRepository.lockActiveByCustomerId(view.customerId());
            Contact target = contacts.stream()
                    .filter(item -> item.persistedId() == contactId)
                    .findFirst()
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND));
            if (expectedCustomerId != null && target.customerId() != expectedCustomerId) {
                throw new BusinessException(CustomerErrorCodes.CONTACT_CUSTOMER_MISMATCH);
            }

            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            for (Contact contact : contacts) {
                if (contact.persistedId() != contactId && contact.primaryContact()) {
                    contact.markPrimary(false);
                    contactRepository.update(contact, operator, now);
                }
            }
            if (!target.primaryContact()) {
                target.markPrimary(true);
                contactRepository.update(target, operator, now);
            }
            return true;
        });
    }

    /**
     * 查询联系人详情：先校验当前用户对所属客户具备读权限。
     */
    @Transactional(readOnly = true)
    public ContactView getContactDetail(long id) {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        ContactView contact = contactQueries.getContact(id)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND));
        CustomerView customer = customerQueries.getCustomer(contact.customerId())
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
        customerService.checkReadPermissionAndResolveLevel(customer);
        return contact;
    }

    /**
     * 查询指定客户名下的全部联系人列表：先校验客户存在且当前用户对该客户具备读权限。
     */
    @Transactional(readOnly = true)
    public List<ContactView> listContactsByCustomer(long customerId) {
        if (customerId <= 0) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        CustomerView customer = customerQueries.getCustomer(customerId)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
        customerService.checkReadPermissionAndResolveLevel(customer);
        return List.copyOf(contactQueries.listByCustomerId(customerId));
    }

    /** 供跨模块 ContactApi 按主键查询单个未删除联系人。 */
    @Transactional(readOnly = true)
    public Optional<ContactView> getContactRaw(long id) {
        return contactQueries.getContact(id);
    }

    /** 供跨模块 ContactApi 查询指定客户名下的全部未删除联系人。 */
    @Transactional(readOnly = true)
    public List<ContactView> getContactsByCustomerIdRaw(long customerId) {
        return List.copyOf(contactQueries.listByCustomerId(customerId));
    }

    /** 供跨模块 ContactApi 校验联系人存在且属于指定客户。 */
    @Transactional(readOnly = true)
    public void validateContactBelongsToCustomer(long contactId, long customerId) {
        ContactView contact = contactQueries.getContact(contactId)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND));
        if (contact.customerId() != customerId) {
            throw new BusinessException(CustomerErrorCodes.CONTACT_CUSTOMER_MISMATCH);
        }
    }
}
