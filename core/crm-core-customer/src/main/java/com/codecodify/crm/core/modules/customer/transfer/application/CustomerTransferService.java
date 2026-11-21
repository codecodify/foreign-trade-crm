package com.codecodify.crm.core.modules.customer.transfer.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerOwnerRecordPort;
import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;
import com.codecodify.crm.core.modules.customer.pool.domain.model.OwnerActionType;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.CustomerTransferCommand;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.TeamMemberAddCommand;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberAddCommand;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 客户转移应用服务：支持单条或批量将私海客户转移给新负责人，
 * 同事务处理接收人额度校验、原负责人协作权限留存、归属流水记录以及跨模块下游单据同步回调。
 */
@Service
@RequiredArgsConstructor
public class CustomerTransferService {

    public static final int MAX_TRANSFER_BATCH_SIZE = 100;
    private static final String PERM_CUSTOMER_TRANSFER = "customer:customer:transfer";

    private final CustomerRepository customerRepository;
    private final CustomerOwnerRecordPort ownerRecordPort;
    private final CustomerOwnershipAuthorizer ownershipAuthorizer;
    private final DataPermissionApi dataPermissionApi;
    private final List<CustomerHandoverParticipant> handoverParticipants;
    private final CustomerAuditOperatorResolver operatorResolver;
    private final CustomerWriteTransactions writeTransactions;
    private final Clock clock;

    /** 单个或批量转移私海客户负责人。 */
    public void transferCustomers(CustomerTransferCommand command) {
        Objects.requireNonNull(command, "CustomerTransferCommand 不能为空");
        List<Long> sortedIds = command.customerIds().stream()
                .distinct()
                .sorted()
                .toList();
        if (sortedIds.size() > MAX_TRANSFER_BATCH_SIZE) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_TRANSFER_BATCH_TOO_LARGE);
        }
        var targetOwner = ownershipAuthorizer.resolveActiveTargetOwner(command.targetOwnerUserId());

        writeTransactions.required(() -> {
            CustomerPoolPolicy policy = ownershipAuthorizer.lockPolicy();
            List<Customer> lockedCustomers = new ArrayList<>(sortedIds.size());
            int quotaDelta = 0;
            for (Long customerId : sortedIds) {
                Customer customer = customerRepository.lockById(customerId)
                        .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
                ownershipAuthorizer.assertOwnerOrSupervisorScope(customer, PERM_CUSTOMER_TRANSFER);
                if (Objects.equals(customer.ownerUserId(), targetOwner.ownerUserId())) {
                    throw new BusinessException(CustomerErrorCodes.CUSTOMER_TRANSFER_SAME_OWNER);
                }
                if (policy.dealCountInLimit() || !customer.dealStatus()) {
                    quotaDelta++;
                }
                lockedCustomers.add(customer);
            }
            ownershipAuthorizer.validateOwnerQuotaWithPolicy(policy, targetOwner.ownerUserId(), quotaDelta);

            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            String reason = command.reason() != null ? command.reason() : "客户转移";

            for (Customer customer : lockedCustomers) {
                long customerId = customer.persistedId();
                Long oldOwnerId = customer.ownerUserId();

                // 若新负责人原本在该客户的协作成员列表中，先移除其成员记录避免与主表负责人重复
                dataPermissionApi.removeMember(
                        CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER, customerId, targetOwner.ownerUserId());

                customer.transferTo(targetOwner.ownerUserId(), targetOwner.deptId(), now);
                if (!customerRepository.transferOwner(customer, operator, now)) {
                    throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
                }

                if (oldOwnerId != null) {
                    applyOldOwnerStrategy(customerId, oldOwnerId, command);
                }
                ownerRecordPort.appendRecord(
                        customerId,
                        OwnerActionType.TRANSFER.code(),
                        oldOwnerId,
                        targetOwner.ownerUserId(),
                        operator,
                        reason,
                        now);
                notifyHandoverParticipants(
                        customerId, oldOwnerId, targetOwner.ownerUserId(), targetOwner.deptId(), command);
            }
        });
    }

    private void applyOldOwnerStrategy(long customerId, long oldOwnerId, CustomerTransferCommand command) {
        switch (command.oldOwnerPermissionStrategy()) {
            case REMOVE -> dataPermissionApi.removeMember(
                    CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER, customerId, oldOwnerId);
            case READ_ONLY -> dataPermissionApi.addMember(new BizMemberAddCommand(
                    CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER,
                    customerId,
                    oldOwnerId,
                    TeamMemberAddCommand.LEVEL_READ_ONLY));
            case READ_WRITE -> dataPermissionApi.addMember(new BizMemberAddCommand(
                    CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER,
                    customerId,
                    oldOwnerId,
                    TeamMemberAddCommand.LEVEL_READ_WRITE));
        }
    }

    private void notifyHandoverParticipants(
            long customerId,
            Long oldOwnerId,
            long newOwnerId,
            Long newDeptId,
            CustomerTransferCommand command) {
        if (command.cascadeBizTypes().isEmpty() || handoverParticipants.isEmpty()) {
            return;
        }
        for (CustomerHandoverParticipant participant : handoverParticipants) {
            String type = participant.bizType();
            if (type != null && command.cascadeBizTypes().contains(type.trim().toLowerCase(Locale.ROOT))) {
                participant.onCustomerTransferred(customerId, oldOwnerId, newOwnerId, newDeptId);
            }
        }
    }
}
