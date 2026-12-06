package com.codecodify.crm.core.modules.customer.transfer.application;

import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerOwnerRecordPort;
import com.codecodify.crm.core.modules.customer.pool.domain.model.OwnerActionType;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.handover.CustomerHandoverStrategy;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverParticipant;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverRequest;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * 员工离职交接时的私海客户参与者（包内可见）：
 * 支持“整体移交接收人”或“客户退回公海（关联进行中商机/报价/订单/回款/任务仍移交接收人）”，
 * 不受单次批量 100 条与私海库容上限阻塞，确保离职员工名下私海资产彻底交清。
 */
@Component
@RequiredArgsConstructor
class CustomerUserOffboardingParticipant implements UserOffboardingHandoverParticipant {

    private final CustomerRepository customerRepository;
    private final CustomerQueryPort customerQueries;
    private final CustomerOwnerRecordPort ownerRecordPort;
    private final DataPermissionApi dataPermissionApi;
    private final List<CustomerHandoverParticipant> customerHandoverParticipants;
    private final CustomerAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return "customer";
    }

    @Override
    public String displayName() {
        return "私海客户（含关联商机/报价/订单/回款）";
    }

    @Override
    public long countPendingAssets(long fromUserId) {
        return customerRepository.countActivePrivateByOwner(fromUserId, true);
    }

    @Override
    public UserOffboardingHandoverResult handover(UserOffboardingHandoverRequest request) {
        List<Long> customerIds = customerQueries.listActivePrivateByOwner(request.fromUserId()).stream()
                .map(CustomerView::id)
                .sorted()
                .toList();
        if (customerIds.isEmpty()) {
            return new UserOffboardingHandoverResult(bizType(), displayName(), 0L);
        }

        Instant now = clock.instant();
        long operator = operatorResolver.resolve();
        String reason = (request.reason() == null || request.reason().isBlank())
                ? "员工离职工作交接"
                : request.reason().trim();
        long transferred = 0L;

        for (Long customerId : customerIds) {
            Customer customer = customerRepository.lockById(customerId).orElse(null);
            if (customer == null || !Objects.equals(customer.ownerUserId(), request.fromUserId())) {
                continue;
            }
            if (request.customerStrategy() == CustomerHandoverStrategy.RETURN_TO_POOL) {
                if (customer.lockStatus()) {
                    customer.unlock();
                }
                customer.putBackToPool(reason, now);
                customerRepository.putBackToPool(customer, operator, now);
                dataPermissionApi.removeMember(
                        CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER, customerId, request.fromUserId());
                ownerRecordPort.appendRecord(
                        customerId,
                        OwnerActionType.PUT_BACK.code(),
                        request.fromUserId(),
                        null,
                        operator,
                        reason,
                        now);
            } else {
                dataPermissionApi.removeMember(
                        CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER, customerId, request.targetUserId());
                dataPermissionApi.removeMember(
                        CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER, customerId, request.fromUserId());
                customer.transferTo(request.targetUserId(), request.targetDeptId(), now);
                customerRepository.transferOwner(customer, operator, now);
                ownerRecordPort.appendRecord(
                        customerId,
                        OwnerActionType.TRANSFER.code(),
                        request.fromUserId(),
                        request.targetUserId(),
                        operator,
                        reason,
                        now);
            }
            for (CustomerHandoverParticipant participant : customerHandoverParticipants) {
                participant.onCustomerTransferred(
                        customerId, request.fromUserId(), request.targetUserId(), request.targetDeptId());
            }
            transferred++;
        }

        return new UserOffboardingHandoverResult(bizType(), displayName(), transferred);
    }
}
