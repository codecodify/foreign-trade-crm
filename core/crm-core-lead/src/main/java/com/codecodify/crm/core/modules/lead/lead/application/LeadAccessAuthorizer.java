package com.codecodify.crm.core.modules.lead.lead.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.lead.LeadErrorCodes;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadView;
import com.codecodify.crm.core.modules.lead.lead.domain.model.Lead;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * 线索负责人资格校验与行级读写权限守卫（包内可见）。
 */
@Component
@RequiredArgsConstructor
class LeadAccessAuthorizer {

    static final String BIZ_TYPE_LEAD = "lead";
    static final int ENABLED_STATUS = 0;

    private final CurrentUserAccessor currentUserAccessor;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final DataPermissionApi dataPermissionApi;

    record OwnerAssignment(long ownerUserId, Long deptId) {
    }

    /**
     * 解析并校验线索负责人及其归属部门处于启用状态：
     * 若未显式传入 requestedOwnerUserId，则默认取当前登录员工。
     */
    OwnerAssignment resolveAndValidateOwner(Long requestedOwnerUserId) {
        if (requestedOwnerUserId != null) {
            return validateActiveOwner(requestedOwnerUserId);
        }
        LoginUser current = currentUserAccessor.getCurrentUser()
                .filter(u -> !u.passwordChangeRequired())
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
        return validateActiveOwner(current.id());
    }

    OwnerAssignment validateActiveOwner(long ownerUserId) {
        UserDto user = userApi.getUser(ownerUserId)
                .filter(u -> u.status() == ENABLED_STATUS && u.deptId() != null)
                .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_OWNER_INVALID));
        DeptDto dept = deptApi.getDept(user.deptId())
                .filter(d -> d.status() == ENABLED_STATUS)
                .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_OWNER_INVALID));
        return new OwnerAssignment(user.id(), dept.id());
    }

    void checkReadable(LeadView lead, String requiredPermission) {
        dataPermissionApi.checkReadPermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_LEAD,
                        lead.id(),
                        lead.ownerUserId(),
                        lead.deptId()),
                requiredPermission);
    }

    void checkWritable(Lead lead, String requiredPermission) {
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_LEAD,
                        lead.persistedId(),
                        lead.ownerUserId(),
                        lead.deptId()),
                requiredPermission);
    }
}
