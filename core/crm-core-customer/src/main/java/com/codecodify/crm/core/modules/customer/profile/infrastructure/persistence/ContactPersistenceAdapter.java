package com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.customer.profile.application.port.ContactQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Contact;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.ContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 客户联系人仓储与查询端口的 MyBatis 实现。
 */
@Repository
@RequiredArgsConstructor
public class ContactPersistenceAdapter implements ContactRepository, ContactQueryPort {

    private final ContactMapper mapper;

    @Override
    public Optional<Contact> lockById(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(ContactPersistenceAdapter::toDomain);
    }

    @Override
    public long create(Contact contact, long operator, Instant now) {
        if (contact.id() != null) {
            throw new IllegalArgumentException("新建联系人不能已有 ID");
        }
        ContactPO row = ContactPO.fromNew(contact, operator, now);
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("联系人插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(Contact contact, long operator, Instant now) {
        var update = Wrappers.<ContactPO>lambdaUpdate().eq(ContactPO::getId, contact.persistedId());
        for (var change : contact.changes()) {
            switch (change) {
                case NAME -> update.set(ContactPO::getName, contact.name());
                case TITLE -> update.set(ContactPO::getTitle, contact.title());
                case EMAIL -> {
                    update.set(ContactPO::getEmail, contact.email());
                    update.set(ContactPO::getNormalizedEmail, contact.normalizedEmail());
                    update.set(ContactPO::getEmailDomain, contact.emailDomain());
                }
                case MOBILE -> {
                    update.set(ContactPO::getMobile, contact.mobile());
                    update.set(ContactPO::getNormalizedMobile, contact.normalizedMobile());
                }
                case WHATSAPP -> {
                    update.set(ContactPO::getWhatsapp, contact.whatsapp());
                    update.set(ContactPO::getNormalizedWhatsapp, contact.normalizedWhatsapp());
                }
                case PRIMARY_CONTACT -> update.set(ContactPO::getPrimaryContact, contact.primaryContact());
                case REMARK -> update.set(ContactPO::getRemark, contact.remark());
            }
        }
        update.set(ContactPO::getUpdater, operator).set(ContactPO::getUpdateTime, now);
        return mapper.update(null, update) > 0;
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        return mapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    @Override
    public boolean existsActiveByCustomerIdForUpdate(long customerId) {
        return mapper.selectActiveIdByCustomerIdForUpdate(customerId) != null;
    }

    @Override
    public List<Contact> lockActiveByCustomerId(long customerId) {
        return mapper.selectActiveByCustomerIdForUpdate(customerId).stream()
                .map(ContactPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public Optional<ContactView> getContact(long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(ContactPersistenceAdapter::toView);
    }

    @Override
    public List<ContactView> listByCustomerId(long customerId) {
        return mapper.selectByCustomerId(customerId).stream()
                .map(ContactPersistenceAdapter::toView)
                .toList();
    }

    @Override
    public Optional<ContactView> findPrimaryByCustomerId(long customerId) {
        return Optional.ofNullable(mapper.selectPrimaryByCustomerId(customerId))
                .map(ContactPersistenceAdapter::toView);
    }

    @Override
    public Map<Long, ContactView> findPrimariesByCustomerIds(Collection<Long> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) {
            return Map.of();
        }
        List<ContactPO> rows = mapper.selectPrimariesByCustomerIds(Set.copyOf(customerIds));
        Map<Long, ContactView> result = new LinkedHashMap<>();
        for (ContactPO row : rows) {
            result.putIfAbsent(row.getCustomerId(), toView(row));
        }
        return Map.copyOf(result);
    }

    private static Contact toDomain(ContactPO row) {
        return Contact.restore(
                row.getId(),
                row.getCustomerId(),
                row.getName(),
                row.getTitle(),
                row.getEmail(),
                row.getNormalizedEmail(),
                row.getEmailDomain(),
                row.getMobile(),
                row.getNormalizedMobile(),
                row.getWhatsapp(),
                row.getNormalizedWhatsapp(),
                Boolean.TRUE.equals(row.getPrimaryContact()),
                row.getRemark());
    }

    private static ContactView toView(ContactPO row) {
        return new ContactView(
                row.getId(),
                row.getCustomerId(),
                row.getName(),
                row.getTitle(),
                row.getEmail(),
                row.getMobile(),
                row.getWhatsapp(),
                Boolean.TRUE.equals(row.getPrimaryContact()),
                row.getRemark(),
                row.getCreateTime());
    }
}
