package com.codecodify.crm.core.modules.mail.mailbox.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.ContactDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupCheckQuery;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupMatchDto;
import com.codecodify.crm.core.modules.inquiry.api.InquiryApi;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryDto;
import com.codecodify.crm.core.modules.mail.MailErrorCodes;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessageView;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 邮件与客户、联系人、询盘关联匹配与数据权限校验协作组件（包内可见）。
 */
@Component
@RequiredArgsConstructor
class MailCustomerMatcher {

    private static final Logger LOG = System.getLogger(MailCustomerMatcher.class.getName());
    private static final String BIZ_CUSTOMER = "customer";
    private static final String BIZ_INQUIRY = "inquiry";
    private static final String PERM_CUSTOMER_QUERY = "customer:customer:query";
    private static final String PERM_POOL_QUERY = "customer:pool:query";
    private static final String PERM_INQUIRY_QUERY = "inquiry:inquiry:query";

    private final CustomerApi customerApi;
    private final ContactApi contactApi;
    private final InquiryApi inquiryApi;
    private final DataPermissionApi dataPermissionApi;
    private final PermissionChecker permissionChecker;

    record ResolvedTargets(Long customerId, Long contactId, Long inquiryId) {
    }

    record SyncMatch(Long customerId, Long contactId, Long customerOwnerUserId) {
        static final SyncMatch EMPTY = new SyncMatch(null, null, null);
    }

    /** 校验当前登录用户对客户 360 的只读权限。 */
    CustomerDto requireReadableCustomer(long customerId) {
        CustomerDto customer = customerApi.getCustomer(customerId)
                .orElseThrow(() -> new BusinessException(MailErrorCodes.MAIL_TARGET_NOT_FOUND));
        checkCustomerRead(customer);
        return customer;
    }

    /** 校验当前登录用户对询盘详情的只读权限。 */
    InquiryDto requireReadableInquiry(long inquiryId) {
        InquiryDto inquiry = inquiryApi.getInquiry(inquiryId)
                .orElseThrow(() -> new BusinessException(MailErrorCodes.MAIL_TARGET_NOT_FOUND));
        if (inquiry.ownerUserId() != null) {
            dataPermissionApi.checkReadPermission(
                    new ResourcePermissionContext(BIZ_INQUIRY, inquiry.id(), inquiry.ownerUserId(), inquiry.deptId()),
                    PERM_INQUIRY_QUERY);
        } else if (!permissionChecker.hasPermission(PERM_INQUIRY_QUERY)) {
            throw new AccessDeniedException("缺少询盘查看权限：" + PERM_INQUIRY_QUERY);
        }
        return inquiry;
    }

    /**
     * 发信前校验：
     * 1) 若指定 inquiryId / customerId / contactId，校验记录是否存在、可读及归属关系；
     * 2) 校验收件人邮箱是否撞单归属其他业务员私海且当前用户无读权限（有撞单冲突时直接拒绝）；
     * 3) 若未显式传 customerId，自动尝试匹配当前用户有权访问的客户与联系人。
     */
    ResolvedTargets resolveForOutbound(
            long currentUserId,
            String toAddress,
            Long requestedCustomerId,
            Long requestedContactId,
            Long requestedInquiryId) {
        Long inquiryId = null;
        Long customerId = requestedCustomerId;
        Long contactId = requestedContactId;

        if (requestedInquiryId != null) {
            InquiryDto inquiry = requireReadableInquiry(requestedInquiryId);
            inquiryId = inquiry.id();
            if (customerId == null && inquiry.customerId() != null) {
                Optional<CustomerDto> linked = customerApi.getCustomer(inquiry.customerId());
                if (linked.isPresent() && canReadCustomer(linked.get())) {
                    customerId = linked.get().id();
                }
            }
        }

        if (customerId != null) {
            requireReadableCustomer(customerId);
            if (contactId != null) {
                contactApi.validateContactBelongsToCustomer(contactId, customerId);
            } else {
                contactId = findMatchingContactId(customerId, toAddress);
            }
        }

        List<CustomerDupMatchDto> matches = customerApi.checkDuplicates(
                new CustomerDupCheckQuery(null, null, toAddress, null, null, customerId));
        checkOutboundCollision(currentUserId, matches);

        if (customerId == null) {
            Optional<CustomerDto> matched = pickReadableMatch(currentUserId, matches);
            if (matched.isPresent()) {
                customerId = matched.get().id();
                if (contactId == null) {
                    contactId = findMatchingContactId(customerId, toAddress);
                }
            }
        }
        return new ResolvedTargets(customerId, contactId, inquiryId);
    }

    /** 收件同步时根据发件人邮箱匹配库内客户与联系人（优先匹配当前邮箱账号负责人的客户，其次公海或其他精确匹配）。 */
    SyncMatch matchEmailForSync(String senderEmail, long accountOwnerUserId) {
        if (senderEmail == null || senderEmail.isBlank()) {
            return SyncMatch.EMPTY;
        }
        List<CustomerDupMatchDto> matches = customerApi.checkDuplicates(
                new CustomerDupCheckQuery(null, null, senderEmail, null, null, null));
        if (matches.isEmpty()) {
            return SyncMatch.EMPTY;
        }
        Optional<CustomerDupMatchDto> chosen = selectBestSyncMatch(matches, accountOwnerUserId);
        if (chosen.isEmpty()) {
            return SyncMatch.EMPTY;
        }
        long customerId = chosen.get().customerId();
        Optional<CustomerDto> customerOpt = customerApi.getCustomer(customerId);
        if (customerOpt.isEmpty()) {
            return SyncMatch.EMPTY;
        }
        Long contactId = findMatchingContactId(customerId, senderEmail);
        return new SyncMatch(customerId, contactId, customerOpt.get().ownerUserId());
    }

    void recordFollowUpSafely(long customerId, Instant followUpTime) {
        if (customerId <= 0L || followUpTime == null) {
            return;
        }
        try {
            customerApi.recordCustomerFollowUp(customerId, followUpTime);
        } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "邮件更新客户最近跟进时间失败（customerId=" + customerId + "）：" + ex.getMessage());
        }
    }

    List<MailMessageView> enrichCustomerNames(List<MailMessageView> items) {
        if (items.isEmpty()) {
            return List.of();
        }
        Set<Long> customerIds = items.stream()
                .map(MailMessageView::customerId)
                .filter(id -> id != null && id > 0L)
                .collect(Collectors.toSet());
        if (customerIds.isEmpty()) {
            return items;
        }
        Map<Long, String> namesById = customerApi.getCustomers(customerIds).stream()
                .collect(Collectors.toMap(CustomerDto::id, CustomerDto::name, (a, _) -> a));
        return items.stream()
                .map(item -> item.customerId() != null && namesById.containsKey(item.customerId())
                        ? item.withCustomerName(namesById.get(item.customerId()))
                        : item)
                .toList();
    }

    private void checkCustomerRead(CustomerDto customer) {
        if (customer.ownerUserId() != null) {
            dataPermissionApi.checkReadPermission(
                    new ResourcePermissionContext(BIZ_CUSTOMER, customer.id(), customer.ownerUserId(), customer.deptId()),
                    PERM_CUSTOMER_QUERY);
            return;
        }
        if (!permissionChecker.hasPermission(PERM_CUSTOMER_QUERY)
                && !permissionChecker.hasPermission(PERM_POOL_QUERY)) {
            throw new AccessDeniedException("缺少公海或客户查看权限");
        }
    }

    private boolean canReadCustomer(CustomerDto customer) {
        try {
            checkCustomerRead(customer);
            return true;
        } catch (AccessDeniedException _) {
            return false;
        }
    }

    private void checkOutboundCollision(long currentUserId, List<CustomerDupMatchDto> matches) {
        for (CustomerDupMatchDto match : matches) {
            if (!match.exact()) {
                continue;
            }
            if (!"EMAIL".equals(match.matchedDimension()) && !"DOMAIN".equals(match.matchedDimension())) {
                continue;
            }
            if ("PRIVATE".equals(match.ownershipState())
                    && match.ownerUserId() != null
                    && !Objects.equals(match.ownerUserId(), currentUserId)) {
                Optional<CustomerDto> target = customerApi.getCustomer(match.customerId());
                if (target.isEmpty() || !canReadCustomer(target.get())) {
                    throw new BusinessException(MailErrorCodes.MAIL_CUSTOMER_COLLISION);
                }
            }
        }
    }

    private Optional<CustomerDto> pickReadableMatch(long currentUserId, List<CustomerDupMatchDto> matches) {
        List<CustomerDupMatchDto> emailExact = matches.stream()
                .filter(m -> m.exact() && "EMAIL".equals(m.matchedDimension()))
                .toList();
        Optional<CustomerDto> preferred = pickReadableFromList(currentUserId, emailExact);
        if (preferred.isPresent()) {
            return preferred;
        }
        List<CustomerDupMatchDto> domainExact = matches.stream()
                .filter(m -> m.exact() && "DOMAIN".equals(m.matchedDimension()))
                .toList();
        return pickReadableFromList(currentUserId, domainExact);
    }

    private Optional<CustomerDto> pickReadableFromList(long currentUserId, List<CustomerDupMatchDto> candidates) {
        for (CustomerDupMatchDto match : candidates) {
            if (Objects.equals(match.ownerUserId(), currentUserId)) {
                Optional<CustomerDto> dto = customerApi.getCustomer(match.customerId());
                if (dto.isPresent() && canReadCustomer(dto.get())) {
                    return dto;
                }
            }
        }
        for (CustomerDupMatchDto match : candidates) {
            Optional<CustomerDto> dto = customerApi.getCustomer(match.customerId());
            if (dto.isPresent() && canReadCustomer(dto.get())) {
                return dto;
            }
        }
        return Optional.empty();
    }

    private static Optional<CustomerDupMatchDto> selectBestSyncMatch(
            List<CustomerDupMatchDto> matches,
            long accountOwnerUserId) {
        List<CustomerDupMatchDto> emailExact = matches.stream()
                .filter(m -> m.exact() && "EMAIL".equals(m.matchedDimension()))
                .toList();
        if (!emailExact.isEmpty()) {
            return pickPreferredSyncCandidate(emailExact, accountOwnerUserId);
        }
        List<CustomerDupMatchDto> domainExact = matches.stream()
                .filter(m -> m.exact() && "DOMAIN".equals(m.matchedDimension()))
                .toList();
        if (!domainExact.isEmpty()) {
            return pickPreferredSyncCandidate(domainExact, accountOwnerUserId);
        }
        return Optional.empty();
    }

    private static Optional<CustomerDupMatchDto> pickPreferredSyncCandidate(
            List<CustomerDupMatchDto> candidates,
            long accountOwnerUserId) {
        for (CustomerDupMatchDto match : candidates) {
            if (Objects.equals(match.ownerUserId(), accountOwnerUserId)) {
                return Optional.of(match);
            }
        }
        for (CustomerDupMatchDto match : candidates) {
            if (match.ownerUserId() == null) {
                return Optional.of(match);
            }
        }
        return Optional.of(candidates.getFirst());
    }

    private Long findMatchingContactId(long customerId, String emailAddress) {
        if (emailAddress == null || emailAddress.isBlank()) {
            return null;
        }
        List<ContactDto> contacts = contactApi.getContactsByCustomerId(customerId);
        for (ContactDto contact : contacts) {
            if (contact.email() != null && contact.email().trim().equalsIgnoreCase(emailAddress.trim())) {
                return contact.id();
            }
        }
        return contacts.isEmpty() ? null : contacts.getFirst().id();
    }
}
