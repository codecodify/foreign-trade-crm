package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.api;

import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.opportunity.api.dto.OpportunityDto;
import com.codecodify.crm.core.modules.opportunity.api.dto.OpportunityItemDto;
import com.codecodify.crm.core.modules.opportunity.api.dto.OpportunityStatisticsDto;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.OpportunityApplicationService;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityStatisticsView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Opportunity 对外公开 Java 接口实现，仅调用本模块应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class OpportunityApiImpl implements OpportunityApi {

    private final OpportunityApplicationService opportunityService;

    @Override
    public Optional<OpportunityDto> getOpportunity(long id) {
        return opportunityService.getOpportunityRaw(id).map(OpportunityApiImpl::toDto);
    }

    @Override
    public void validateOpportunityBelongsToCustomer(long opportunityId, long customerId) {
        opportunityService.validateOpportunityBelongsToCustomer(opportunityId, customerId);
    }

    @Override
    public void markOpportunityWonIfOpen(long opportunityId) {
        opportunityService.markOpportunityWonIfOpen(opportunityId);
    }

    @Override
    public OpportunityStatisticsDto getStatistics(Instant startTime, Instant endTime) {
        OpportunityStatisticsView view = opportunityService.getStatisticsRaw(startTime, endTime);
        List<OpportunityStatisticsDto.StageFunnel> funnel = view.funnel().stream()
                .map(item -> new OpportunityStatisticsDto.StageFunnel(
                        item.stage(), item.currency(), item.opportunityCount(),
                        item.expectedAmount(), item.weightedAmount()))
                .toList();
        return new OpportunityStatisticsDto(funnel, view.wonCount(), view.lostCount());
    }

    private static OpportunityDto toDto(OpportunityView view) {
        List<OpportunityItemDto> items = view.items().stream()
                .map(OpportunityApiImpl::toItemDto)
                .toList();
        return new OpportunityDto(
                view.id(),
                view.name(),
                view.customerId(),
                view.contactId(),
                view.stage(),
                view.winRate(),
                view.currency(),
                view.expectedAmount(),
                view.weightedAmount(),
                view.expectedCloseDate(),
                view.loseReason(),
                view.closeTime(),
                view.ownerUserId(),
                view.deptId(),
                view.lastActivityTime(),
                view.remark(),
                items,
                view.createTime());
    }

    private static OpportunityItemDto toItemDto(OpportunityItemView item) {
        return new OpportunityItemDto(
                item.id(),
                item.opportunityId(),
                item.productId(),
                item.sku(),
                item.productName(),
                item.unit(),
                item.quantity(),
                item.unitPrice(),
                item.totalPrice(),
                item.remark());
    }
}
