package com.codecodify.crm.core.modules.customer.transfer.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.TeamMemberAddCommand;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.TeamMemberView;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberAddCommand;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberDto;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 客户团队协作（共享客户成员）管理应用服务。
 */
@Service
@RequiredArgsConstructor
public class CustomerTeamService {

    private static final String PERM_CUSTOMER_QUERY = "customer:customer:query";
    private static final String PERM_CUSTOMER_UPDATE = "customer:customer:update";

    private final CustomerRepository customerRepository;
    private final CustomerQueryPort customerQueries;
    private final CustomerOwnershipAuthorizer ownershipAuthorizer;
    private final DataPermissionApi dataPermissionApi;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final CustomerWriteTransactions writeTransactions;

    /** 查询指定客户的当前负责人及全部协作成员列表。 */
    public List<TeamMemberView> listTeamMembers(long customerId) {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须为正整数");
        }
        CustomerView customer = customerQueries.getCustomer(customerId)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
        if (customer.ownerUserId() != null) {
            dataPermissionApi.checkReadPermission(
                    new ResourcePermissionContext(
                            CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER,
                            customer.id(),
                            customer.ownerUserId(),
                            customer.deptId()),
                    PERM_CUSTOMER_QUERY);
        }

        List<BizMemberDto> bizMembers = dataPermissionApi.getMembers(
                CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER, customerId);
        Set<Long> userIds = new HashSet<>();
        if (customer.ownerUserId() != null) {
            userIds.add(customer.ownerUserId());
        }
        for (BizMemberDto member : bizMembers) {
            userIds.add(member.userId());
        }
        if (userIds.isEmpty()) {
            return List.of();
        }

        Map<Long, UserDto> usersById = userApi.getUsers(userIds).stream()
                .collect(Collectors.toMap(UserDto::id, u -> u));
        Set<Long> deptIds = usersById.values().stream()
                .map(UserDto::deptId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> deptNamesById = deptIds.isEmpty()
                ? Map.of()
                : deptApi.getDepts(deptIds).stream()
                .collect(Collectors.toMap(DeptDto::id, DeptDto::name));

        List<TeamMemberView> result = new ArrayList<>();
        if (customer.ownerUserId() != null) {
            result.add(toMemberView(customer.ownerUserId(), 0, true, usersById, deptNamesById));
        }
        bizMembers.stream()
                .filter(m -> !Objects.equals(m.userId(), customer.ownerUserId()))
                .sorted(Comparator.comparingInt(BizMemberDto::permissionLevel)
                        .thenComparingLong(BizMemberDto::userId))
                .forEach(m -> result.add(
                        toMemberView(m.userId(), m.permissionLevel(), false, usersById, deptNamesById)));
        return List.copyOf(result);
    }

    /** 添加或更新客户协作成员（仅客户负责人或上级主管可操作，负责人本人无需重复添加为成员）。 */
    public void addTeamMember(TeamMemberAddCommand command) {
        Objects.requireNonNull(command, "TeamMemberAddCommand 不能为空");
        ownershipAuthorizer.validateActiveMemberUser(command.userId());
        writeTransactions.required(() -> {
            Customer customer = customerRepository.lockById(command.customerId())
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
            ownershipAuthorizer.assertOwnerOrSupervisorScope(customer, PERM_CUSTOMER_UPDATE);
            if (Objects.equals(customer.ownerUserId(), command.userId())) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_OWNER_CANNOT_BE_MEMBER);
            }
            dataPermissionApi.addMember(new BizMemberAddCommand(
                    CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER,
                    customer.persistedId(),
                    command.userId(),
                    command.permissionLevel()));
        });
    }

    /** 移除客户协作成员（仅客户负责人或上级主管可操作）。 */
    public void removeTeamMember(long customerId, long userId) {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须为正整数");
        }
        if (userId <= 0L) {
            throw new InvalidParameterException("userId 必须为正整数");
        }
        writeTransactions.required(() -> {
            Customer customer = customerRepository.lockById(customerId)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
            ownershipAuthorizer.assertOwnerOrSupervisorScope(customer, PERM_CUSTOMER_UPDATE);
            if (Objects.equals(customer.ownerUserId(), userId)) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_OWNER_CANNOT_BE_MEMBER);
            }
            dataPermissionApi.removeMember(
                    CustomerOwnershipAuthorizer.BIZ_TYPE_CUSTOMER,
                    customer.persistedId(),
                    userId);
        });
    }

    private static TeamMemberView toMemberView(
            long userId,
            int permissionLevel,
            boolean isOwner,
            Map<Long, UserDto> usersById,
            Map<Long, String> deptNamesById) {
        UserDto user = usersById.get(userId);
        Long deptId = user == null ? null : user.deptId();
        String deptName = deptId == null ? null : deptNamesById.get(deptId);
        return new TeamMemberView(
                userId,
                user == null ? null : user.username(),
                user == null ? null : user.nickname(),
                deptId,
                deptName,
                permissionLevel,
                isOwner);
    }
}
