package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupCheckQuery;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupMatchDto;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryGrade;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquiryAssignment;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquirySenderProfile;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquirySource;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 询盘自动分配规则解析器（包内可见，对齐业务规则手册 §3.1）：
 * <ul>
 *     <li>人工手动录入（{@code MANUAL}）：直接分配给当前登录人（或显式指定的启用负责人）</li>
 *     <li>垃圾/推销询盘（{@code SPAM}）：不自动分配负责人，停留在“已分级”待人工处理</li>
 *     <li>自动来源优先级 1 — 老客优先（{@code OLD_CUSTOMER}）：发件人邮箱、网址或公司名精确命中私海客户时直接分给该老客户负责人</li>
 *     <li>自动来源优先级 2 — 按产品线（{@code PRODUCT_LINE}）：按意向产品或分类向上回溯产品线默认负责人</li>
 *     <li>默认归集：进入公共待领抢单池（{@code PENDING_ASSIGN}）</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
class InquiryAssignmentResolver {

    private final CustomerApi customerApi;
    private final ProductApi productApi;
    private final InquiryAccessAuthorizer accessAuthorizer;

    InquiryAssignment resolveInitialAssignment(
            InquirySource source,
            InquiryGrade grade,
            InquirySenderProfile senderProfile,
            Long productId,
            Long productCategoryId,
            Long requestedOwnerUserId,
            Instant now) {
        if (requestedOwnerUserId != null) {
            var owner = accessAuthorizer.validateActiveOwner(requestedOwnerUserId);
            return InquiryAssignment.assigned(owner.ownerUserId(), owner.deptId(), "MANUAL", now);
        }
        if (source.isManual()) {
            var current = accessAuthorizer.resolveCurrentActiveUser();
            return InquiryAssignment.assigned(current.ownerUserId(), current.deptId(), "MANUAL", now);
        }
        if (grade == InquiryGrade.SPAM) {
            return InquiryAssignment.unassigned();
        }

        // 优先级 1：老客优先（客户第一原则）
        Optional<InquiryAccessAuthorizer.OwnerAssignment> oldCustomerOwner =
                matchExistingPrivateCustomerOwner(senderProfile);
        if (oldCustomerOwner.isPresent()) {
            var owner = oldCustomerOwner.get();
            return InquiryAssignment.assigned(owner.ownerUserId(), owner.deptId(), "OLD_CUSTOMER", now);
        }

        // 优先级 2：按意向产品或产品分类回溯产品线默认负责人
        Optional<InquiryAccessAuthorizer.OwnerAssignment> productLineOwner =
                matchProductLineOwner(productId, productCategoryId);
        if (productLineOwner.isPresent()) {
            var owner = productLineOwner.get();
            return InquiryAssignment.assigned(owner.ownerUserId(), owner.deptId(), "PRODUCT_LINE", now);
        }

        // 未命中任何规则：进入待领询盘抢单池
        return InquiryAssignment.unassigned();
    }

    private Optional<InquiryAccessAuthorizer.OwnerAssignment> matchExistingPrivateCustomerOwner(
            InquirySenderProfile sender) {
        if (sender.companyName() == null
                && sender.website() == null
                && sender.email() == null
                && sender.mobile() == null
                && sender.whatsapp() == null) {
            return Optional.empty();
        }
        List<CustomerDupMatchDto> matches = customerApi.checkDuplicates(new CustomerDupCheckQuery(
                sender.companyName(),
                sender.website(),
                sender.email(),
                sender.mobile(),
                sender.whatsapp(),
                null));
        for (CustomerDupMatchDto match : matches) {
            if (match.exact() && match.ownerUserId() != null) {
                var activeOwner = accessAuthorizer.tryValidateActiveOwner(match.ownerUserId());
                if (activeOwner.isPresent()) {
                    return activeOwner;
                }
            }
        }
        return Optional.empty();
    }

    private Optional<InquiryAccessAuthorizer.OwnerAssignment> matchProductLineOwner(
            Long productId,
            Long productCategoryId) {
        Long effectiveCategoryId = productCategoryId;
        if (effectiveCategoryId == null && productId != null) {
            effectiveCategoryId = productApi.getProduct(productId)
                    .map(ProductDto::categoryId)
                    .orElse(null);
        }
        if (effectiveCategoryId == null) {
            return Optional.empty();
        }
        return productApi.resolveCategoryOwnerUserId(effectiveCategoryId)
                .flatMap(accessAuthorizer::tryValidateActiveOwner);
    }
}
