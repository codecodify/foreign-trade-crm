package com.codecodify.crm.core.modules.quotation.quote.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import com.codecodify.crm.core.modules.product.api.dto.QuotePriceEvaluationDto;
import com.codecodify.crm.core.modules.quotation.QuotationErrorCodes;
import com.codecodify.crm.core.modules.quotation.api.PricingCalculator;
import com.codecodify.crm.core.modules.quotation.api.QuotationReferenceDeleteGuard;
import com.codecodify.crm.core.modules.quotation.api.dto.PricingCalculationInput;
import com.codecodify.crm.core.modules.quotation.api.dto.PricingCalculationResult;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationCreateCommand;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemCommand;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemView;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationPageQuery;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationPageView;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationUpdateCommand;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationView;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.Quotation;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationItem;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationItems;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationStatus;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationTermsAndPricing;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.TradeIncoterm;
import com.codecodify.crm.core.modules.quotation.quote.domain.repository.QuotationRepository;
import com.codecodify.crm.core.modules.quotation.support.audit.QuotationAuditOperatorResolver;
import com.codecodify.crm.core.modules.quotation.support.transaction.QuotationWriteTransactions;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 外贸报价单与形式发票（PI）应用服务：
 * 承接报价单创建、产品阶梯单价与底价红线试算、草稿编辑、提交（免审直通或触发主管底价/折扣审批）、
 * 主管审批通过/驳回、撤回重编、发送、客户确认与一键生成形式发票（PI）。
 */
@Service
@RequiredArgsConstructor
public class QuotationApplicationService {

    static final int DEFAULT_VALIDITY_DAYS = 30;

    private static final String PERM_QUOTATION_QUERY = "quotation:quotation:query";
    private static final String PERM_QUOTATION_UPDATE = "quotation:quotation:update";
    private static final String PERM_QUOTATION_DELETE = "quotation:quotation:delete";
    private static final String PERM_QUOTATION_SUBMIT = "quotation:quotation:submit";
    private static final String PERM_QUOTATION_APPROVE = "quotation:quotation:approve";
    private static final String PERM_QUOTATION_SEND = "quotation:quotation:send";
    private static final String PERM_QUOTATION_CONFIRM = "quotation:quotation:confirm";
    private static final String PERM_QUOTATION_CONVERT_PI = "quotation:quotation:convert-pi";

    private final QuotationRepository quotationRepository;
    private final QuotationQueryPort quotationQueries;
    private final List<QuotationReferenceDeleteGuard> deleteGuards;
    private final PricingCalculator pricingCalculator;
    private final QuotationAccessAuthorizer accessAuthorizer;
    private final CustomerApi customerApi;
    private final ProductApi productApi;
    private final UserApi userApi;
    private final QuotationAuditOperatorResolver operatorResolver;
    private final QuotationWriteTransactions writeTransactions;
    private final Clock clock;

    /** 新建外贸报价单草稿（自动试算产品阶梯价、判定是否低于底价红线并锁定建单时的汇率）。 */
    public long createQuotation(QuotationCreateCommand command) {
        Objects.requireNonNull(command, "QuotationCreateCommand 不能为空");
        // 校验与写入都放在同一个写事务内，按“客户 → 商机 → 产品（ID 升序）”的顺序先锁父记录，最后写报价单，
        // 使其与客户、商机、产品的删除串行执行
        return writeTransactions.required(() -> {
            accessAuthorizer.lockPrivateCustomer(command.customerId());
            accessAuthorizer.lockAndValidateOpportunityIfPresent(
                    command.customerId(), command.opportunityId());
            accessAuthorizer.validateContactIfPresent(command.customerId(), command.contactId());
            var owner = accessAuthorizer.resolveAndValidateOwner(command.ownerUserId());

            QuotationItems domainItems = evaluateAndBuildItems(command.items());
            Instant now = clock.instant();
            LocalDate effectiveValidUntil = command.validUntil() != null
                    ? command.validUntil()
                    : LocalDate.ofInstant(now, ZoneOffset.UTC).plusDays(DEFAULT_VALIDITY_DAYS);
            TradeIncoterm incoterm = TradeIncoterm.fromCodeOrDefault(command.incoterm());

            QuotationTermsAndPricing termsAndPricing = calculateTermsAndPricing(
                    command.currency(),
                    command.exchangeRate(),
                    incoterm,
                    effectiveValidUntil,
                    command.discountPercent(),
                    command.freightAmount(),
                    command.insuranceAmount(),
                    domainItems);

            String quoteNo = (command.quoteNo() != null && !command.quoteNo().isBlank())
                    ? Quotation.normalizeQuoteNo(command.quoteNo())
                    : generateDefaultQuoteNo(now);

            Quotation quotation = Quotation.createDraft(
                    quoteNo,
                    command.customerId(),
                    command.opportunityId(),
                    command.contactId(),
                    termsAndPricing,
                    owner.ownerUserId(),
                    owner.deptId(),
                    command.remark());

            if (quotationRepository.existsByQuoteNo(quotation.quoteNo(), null)) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NO_DUPLICATE);
            }
            long operator = operatorResolver.resolve();
            long quotationId;
            try {
                quotationId = quotationRepository.create(quotation, operator, now);
            } catch (DuplicateKeyException _) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NO_DUPLICATE);
            }
            quotationRepository.replaceItems(quotationId, domainItems, operator, now);
            return quotationId;
        });
    }

    /** 修改草稿或已驳回状态的报价单（重算整单金额与底价/折扣审批红线；已批准报价单必须先撤回才允许修改）。 */
    public boolean updateQuotation(QuotationUpdateCommand command) {
        Objects.requireNonNull(command, "QuotationUpdateCommand 不能为空");
        TradeIncoterm incoterm = TradeIncoterm.fromCodeOrDefault(command.incoterm());

        return writeTransactions.required(() -> {
            // 报价单的所属客户不可改动：先用普通读取拿到客户 ID，并提前挡住无权用户，避免为无权请求去锁商机与产品；
            // 再按“商机 → 产品（ID 升序）→ 报价单自身”的顺序加锁，与其他写入方保持一致的加锁顺序
            var existing = quotationQueries.getQuotation(command.id())
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkReadable(existing, PERM_QUOTATION_UPDATE);
            accessAuthorizer.lockAndValidateOpportunityIfPresent(existing.customerId(), command.opportunityId());
            QuotationItems domainItems = evaluateAndBuildItems(command.items());

            Quotation quotation = quotationRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkWritable(quotation, PERM_QUOTATION_UPDATE);
            quotation.status().assertEditable();

            accessAuthorizer.validatePrivateCustomer(quotation.customerId());
            accessAuthorizer.validateContactIfPresent(quotation.customerId(), command.contactId());

            LocalDate effectiveValidUntil = command.validUntil() != null
                    ? command.validUntil()
                    : quotation.validUntil();
            QuotationTermsAndPricing nextTermsAndPricing = calculateTermsAndPricing(
                    command.currency() != null ? command.currency() : quotation.currency(),
                    command.exchangeRate() != null ? command.exchangeRate() : quotation.exchangeRate(),
                    incoterm,
                    effectiveValidUntil,
                    command.discountPercent(),
                    command.freightAmount(),
                    command.insuranceAmount(),
                    domainItems);

            quotation.updateDraftOrRejected(
                    command.opportunityId(),
                    command.contactId(),
                    nextTermsAndPricing,
                    command.remark());

            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            quotationRepository.replaceItems(quotation.persistedId(), domainItems, operator, now);
            if (!quotation.changes().isEmpty()) {
                if (!quotationRepository.update(quotation, operator, now)) {
                    throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND);
                }
            }
            return true;
        });
    }

    /** 提交报价单：若触发底价或超限折扣红线则进入待审批（1），否则直接免审进入已批准（2）。 */
    public QuotationStatus submitQuotation(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return writeTransactions.required(() -> {
            Quotation quotation = quotationRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkWritable(quotation, PERM_QUOTATION_SUBMIT);
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            QuotationStatus nextStatus = quotation.submit(operator, now);
            if (!quotationRepository.update(quotation, operator, now)) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND);
            }
            return nextStatus;
        });
    }

    /** 主管或老板审批通过处于待审批状态的报价单。 */
    public void approveQuotation(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Quotation quotation = quotationRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkWritable(quotation, PERM_QUOTATION_APPROVE);
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            quotation.approve(operator, now);
            if (!quotationRepository.update(quotation, operator, now)) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND);
            }
        });
    }

    /** 主管或老板驳回处于待审批状态的报价单（必填驳回原因）。 */
    public void rejectQuotation(long id, String rejectReason) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Quotation quotation = quotationRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkWritable(quotation, PERM_QUOTATION_APPROVE);
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            quotation.reject(operator, rejectReason, now);
            if (!quotationRepository.update(quotation, operator, now)) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND);
            }
        });
    }

    /** 将待审批或已批准（尚未发送/转 PI）的报价单撤回至草稿以便重新改价。 */
    public void withdrawQuotation(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Quotation quotation = quotationRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkWritable(quotation, PERM_QUOTATION_SUBMIT);
            quotation.withdrawToDraft();
            if (!quotationRepository.update(quotation, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND);
            }
        });
    }

    /** 标记已批准的报价单为已发送给客户。 */
    public void sendQuotation(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Quotation quotation = quotationRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkWritable(quotation, PERM_QUOTATION_SEND);
            Instant now = clock.instant();
            quotation.markSent(now);
            if (!quotationRepository.update(quotation, operatorResolver.resolve(), now)) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND);
            }
        });
    }

    /** 登记客户已确认报价单。 */
    public void confirmQuotation(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Quotation quotation = quotationRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkWritable(quotation, PERM_QUOTATION_CONFIRM);
            Instant now = clock.instant();
            quotation.markConfirmed(now);
            if (!quotationRepository.update(quotation, operatorResolver.resolve(), now)) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND);
            }
        });
    }

    /** 一键由报价单生成形式发票（PI），返回生成的 PI 编号。 */
    public String convertToPi(long id, String customPiNo) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return writeTransactions.required(() -> {
            Quotation quotation = quotationRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkWritable(quotation, PERM_QUOTATION_CONVERT_PI);
            Instant now = clock.instant();
            String piNo = quotation.convertToPi(customPiNo, now);
            if (!quotationRepository.update(quotation, operatorResolver.resolve(), now)) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND);
            }
            return piNo;
        });
    }

    /** 逻辑删除草稿或已驳回状态的报价单。 */
    public void deleteQuotation(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Quotation quotation = quotationRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
            accessAuthorizer.checkWritable(quotation, PERM_QUOTATION_DELETE);
            quotation.status().assertDeletable();
            if (deleteGuards.stream().anyMatch(guard -> guard.hasActiveReferenceForUpdate(id))) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_REFERENCED_BY_BIZ);
            }
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!quotationRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND);
            }
        });
    }

    /** 查询单个报价单详情（含产品明细及客户/负责人名称）。 */
    @Transactional(readOnly = true)
    public QuotationView getQuotation(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        QuotationView view = quotationQueries.getQuotation(id)
                .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
        accessAuthorizer.checkReadable(view, PERM_QUOTATION_QUERY);
        return enrichViews(List.of(view)).getFirst();
    }

    /** 分页查询报价单列表。 */
    @Transactional(readOnly = true)
    public QuotationPageView getQuotationPage(QuotationPageQuery query) {
        QuotationPageQuery effective = query == null ? QuotationPageQuery.defaultQuery() : query;
        if (effective.status() != null) {
            QuotationStatus.fromCode(effective.status());
        }
        QuotationPageView page = quotationQueries.getQuotationPage(effective);
        if (page.items().isEmpty()) {
            return page;
        }
        return new QuotationPageView(page.total(), enrichViews(page.items()));
    }

    /** 供跨模块 QuotationApi 按主键查询报价单（含产品明细）。 */
    @Transactional(readOnly = true)
    public Optional<QuotationView> getQuotationRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return quotationQueries.getQuotation(id)
                .map(v -> enrichViews(List.of(v)).getFirst());
    }

    /** 供跨模块 QuotationApi 在调用方写事务内对报价单行加排他锁并返回报价单（含产品明细）。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<QuotationView> lockQuotationRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return quotationQueries.lockQuotation(id)
                .map(v -> enrichViews(List.of(v)).getFirst());
    }

    private QuotationItems evaluateAndBuildItems(List<QuotationItemCommand> commands) {
        if (commands == null || commands.isEmpty()) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_ITEMS_REQUIRED);
        }
        // 先按产品 ID 升序锁产品行，再组装明细，避免产品刚被删除又写入一条引用它的明细
        Map<Long, ProductDto> lockedProducts = productApi.lockProducts(
                commands.stream().map(QuotationItemCommand::productId).toList());
        List<QuotationItem> list = new ArrayList<>(commands.size());
        for (QuotationItemCommand cmd : commands) {
            ProductDto product = Optional.ofNullable(lockedProducts.get(cmd.productId()))
                    .orElseThrow(() -> new InvalidParameterException("产品不存在：" + cmd.productId()));
            BigDecimal priceForEval = cmd.unitPrice() != null ? cmd.unitPrice() : product.basePrice();
            QuotePriceEvaluationDto eval = productApi.evaluateQuotePrice(
                    product.id(), cmd.quantity(), priceForEval);

            BigDecimal effectiveUnitPrice = cmd.unitPrice() != null
                    ? eval.quotedUnitPrice()
                    : eval.recommendedUnitPrice();
            // 当未显式传入 unitPrice 时，实际使用阶梯建议单价，再次校验该建议单价是否低于底价
            boolean belowFloor = cmd.unitPrice() != null
                    ? eval.belowFloorPrice()
                    : productApi.evaluateQuotePrice(product.id(), cmd.quantity(), effectiveUnitPrice).belowFloorPrice();

            list.add(QuotationItem.of(
                    product.id(),
                    product.sku(),
                    product.name(),
                    product.unit(),
                    cmd.quantity(),
                    eval.recommendedUnitPrice(),
                    effectiveUnitPrice,
                    eval.belowMoq(),
                    belowFloor,
                    cmd.remark()));
        }
        return QuotationItems.of(list);
    }

    private QuotationTermsAndPricing calculateTermsAndPricing(
            String currency,
            BigDecimal exchangeRate,
            TradeIncoterm incoterm,
            LocalDate validUntil,
            BigDecimal discountPercent,
            BigDecimal freightAmount,
            BigDecimal insuranceAmount,
            QuotationItems domainItems) {
        PricingCalculationResult calc = pricingCalculator.calculate(new PricingCalculationInput(
                currency,
                incoterm.name(),
                domainItems.itemsTotalAmount(),
                discountPercent,
                freightAmount,
                insuranceAmount,
                domainItems.hasAnyBelowFloorPrice()));
        return new QuotationTermsAndPricing(
                currency,
                exchangeRate,
                incoterm,
                validUntil,
                discountPercent,
                freightAmount,
                insuranceAmount,
                calc.itemsTotalAmount(),
                calc.totalAmount(),
                calc.approvalRequired());
    }

    private static String generateDefaultQuoteNo(Instant now) {
        return "QT-" + now.toEpochMilli();
    }

    private List<QuotationView> enrichViews(List<QuotationView> views) {
        Set<Long> quotationIds = new HashSet<>();
        Set<Long> customerIds = new HashSet<>();
        Set<Long> ownerIds = new HashSet<>();
        for (QuotationView v : views) {
            quotationIds.add(v.id());
            customerIds.add(v.customerId());
            ownerIds.add(v.ownerUserId());
        }
        Map<Long, String> customerNames = customerIds.isEmpty()
                ? Map.of()
                : customerApi.getCustomers(customerIds).stream()
                .collect(Collectors.toMap(CustomerDto::id, CustomerDto::name));
        Map<Long, String> ownerNames = ownerIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(ownerIds).stream()
                .collect(Collectors.toMap(UserDto::id, UserDto::nickname));
        Map<Long, List<QuotationItemView>> itemsByQuote =
                quotationQueries.findItemsByQuotationIds(quotationIds);

        return views.stream()
                .map(v -> v.withEnrichment(
                        customerNames.get(v.customerId()),
                        ownerNames.get(v.ownerUserId()),
                        itemsByQuote.getOrDefault(v.id(), List.of())))
                .toList();
    }
}
