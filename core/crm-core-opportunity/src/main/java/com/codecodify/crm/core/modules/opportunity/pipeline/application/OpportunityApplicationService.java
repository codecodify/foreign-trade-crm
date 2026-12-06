package com.codecodify.crm.core.modules.opportunity.pipeline.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.api.ActivityApi;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.ContactDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.opportunity.OpportunityErrorCodes;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityReferenceDeleteGuard;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityAdvanceStageCommand;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityCreateCommand;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemCommand;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityPageQuery;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityPageView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityStatisticsView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityUpdateCommand;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.port.OpportunityQueryPort;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.Opportunity;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityForecast;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityItem;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityItems;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityStage;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.repository.OpportunityRepository;
import com.codecodify.crm.core.modules.opportunity.support.audit.OpportunityAuditOperatorResolver;
import com.codecodify.crm.core.modules.opportunity.support.transaction.OpportunityWriteTransactions;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import com.codecodify.crm.core.modules.product.api.dto.QuotePriceEvaluationDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 外贸商机与销售漏斗应用服务：
 * 负责商机建档、意向产品明细维护、阶段推进与赢率计算、输单原因必填校验、主管重开、负责人转移与删除保护。
 */
@Service
@RequiredArgsConstructor
public class OpportunityApplicationService {

    private static final String PERM_OPPORTUNITY_QUERY = "opportunity:opportunity:query";
    private static final String PERM_OPPORTUNITY_UPDATE = "opportunity:opportunity:update";
    private static final String PERM_OPPORTUNITY_DELETE = "opportunity:opportunity:delete";
    private static final String PERM_OPPORTUNITY_ADVANCE = "opportunity:opportunity:advance-stage";
    private static final String PERM_OPPORTUNITY_REOPEN = "opportunity:opportunity:reopen";
    private static final String PERM_OPPORTUNITY_TRANSFER = "opportunity:opportunity:transfer";

    private final OpportunityRepository opportunityRepository;
    private final OpportunityQueryPort opportunityQueries;
    private final List<OpportunityReferenceDeleteGuard> deleteGuards;
    private final OpportunityAccessAuthorizer accessAuthorizer;
    private final CustomerApi customerApi;
    private final ContactApi contactApi;
    private final ProductApi productApi;
    private final ActivityApi activityApi;
    private final UserApi userApi;
    private final OpportunityAuditOperatorResolver operatorResolver;
    private final OpportunityWriteTransactions writeTransactions;
    private final Clock clock;

    /** 新建外贸商机（可同时附带意向产品明细并自动汇总预计金额）。 */
    public long createOpportunity(OpportunityCreateCommand command) {
        Objects.requireNonNull(command, "OpportunityCreateCommand 不能为空");
        // 校验与写入都放在同一个写事务内：先锁客户行，再按产品 ID 升序锁产品行，最后写商机与明细，
        // 使其与客户删除、产品删除串行执行
        return writeTransactions.required(() -> {
            accessAuthorizer.lockPrivateCustomer(command.customerId());
            accessAuthorizer.validateContactIfPresent(command.customerId(), command.contactId());
            var owner = accessAuthorizer.resolveAndValidateOwner(command.ownerUserId());
            OpportunityStage stage = OpportunityStage.fromCodeOrDefault(command.stage());
            OpportunityItems domainItems = buildDomainItems(command.items());

            BigDecimal effectiveAmount = command.expectedAmount() != null
                    ? command.expectedAmount()
                    : domainItems.totalAmount();
            int effectiveWinRate = stage.resolveEffectiveWinRate(command.winRate());
            OpportunityForecast forecast = new OpportunityForecast(
                    command.currency(),
                    effectiveAmount,
                    effectiveWinRate,
                    command.expectedCloseDate());

            Instant now = clock.instant();
            Opportunity opportunity = Opportunity.create(
                    command.name(),
                    command.customerId(),
                    command.contactId(),
                    stage,
                    forecast,
                    null,
                    owner.ownerUserId(),
                    owner.deptId(),
                    now,
                    command.remark());

            long operator = operatorResolver.resolve();
            long opportunityId = opportunityRepository.create(opportunity, operator, now);
            if (!domainItems.isEmpty()) {
                opportunityRepository.replaceItems(opportunityId, domainItems, operator, now);
            }
            return opportunityId;
        });
    }

    /** 局部更新进行中商机的基础资料与预测金额。 */
    public boolean updateOpportunity(OpportunityUpdateCommand command) {
        Objects.requireNonNull(command, "OpportunityUpdateCommand 不能为空");
        return writeTransactions.required(() -> {
            Opportunity opportunity = opportunityRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
            accessAuthorizer.checkWritable(opportunity, PERM_OPPORTUNITY_UPDATE);
            if (command.contactId().supplied() && command.contactId().orElseNull() != null) {
                accessAuthorizer.validatePrivateCustomer(opportunity.customerId());
                accessAuthorizer.validateContactIfPresent(
                        opportunity.customerId(), command.contactId().orElseNull());
            }
            Instant now = clock.instant();
            opportunity.updateProfile(
                    command.name(),
                    command.contactId(),
                    command.currency(),
                    command.expectedAmount(),
                    command.winRate(),
                    command.expectedCloseDate(),
                    command.remark(),
                    now);
            if (!opportunity.changes().isEmpty()) {
                if (!opportunityRepository.update(opportunity, operatorResolver.resolve(), now)) {
                    throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND);
                }
            }
            return true;
        });
    }

    /** 整组替换进行中商机的意向产品明细，并自动同步商机预计金额。 */
    public void replaceItems(long opportunityId, List<OpportunityItemCommand> itemCommands) {
        if (opportunityId <= 0L) {
            throw new InvalidParameterException("opportunityId 必须大于 0");
        }
        writeTransactions.required(() -> {
            // 先锁商机行，再按产品 ID 升序锁产品行（加锁顺序：客户 → 商机 → 产品），改明细不涉及客户
            Opportunity opportunity = opportunityRepository.lockById(opportunityId)
                    .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
            accessAuthorizer.checkWritable(opportunity, PERM_OPPORTUNITY_UPDATE);
            OpportunityItems domainItems = buildDomainItems(itemCommands);
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            opportunity.syncAmountFromItems(domainItems.totalAmount(), now);
            opportunityRepository.replaceItems(opportunityId, domainItems, operator, now);
            if (!opportunity.changes().isEmpty()) {
                opportunityRepository.update(opportunity, operator, now);
            }
        });
    }

    /** 推进或结束商机阶段（支持赢单、输单必填原因、无效必填原因）。 */
    public void advanceStage(OpportunityAdvanceStageCommand command) {
        Objects.requireNonNull(command, "OpportunityAdvanceStageCommand 不能为空");
        OpportunityStage targetStage = OpportunityStage.fromCode(command.targetStage());
        writeTransactions.required(() -> {
            Opportunity opportunity = opportunityRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
            accessAuthorizer.checkWritable(opportunity, PERM_OPPORTUNITY_ADVANCE);
            Instant now = clock.instant();
            opportunity.advanceStage(targetStage, command.winRate(), command.loseReason(), now);
            if (!opportunityRepository.update(opportunity, operatorResolver.resolve(), now)) {
                throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND);
            }
        });
    }

    /** 主管重新打开已输单或已无效的商机。 */
    public void reopenOpportunity(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Opportunity opportunity = opportunityRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
            accessAuthorizer.checkWritable(opportunity, PERM_OPPORTUNITY_REOPEN);
            Instant now = clock.instant();
            opportunity.reopen(now);
            if (!opportunityRepository.update(opportunity, operatorResolver.resolve(), now)) {
                throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND);
            }
        });
    }

    /** 转移进行中商机的负责人。 */
    public void transferOpportunity(long id, long targetOwnerUserId) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        if (targetOwnerUserId <= 0L) {
            throw new InvalidParameterException("targetOwnerUserId 必须大于 0");
        }
        var targetOwner = accessAuthorizer.validateActiveOwner(targetOwnerUserId);
        writeTransactions.required(() -> {
            Opportunity opportunity = opportunityRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
            accessAuthorizer.checkWritable(opportunity, PERM_OPPORTUNITY_TRANSFER);
            opportunity.transferOwnership(targetOwner.ownerUserId(), targetOwner.deptId());
            if (!opportunity.changes().isEmpty()) {
                if (!opportunityRepository.update(opportunity, operatorResolver.resolve(), clock.instant())) {
                    throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND);
                }
            }
        });
    }

    /** 逻辑删除商机及其产品明细（校验无下游报价单或订单引用）。 */
    public void deleteOpportunity(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Opportunity opportunity = opportunityRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
            accessAuthorizer.checkWritable(opportunity, PERM_OPPORTUNITY_DELETE);
            if (deleteGuards.stream().anyMatch(guard -> guard.hasActiveReferenceForUpdate(id))
                    || activityApi.hasActiveBizReferenceForUpdate(OpportunityAccessAuthorizer.BIZ_TYPE_OPPORTUNITY, id)) {
                throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_REFERENCED_BY_BIZ);
            }
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!opportunityRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND);
            }
        });
    }

    /** 查询单个商机详情（含产品明细及客户/联系人/负责人名称）。 */
    @Transactional(readOnly = true)
    public OpportunityView getOpportunity(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        OpportunityView view = opportunityQueries.getOpportunity(id)
                .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
        accessAuthorizer.checkReadable(view, PERM_OPPORTUNITY_QUERY);
        return enrichViews(List.of(view)).getFirst();
    }

    /** 分页查询商机列表。 */
    @Transactional(readOnly = true)
    public OpportunityPageView getOpportunityPage(OpportunityPageQuery query) {
        OpportunityPageQuery effective = query == null ? OpportunityPageQuery.defaultQuery() : query;
        if (effective.stage() != null) {
            OpportunityStage.fromCode(effective.stage());
        }
        OpportunityPageView page = opportunityQueries.getOpportunityPage(effective);
        if (page.items().isEmpty()) {
            return page;
        }
        return new OpportunityPageView(page.total(), enrichViews(page.items()));
    }

    /** 供跨模块 OpportunityApi 按主键查询商机（含产品明细）。 */
    @Transactional(readOnly = true)
    public Optional<OpportunityView> getOpportunityRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return opportunityQueries.getOpportunity(id)
                .map(v -> enrichViews(List.of(v)).getFirst());
    }

    /** 供跨模块 OpportunityApi 汇总阶段漏斗与期内赢单输单（供看板统计，受当前用户数据范围约束）。 */
    @Transactional(readOnly = true)
    public OpportunityStatisticsView getStatisticsRaw(Instant startTime, Instant endTime) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new InvalidParameterException("统计时间区间无效：startTime 必须早于 endTime");
        }
        return opportunityQueries.getStatistics(startTime, endTime);
    }

    /**
     * 供跨模块 OpportunityApi 在调用方写事务内对商机行加排他锁，并校验商机存在且归属指定客户
     * （先锁商机行、再写报价单等子记录）。要求调用方已开启写事务，否则加锁没有意义，直接拒绝。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void validateOpportunityBelongsToCustomer(long opportunityId, long customerId) {
        if (opportunityId <= 0L || customerId <= 0L) {
            throw new InvalidParameterException("opportunityId 与 customerId 必须大于 0");
        }
        Opportunity opportunity = opportunityRepository.lockById(opportunityId)
                .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
        if (opportunity.customerId() != customerId) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_CUSTOMER_MISMATCH);
        }
    }

    /** 供跨模块 OpportunityApi 在订单审批通过事务内将进行中的关联商机推进为赢单。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void markOpportunityWonIfOpen(long opportunityId) {
        if (opportunityId <= 0L) {
            return;
        }
        Opportunity opportunity = opportunityRepository.lockById(opportunityId)
                .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
        if (opportunity.stage().isClosed()) {
            return;
        }
        Instant now = clock.instant();
        opportunity.advanceStage(OpportunityStage.WON, null, null, now);
        if (!opportunityRepository.update(opportunity, operatorResolver.resolve(), now)) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND);
        }
    }

    private OpportunityItems buildDomainItems(List<OpportunityItemCommand> commands) {
        if (commands == null || commands.isEmpty()) {
            return OpportunityItems.empty();
        }
        // 先按产品 ID 升序锁产品行，再组装明细，避免产品刚被删除又写入一条引用它的明细
        Map<Long, ProductDto> lockedProducts = productApi.lockProducts(
                commands.stream().map(OpportunityItemCommand::productId).toList());
        List<OpportunityItem> domainList = new ArrayList<>(commands.size());
        for (OpportunityItemCommand cmd : commands) {
            ProductDto product = Optional.ofNullable(lockedProducts.get(cmd.productId()))
                    .orElseThrow(() -> new InvalidParameterException("产品不存在：" + cmd.productId()));
            BigDecimal effectivePrice = cmd.unitPrice();
            if (effectivePrice == null) {
                QuotePriceEvaluationDto eval = productApi.evaluateQuotePrice(
                        product.id(), cmd.quantity(), product.basePrice());
                effectivePrice = eval.recommendedUnitPrice();
            } else {
                // 校验产品处于启用状态
                productApi.evaluateQuotePrice(product.id(), cmd.quantity(), effectivePrice);
            }
            domainList.add(OpportunityItem.of(
                    product.id(),
                    product.sku(),
                    product.name(),
                    product.unit(),
                    cmd.quantity(),
                    effectivePrice,
                    cmd.remark()));
        }
        return OpportunityItems.of(domainList);
    }

    private List<OpportunityView> enrichViews(List<OpportunityView> views) {
        Set<Long> opportunityIds = new HashSet<>();
        Set<Long> customerIds = new HashSet<>();
        Set<Long> contactIds = new HashSet<>();
        Set<Long> ownerIds = new HashSet<>();
        for (OpportunityView v : views) {
            opportunityIds.add(v.id());
            customerIds.add(v.customerId());
            if (v.contactId() != null) {
                contactIds.add(v.contactId());
            }
            ownerIds.add(v.ownerUserId());
        }

        Map<Long, String> customerNames = customerIds.isEmpty()
                ? Map.of()
                : customerApi.getCustomers(customerIds).stream()
                .collect(Collectors.toMap(CustomerDto::id, CustomerDto::name));
        Map<Long, String> contactNames = new HashMap<>();
        for (Long contactId : contactIds) {
            contactApi.getContact(contactId).ifPresent(c -> contactNames.put(c.id(), c.name()));
        }
        Map<Long, String> ownerNames = ownerIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(ownerIds).stream()
                .collect(Collectors.toMap(UserDto::id, UserDto::nickname));
        Map<Long, List<OpportunityItemView>> itemsByOpp =
                opportunityQueries.findItemsByOpportunityIds(opportunityIds);

        return views.stream()
                .map(v -> v.withEnrichment(
                        customerNames.get(v.customerId()),
                        v.contactId() == null ? null : contactNames.get(v.contactId()),
                        ownerNames.get(v.ownerUserId()),
                        itemsByOpp.getOrDefault(v.id(), List.of())))
                .toList();
    }
}
