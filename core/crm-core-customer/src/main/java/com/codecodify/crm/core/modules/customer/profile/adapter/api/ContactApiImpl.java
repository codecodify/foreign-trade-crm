package com.codecodify.crm.core.modules.customer.profile.adapter.api;

import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.dto.ContactDto;
import com.codecodify.crm.core.modules.customer.profile.application.ContactApplicationService;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Contact 对外公开 Java 接口实现，仅调用本域应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class ContactApiImpl implements ContactApi {

    private final ContactApplicationService contactService;

    @Override
    public Optional<ContactDto> getContact(long id) {
        return contactService.getContactRaw(id).map(ContactApiImpl::toDto);
    }

    @Override
    public List<ContactDto> getContactsByCustomerId(long customerId) {
        return List.copyOf(contactService.getContactsByCustomerIdRaw(customerId).stream()
                .map(ContactApiImpl::toDto)
                .toList());
    }

    @Override
    public void validateContactBelongsToCustomer(long contactId, long customerId) {
        contactService.validateContactBelongsToCustomer(contactId, customerId);
    }

    private static ContactDto toDto(ContactView view) {
        return new ContactDto(
                view.id(),
                view.customerId(),
                view.name(),
                view.title(),
                view.email(),
                view.mobile(),
                view.whatsapp(),
                view.primaryContact(),
                view.remark(),
                view.createTime());
    }
}
