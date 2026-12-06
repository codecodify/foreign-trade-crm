package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.repository.InquiryRepository;
import com.codecodify.crm.core.modules.inquiry.support.audit.InquiryAuditOperatorResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * 客户合并时的询盘级联同步参与者（包内可见）：
 * 重复客户合并时，同事务把已关联到源客户的询盘改挂到保留主客户名下，负责人一并改为目标客户负责人，
 * 避免源客户被删除后这些询盘指向一条已不存在的客户。
 * 客户负责人转移时不处理：已关联客户的询盘已完成转化，不再随客户转移。
 */
@Component
@RequiredArgsConstructor
class InquiryCustomerHandoverParticipant implements CustomerHandoverParticipant {

    private final InquiryRepository inquiryRepository;
    private final InquiryAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return InquiryAccessAuthorizer.BIZ_TYPE_INQUIRY;
    }

    @Override
    public void onCustomerTransferred(long customerId, Long fromUserId, long toUserId, Long toDeptId) {
        // 已关联客户的询盘不随客户转移，这里不做任何处理
    }

    @Override
    public void onCustomerMerged(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId) {
        inquiryRepository.rebindCustomerInquiries(
                sourceCustomerId,
                targetCustomerId,
                targetOwnerUserId,
                targetDeptId,
                operatorResolver.resolve(),
                clock.instant());
    }
}
