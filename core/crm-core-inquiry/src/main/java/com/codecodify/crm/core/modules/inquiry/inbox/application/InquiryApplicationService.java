package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import com.codecodify.crm.core.modules.inquiry.api.InquiryClassifier;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryClassificationResult;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryClassifyContext;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryGrade;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryCreateCommand;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryFirstReplyView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryPageQuery;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryPageView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryStatisticsView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.Inquiry;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquiryAssignment;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquirySenderProfile;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquirySource;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquiryStatus;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.repository.InquiryRepository;
import com.codecodify.crm.core.modules.inquiry.support.audit.InquiryAuditOperatorResolver;
import com.codecodify.crm.core.modules.inquiry.support.transaction.InquiryWriteTransactions;
import com.codecodify.crm.core.modules.lead.api.LeadApi;
import com.codecodify.crm.core.modules.lead.api.dto.LeadCreateDto;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import com.codecodify.crm.core.modules.system.api.user.OnlineStatusApi;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import com.codecodify.crm.core.modules.system.api.user.WorkSchedule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 外贸询盘收件箱、分级与自动分配应用服务：
 * 承接多渠道询盘接入、自动分级（{@link InquiryClassifier}）、老客优先与产品线自动分配、
 * 待领池原子抢单、首次回复 SLA 登记、一键转线索、关联已有客户、主管解除关联、垃圾询盘忽略与恢复。
 */
@Service
@RequiredArgsConstructor
public class InquiryApplicationService {

    static final int MAX_PENDING_REPLY_INQUIRIES_PER_USER = 20;

    private static final String PERM_INQUIRY_QUERY = "inquiry:inquiry:query";
    private static final String PERM_INQUIRY_CLASSIFY = "inquiry:inquiry:classify";
    private static final String PERM_INQUIRY_ASSIGN = "inquiry:inquiry:assign";
    private static final String PERM_INQUIRY_REPLY = "inquiry:inquiry:reply";
    private static final String PERM_INQUIRY_CONVERT = "inquiry:inquiry:convert";
    private static final String PERM_INQUIRY_UNLINK = "inquiry:inquiry:unlink";
    private static final String PERM_INQUIRY_IGNORE = "inquiry:inquiry:ignore";
    private static final String PERM_INQUIRY_RESTORE = "inquiry:inquiry:restore";
    private static final String PERM_INQUIRY_DELETE = "inquiry:inquiry:delete";

    private final InquiryRepository inquiryRepository;
    private final InquiryQueryPort inquiryQueries;
    private final InquiryClassifier inquiryClassifier;
    private final InquiryAssignmentResolver assignmentResolver;
    private final InquiryAccessAuthorizer accessAuthorizer;
    private final LeadApi leadApi;
    private final CustomerApi customerApi;
    private final ProductApi productApi;
    private final UserApi userApi;
    private final OnlineStatusApi onlineStatusApi;
    private final InquiryAuditOperatorResolver operatorResolver;
    private final InquiryWriteTransactions writeTransactions;
    private final Clock clock;

    /**
     * 接收或录入新询盘：
     * 自动执行 {@link InquiryClassifier} 分级与 {@link InquiryAssignmentResolver} 规则分配（手动录入归录入人，自动来源依次走老客优先、产品线负责人、待领池）。
     */
    public long createInquiry(InquiryCreateCommand command) {
        Objects.requireNonNull(command, "InquiryCreateCommand 不能为空");
        InquirySource source = InquirySource.fromCodeOrDefault(command.source());
        InquirySenderProfile senderProfile = new InquirySenderProfile(
                command.companyName(),
                command.contactName(),
                command.email(),
                command.mobile(),
                command.whatsapp(),
                command.website(),
                command.countryCode());

        return writeTransactions.required(() -> {
            Long resolvedCategoryId = command.productCategoryId();
            if (command.productId() != null) {
                ProductDto lockedProduct = Optional.ofNullable(
                                productApi.lockProducts(List.of(command.productId())).get(command.productId()))
                        .orElseThrow(() -> new InvalidParameterException("产品不存在：" + command.productId()));
                if (resolvedCategoryId == null) {
                    resolvedCategoryId = lockedProduct.categoryId();
                }
            }

            InquiryClassificationResult classification = inquiryClassifier.classify(new InquiryClassifyContext(
                    source.name(),
                    command.subject(),
                    command.content(),
                    senderProfile.companyName(),
                    senderProfile.contactName(),
                    senderProfile.email(),
                    senderProfile.mobile(),
                    senderProfile.whatsapp(),
                    senderProfile.website(),
                    senderProfile.countryCode(),
                    command.productId(),
                    resolvedCategoryId,
                    command.expectedQuantity()));

            Instant now = clock.instant();
            InquiryAssignment assignment = assignmentResolver.resolveInitialAssignment(
                    source,
                    classification.grade(),
                    senderProfile,
                    command.productId(),
                    resolvedCategoryId,
                    command.ownerUserId(),
                    now);

            Inquiry inquiry = Inquiry.create(
                    source,
                    command.subject(),
                    command.content(),
                    senderProfile,
                    command.productId(),
                    resolvedCategoryId,
                    command.expectedQuantity(),
                    classification.grade(),
                    classification.reason(),
                    assignment);

            return inquiryRepository.create(inquiry, operatorResolver.resolve(), now);
        });
    }

    /** 业务员或主管修改询盘分级建议。 */
    public void classifyInquiry(long id, String gradeCode, String reason) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        InquiryGrade newGrade = InquiryGrade.fromCode(gradeCode);
        writeTransactions.required(() -> {
            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            accessAuthorizer.checkWritable(inquiry, PERM_INQUIRY_CLASSIFY);
            inquiry.reclassify(newGrade, reason);
            if (!inquiry.changes().isEmpty()) {
                if (!inquiryRepository.update(inquiry, operatorResolver.resolve(), clock.instant())) {
                    throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND);
                }
            }
        });
    }

    /** 主管手动分配或重新分配询盘负责人。 */
    public void assignInquiry(long id, long targetOwnerUserId) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        if (targetOwnerUserId <= 0L) {
            throw new InvalidParameterException("targetOwnerUserId 必须大于 0");
        }
        var targetOwner = accessAuthorizer.validateActiveOwner(targetOwnerUserId);
        writeTransactions.required(() -> {
            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            accessAuthorizer.checkWritable(inquiry, PERM_INQUIRY_ASSIGN);
            Instant now = clock.instant();
            inquiry.assignTo(targetOwner.ownerUserId(), targetOwner.deptId(), now);
            if (!inquiryRepository.update(inquiry, operatorResolver.resolve(), now)) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND);
            }
        });
    }

    /**
     * 业务员从待领询盘池抢单：
     * 校验本人名下未回复已分配询盘数不超过上限（20 条），并使用条件更新防止并发重复抢单。
     */
    public void claimInquiry(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        var current = accessAuthorizer.resolveCurrentActiveUser();
        writeTransactions.required(() -> {
            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            if (inquiry.status() != InquiryStatus.PENDING_ASSIGN || inquiry.ownerUserId() != null) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_PENDING_CANNOT_CLAIM);
            }
            long pendingCount = inquiryRepository.countPendingReplyByOwner(current.ownerUserId());
            if (pendingCount >= MAX_PENDING_REPLY_INQUIRIES_PER_USER) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_CLAIM_LIMIT_EXCEEDED);
            }
            Instant now = clock.instant();
            Instant slaDeadline = now.plus(InquiryAssignment.DEFAULT_SLA_DURATION);
            boolean claimed = inquiryRepository.claimPendingInquiryConditionally(
                    id,
                    current.ownerUserId(),
                    current.deptId(),
                    now,
                    slaDeadline,
                    operatorResolver.resolve(),
                    now);
            if (!claimed) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_PENDING_CANNOT_CLAIM);
            }
        });
    }

    /** 业务员登记发出首次回复，记录 first_reply_at 并推进状态至已回复（4）。 */
    public void recordFirstReply(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            accessAuthorizer.checkWritable(inquiry, PERM_INQUIRY_REPLY);
            Instant now = clock.instant();
            inquiry.recordFirstReply(now);
            if (!inquiryRepository.update(inquiry, operatorResolver.resolve(), now)) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND);
            }
        });
    }

    /** 一键将询盘转化为外贸线索（同事务调用 LeadApi#createLead 并锁定询盘为已转化）。 */
    public long convertToLead(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return writeTransactions.required(() -> {
            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            accessAuthorizer.checkWritable(inquiry, PERM_INQUIRY_CONVERT);
            inquiry.status().assertConvertible(inquiry.ownerUserId());

            String leadName = inquiry.senderProfile().resolveLeadNameOrDefault(inquiry.subject());
            long leadId = leadApi.createLead(new LeadCreateDto(
                    leadName,
                    inquiry.contactName(),
                    null,
                    inquiry.email(),
                    inquiry.mobile(),
                    inquiry.whatsapp(),
                    inquiry.website(),
                    inquiry.countryCode(),
                    inquiry.source().name(),
                    inquiry.subject(),
                    inquiry.ownerUserId(),
                    null,
                    inquiry.content()));

            Instant now = clock.instant();
            inquiry.markConvertedToLead(leadId, now);
            if (!inquiryRepository.update(inquiry, operatorResolver.resolve(), now)) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND);
            }
            return leadId;
        });
    }

    /** 将询盘关联到已有私海客户（同事务推进客户最近跟进时间并锁定询盘为已转化）。 */
    public void linkToCustomer(long id, long customerId) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        writeTransactions.required(() -> {
            // 加锁顺序：先锁客户行、再锁询盘行，与客户删除、合并（先锁客户行、再处理其名下询盘）保持一致，避免互相等锁
            CustomerDto customer = customerApi.lockCustomer(customerId)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_CUSTOMER_IN_POOL_CANNOT_LINK));
            if (customer.ownerUserId() == null) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_CUSTOMER_IN_POOL_CANNOT_LINK);
            }

            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            accessAuthorizer.checkWritable(inquiry, PERM_INQUIRY_CONVERT);
            inquiry.status().assertConvertible(inquiry.ownerUserId());

            Instant now = clock.instant();
            customerApi.recordCustomerFollowUp(customerId, now);
            inquiry.markLinkedToCustomer(customerId, now);
            if (!inquiryRepository.update(inquiry, operatorResolver.resolve(), now)) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND);
            }
        });
    }

    /** 主管解除已转化询盘的线索或客户关联关系。 */
    public void unlinkInquiry(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            accessAuthorizer.checkWritable(inquiry, PERM_INQUIRY_UNLINK);
            inquiry.unlinkConversion();
            if (!inquiryRepository.update(inquiry, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND);
            }
        });
    }

    /** 标记询盘为忽略（垃圾/推销，必填忽略原因）。 */
    public void ignoreInquiry(long id, String ignoreReason) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            accessAuthorizer.checkWritable(inquiry, PERM_INQUIRY_IGNORE);
            inquiry.markIgnored(ignoreReason);
            if (!inquiryRepository.update(inquiry, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND);
            }
        });
    }

    /** 恢复已忽略的询盘。 */
    public void restoreInquiry(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            accessAuthorizer.checkWritable(inquiry, PERM_INQUIRY_RESTORE);
            inquiry.restoreFromIgnored();
            if (!inquiryRepository.update(inquiry, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND);
            }
        });
    }

    /** 逻辑删除未转化询盘。 */
    public void deleteInquiry(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Inquiry inquiry = inquiryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
            accessAuthorizer.checkWritable(inquiry, PERM_INQUIRY_DELETE);
            inquiry.status().assertDeletable();
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!inquiryRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND);
            }
        });
    }

    /** 查询单条询盘详情。 */
    @Transactional(readOnly = true)
    public InquiryView getInquiry(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        InquiryView view = inquiryQueries.getInquiry(id)
                .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
        accessAuthorizer.checkReadable(view, PERM_INQUIRY_QUERY);
        return enrichOwnerNames(List.of(view)).getFirst();
    }

    /** 分页查询询盘列表（当 pendingPool 为 true 时查询公共待领抢单池）。 */
    @Transactional(readOnly = true)
    public InquiryPageView getInquiryPage(InquiryPageQuery query) {
        InquiryPageQuery effective = query == null ? InquiryPageQuery.defaultQuery() : query;
        if (effective.status() != null) {
            InquiryStatus.fromCode(effective.status());
        }
        if (effective.grade() != null) {
            InquiryGrade.fromCode(effective.grade());
        }
        InquiryPageView page = effective.pendingPool()
                ? inquiryQueries.getPendingPoolPage(effective)
                : inquiryQueries.getInquiryPage(effective);
        if (page.items().isEmpty()) {
            return page;
        }
        return new InquiryPageView(page.total(), enrichOwnerNames(page.items()));
    }

    /** 供跨模块 InquiryApi 按主键查询未删除询盘。 */
    @Transactional(readOnly = true)
    public Optional<InquiryView> getInquiryRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return inquiryQueries.getInquiry(id);
    }

    /** 供跨模块 InquiryApi 汇总指定时间区间内新建的询盘（供看板统计，受当前用户数据范围约束）。 */
    @Transactional(readOnly = true)
    public InquiryStatisticsView getStatisticsRaw(Instant startTime, Instant endTime) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new InvalidParameterException("统计时间区间无效：startTime 必须早于 endTime");
        }
        InquiryStatisticsView statistics = inquiryQueries.getStatistics(startTime, endTime);
        if (statistics.repliedCount() <= 0L) {
            return statistics;
        }
        // 平均首响时长（工作时间）：逐条按负责人当时的班次截取工作日内的秒数再求平均
        List<InquiryFirstReplyView> firstReplies = inquiryQueries.listFirstReplies(startTime, endTime);
        if (firstReplies.isEmpty()) {
            return statistics;
        }
        Set<Long> ownerIds = new HashSet<>();
        for (InquiryFirstReplyView reply : firstReplies) {
            if (reply.ownerUserId() != null) {
                ownerIds.add(reply.ownerUserId());
            }
        }
        WorkSchedule globalSchedule = onlineStatusApi.getGlobalWorkSchedule();
        // 负责人已删除的询盘查不到个人作息，按全局作息计算
        Map<Long, WorkSchedule> schedules = onlineStatusApi.getWorkSchedules(ownerIds);
        long totalWorkingSeconds = 0L;
        for (InquiryFirstReplyView reply : firstReplies) {
            WorkSchedule schedule = reply.ownerUserId() == null
                    ? globalSchedule
                    : schedules.getOrDefault(reply.ownerUserId(), globalSchedule);
            totalWorkingSeconds += schedule.workingSecondsBetween(reply.createTime(), reply.firstReplyAt());
        }
        BigDecimal averageWorkingSeconds = BigDecimal.valueOf(totalWorkingSeconds)
                .divide(BigDecimal.valueOf(firstReplies.size()), 3, RoundingMode.HALF_UP);
        return statistics.withWorkingTimeAverage(averageWorkingSeconds, firstReplies.size());
    }

    private List<InquiryView> enrichOwnerNames(List<InquiryView> views) {
        Set<Long> ownerIds = views.stream()
                .map(InquiryView::ownerUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> userNames = ownerIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(ownerIds).stream()
                .collect(Collectors.toMap(UserDto::id, UserDto::nickname));
        return views.stream()
                .map(v -> v.ownerUserId() == null ? v : v.withOwnerUserName(userNames.get(v.ownerUserId())))
                .toList();
    }
}
