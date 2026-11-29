package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryView;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.Inquiry;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 询盘负责人有效性校验与行级读写权限守卫（包内可见）。
 */
@Component
@RequiredArgsConstructor
class InquiryAccessAuthorizer {

    static final String BIZ_TYPE_INQUIRY = "inquiry";
    static final int ENABLED_STATUS = 0;

    private final CurrentUserAccessor currentUserAccessor;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final DataPermissionApi dataPermissionApi;
    private final PermissionChecker permissionChecker;

    record OwnerAssignment(long ownerUserId, Long deptId) {
    }

    OwnerAssignment resolveCurrentActiveUser() {
        LoginUser current = currentUserAccessor.getCurrentUser()
                .filter(u -> !u.passwordChangeRequired())
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
        return validateActiveOwner(current.id());
    }

    OwnerAssignment validateActiveOwner(long ownerUserId) {
        return tryValidateActiveOwner(ownerUserId)
                .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_OWNER_INVALID));
    }

    Optional<OwnerAssignment> tryValidateActiveOwner(Long ownerUserId) {
        if (ownerUserId == null || ownerUserId <= 0L) {
            return Optional.empty();
        }
        return userApi.getUser(ownerUserId)
                .filter(u -> u.status() == ENABLED_STATUS && u.deptId() != null)
                .flatMap(user -> deptApi.getDept(user.deptId())
                        .filter(d -> d.status() == ENABLED_STATUS)
                        .map(dept -> new OwnerAssignment(user.id(), dept.id())));
    }

    void checkReadable(InquiryView inquiry, String requiredPermission) {
        if (inquiry.ownerUserId() != null) {
            dataPermissionApi.checkReadPermission(
                    new ResourcePermissionContext(
                            BIZ_TYPE_INQUIRY,
                            inquiry.id(),
                            inquiry.ownerUserId(),
                            inquiry.deptId()),
                    requiredPermission);
            return;
        }
        if (!permissionChecker.hasPermission(requiredPermission)) {
            throw new AccessDeniedException("缺少询盘查看权限：" + requiredPermission);
        }
    }

    void checkWritable(Inquiry inquiry, String requiredPermission) {
        if (inquiry.ownerUserId() != null) {
            dataPermissionApi.checkWritePermission(
                    new ResourcePermissionContext(
                            BIZ_TYPE_INQUIRY,
                            inquiry.persistedId(),
                            inquiry.ownerUserId(),
                            inquiry.deptId()),
                    requiredPermission);
            return;
        }
        if (!permissionChecker.hasPermission(requiredPermission)) {
            throw new AccessDeniedException("缺少询盘操作权限：" + requiredPermission);
        }
    }
}
