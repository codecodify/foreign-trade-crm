package com.codecodify.crm.core.modules.customer.profile.adapter.api;

import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.customer.profile.application.CustomerApplicationService;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Customer 对外公开 Java 接口实现，仅调用本域应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class CustomerApiImpl implements CustomerApi {

    private final CustomerApplicationService customerService;

    @Override
    public Optional<CustomerDto> getCustomer(long id) {
        return customerService.getCustomerRaw(id).map(CustomerApiImpl::toDto);
    }

    @Override
    public List<CustomerDto> getCustomers(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return List.copyOf(customerService.getCustomersRaw(ids).stream()
                .map(CustomerApiImpl::toDto)
                .toList());
    }

    @Override
    public void validateCustomerExists(long id) {
        customerService.validateCustomerExists(id);
    }

    @Override
    public void markCustomerDealt(long customerId) {
        customerService.markCustomerDealt(customerId);
    }

    @Override
    public void recordCustomerFollowUp(long customerId, Instant followUpTime, Instant nextContactTime) {
        customerService.recordCustomerFollowUp(customerId, followUpTime, nextContactTime);
    }

    @Override
    public int recycleExpiredCustomers(int batchSize) {
        return customerService.recycleExpiredCustomers(batchSize);
    }

    private static CustomerDto toDto(CustomerView view) {
        return new CustomerDto(
                view.id(),
                view.name(),
                view.website(),
                view.domain(),
                view.countryCode(),
                view.level(),
                view.stage(),
                view.source(),
                view.tags(),
                view.ownerUserId(),
                view.deptId(),
                view.dealStatus(),
                view.lockStatus(),
                view.contactLastTime(),
                view.contactNextTime(),
                view.remark(),
                view.createTime());
    }
}
