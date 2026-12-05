package com.codecodify.crm.core.modules.customer.profile.adapter.api;

import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerCreateFromLeadDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupCheckQuery;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupMatchDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerPoolStatisticsDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerStatisticsDto;
import com.codecodify.crm.core.modules.customer.dedup.application.CustomerDedupService;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupCheckQuery;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupCheckResult;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupMatchItem;
import com.codecodify.crm.core.modules.customer.pool.application.CustomerPoolService;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolTurnoverView;
import com.codecodify.crm.core.modules.customer.profile.application.CustomerApplicationService;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCreateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerStatisticsView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Customer 对外公开 Java 接口实现，仅调用本模块应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class CustomerApiImpl implements CustomerApi {

    private final CustomerApplicationService customerService;
    private final CustomerDedupService dedupService;
    private final CustomerPoolService customerPoolService;

    @Override
    public Optional<CustomerDto> getCustomer(long id) {
        return customerService.getCustomerRaw(id).map(CustomerApiImpl::toDto);
    }

    @Override
    public Optional<CustomerDto> lockCustomer(long id) {
        return customerService.lockCustomerRaw(id).map(CustomerApiImpl::toDto);
    }

    @Override
    public CustomerStatisticsDto getStatistics(Instant startTime, Instant endTime, int rankingLimit) {
        CustomerStatisticsView view = customerService.getStatisticsRaw(startTime, endTime, rankingLimit);
        return new CustomerStatisticsDto(
                view.newCustomerCount(),
                view.levelDistribution().stream()
                        .map(item -> new CustomerStatisticsDto.LevelCount(item.level(), item.count()))
                        .toList(),
                view.newCustomerRanking().stream()
                        .map(item -> new CustomerStatisticsDto.OwnerCount(item.ownerUserId(), item.count()))
                        .toList(),
                view.countryDistribution().stream()
                        .map(item -> new CustomerStatisticsDto.LabelCount(item.label(), item.count()))
                        .toList(),
                view.sourceDistribution().stream()
                        .map(item -> new CustomerStatisticsDto.LabelCount(item.label(), item.count()))
                        .toList());
    }

    @Override
    public CustomerPoolStatisticsDto getPoolStatistics(Instant startTime, Instant endTime) {
        PoolTurnoverView view = customerPoolService.getPoolStatisticsRaw(startTime, endTime);
        return new CustomerPoolStatisticsDto(
                view.recycledCount(),
                view.autoRecycledCount(),
                view.putBackCount(),
                view.claimedCount(),
                view.claimedThenDealtCount());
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

    @Override
    public List<CustomerDupMatchDto> checkDuplicates(CustomerDupCheckQuery query) {
        if (query == null) {
            return List.of();
        }
        DedupCheckResult result = dedupService.check(new DedupCheckQuery(
                query.companyName(),
                query.website(),
                query.email(),
                query.mobile(),
                query.whatsapp(),
                query.excludeCustomerId(),
                null));
        List<CustomerDupMatchDto> matches = new ArrayList<>(
                result.exactMatches().size() + result.fuzzyMatches().size());
        for (DedupMatchItem item : result.exactMatches()) {
            matches.add(toDupDto(item, true));
        }
        for (DedupMatchItem item : result.fuzzyMatches()) {
            matches.add(toDupDto(item, false));
        }
        return List.copyOf(matches);
    }

    @Override
    public List<CustomerDto> listOwnedCustomersForReminder(long ownerUserId) {
        if (ownerUserId <= 0L) {
            return List.of();
        }
        return List.copyOf(customerService.listOwnedCustomersForReminder(ownerUserId).stream()
                .map(CustomerApiImpl::toDto)
                .toList());
    }

    @Override
    public List<CustomerDto> listExpiringPoolCustomersForReminder() {
        return List.copyOf(customerService.listExpiringPoolCustomersForReminder().stream()
                .map(CustomerApiImpl::toDto)
                .toList());
    }

    @Override
    public long createCustomerFromLead(CustomerCreateFromLeadDto command) {
        CustomerCreateCommand.InitialContact initialContact = command.initialContact() == null
                ? null
                : new CustomerCreateCommand.InitialContact(
                command.initialContact().name(),
                command.initialContact().title(),
                command.initialContact().email(),
                command.initialContact().mobile(),
                command.initialContact().whatsapp(),
                command.initialContact().remark());
        return customerService.createCustomer(new CustomerCreateCommand(
                command.name(),
                command.website(),
                command.countryCode(),
                command.level(),
                command.stage(),
                command.source(),
                command.tags(),
                command.ownerUserId(),
                command.contactNextTime(),
                command.remark(),
                initialContact));
    }

    private static CustomerDupMatchDto toDupDto(DedupMatchItem item, boolean exact) {
        return new CustomerDupMatchDto(
                item.customerId(),
                item.customerName(),
                item.ownershipState(),
                item.ownerUserId(),
                item.ownerNickname(),
                item.deptName(),
                item.matchedDimension(),
                item.maskedMatchedValue(),
                exact);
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
