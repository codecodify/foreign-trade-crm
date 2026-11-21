package com.codecodify.crm.core.modules.customer.transfer.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerOwnerRecordPort;
import com.codecodify.crm.core.modules.customer.pool.domain.model.OwnerActionType;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.ContactRepository;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.CustomerMergeCommand;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberAddCommand;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberDto;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 主管客户合并应用服务：
 * 按客户 ID 升序加行锁防止并发反向合并死锁，强制校验保留较早创建的记录为主客户，
 * 同事务完成空白字段补齐、标签与等级合并、联系人与协作成员迁移、下游单据归并回调及源客户逻辑删除。
 */
@Service
@RequiredArgsConstructor
public class CustomerMergeService {

    private static final String PERM_CUSTOMER_MERGE = "customer:customer:merge";

    private final CustomerRepository customerRepository;
    private final ContactRepository contactRepository;
    private final CustomerOwnerRecordPort ownerRecordPort;
    private final CustomerOwnershipAuthorizer ownershipAuthorizer;
    private final DataPermissionApi dataPermissionApi;
    private final List<CustomerHandoverParticipant> handoverParticipants;
    private final CustomerAuditOperatorResolver operatorResolver;
    private final CustomerWriteTransactions writeTransactions;
    private final Clock clock;

    /** 将重复源客户（sourceCustomerId）不可逆地合并入保留主客户（targetCustomerId）。 */
    public void mergeCustomers(CustomerMergeCommand command) {
        Objects.requireNonNull(command, "CustomerMergeCommand 不能为空");
        long sourceId = command.sourceCustomerId();
        long targetId = command.targetCustomerId();
        if (sourceId == targetId) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_MERGE_SAME_ID);
        }

        writeTransactions.required(() -> {
            // 严格按客户 ID 升序加 FOR UPDATE 行锁，防止 A->B 与 B->A 并发合并死锁
            long firstId = Math.min(sourceId, targetId);
            long secondId = Math.max(sourceId, targetId);
            Customer first = customerRepository.lockById(firstId)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
            Customer second = customerRepository.lockById(secondId)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));

            Customer target = firstId == targetId ? first : second;
            Customer source = firstId == sourceId ? first : second;

            ownershipAuthorizer.assertOwnerOrSupervisorScope(target, PERM_CUSTOMER_MERGE);
            ownershipAuthorizer.assertOwnerOrSupervisorScope(source, PERM_CUSTOMER_MERGE);

            target.mergeFrom(source);

            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            if (!customerRepository.updateMergedTarget(target, operator, now)) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
            }

            // 迁移源客户名下联系人：若主客户原本已有未删除联系人，则源客户迁移过来的联系人置 primary_contact = false
            boolean targetHasContacts = contactRepository.existsActiveByCustomerIdForUpdate(targetId);
            contactRepository.migrateContactsToTargetCustomer(sourceId, targetId, targetHasContacts, operator, now);

            // 合并源客户的协作成员（若同一员工在两边均有成员记录，取较高权限级别 10），并清空源客户成员
            mergeCollaborationMembers(source, target);

            // 回调下游模块归并关联单据
            for (CustomerHandoverParticipant participant : handoverParticipants) {
                participant.onCustomerMerged(sourceId, targetId, target.ownerUserId(), target.deptId());
            }

            // 逻辑删除被合并的源客户并写入 action_type = 7（客户合并）归属流水
            if (!customerRepository.delete(sourceId, operator, now)) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
            }
            String reason = command.reason() != null
                    ? command.reason()
                    : "合并自客户 ID: " + sourceId;
            ownerRecordPort.appendRecord(
                    targetId,
                    OwnerActionType.MERGE.code(),
                    source.ownerUserId(),
                    target.ownerUserId(),
                    operator,
                    reason,
                    now);
        });
    }

    private void mergeCollaborationMembers(Customer source, Customer target) {
        long sourceId = source.persistedId();
        long targetId = target.persistedId();
        Map<Long, Integer> targetLevels = dataPermissionApi.getMembers(
                        CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER, targetId)
                .stream()
                .collect(Collectors.toMap(BizMemberDto::userId, BizMemberDto::permissionLevel, Math::min));

        for (BizMemberDto sourceMember : dataPermissionApi.getMembers(
                CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER, sourceId)) {
            long memberUserId = sourceMember.userId();
            if (!Objects.equals(memberUserId, target.ownerUserId())) {
                Integer existingLevel = targetLevels.get(memberUserId);
                int mergedLevel = existingLevel == null
                        ? sourceMember.permissionLevel()
                        : Math.min(existingLevel, sourceMember.permissionLevel());
                if (existingLevel == null || mergedLevel < existingLevel) {
                    dataPermissionApi.addMember(new BizMemberAddCommand(
                            CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER,
                            targetId,
                            memberUserId,
                            mergedLevel));
                }
            }
            dataPermissionApi.removeMember(
                    CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER, sourceId, memberUserId);
        }
    }
}
