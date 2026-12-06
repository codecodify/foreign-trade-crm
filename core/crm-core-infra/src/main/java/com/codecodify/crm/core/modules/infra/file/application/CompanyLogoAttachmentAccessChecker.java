package com.codecodify.crm.core.modules.infra.file.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.infra.api.file.BizAttachmentAccessChecker;
import com.codecodify.crm.core.modules.infra.file.domain.model.FilePolicy;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * 企业单据抬头 Logo（{@code bizType = "company_logo"}）权限守卫：
 * 任意已登录且完成初始改密的员工可读取用于报价/PI 打印，上传与删除要求具备 {@code system:company:update}。
 */
@Component
@RequiredArgsConstructor
class CompanyLogoAttachmentAccessChecker implements BizAttachmentAccessChecker {

    private static final String PERM_COMPANY_UPDATE = "system:company:update";

    private final CurrentUserAccessor currentUserAccessor;
    private final PermissionChecker permissionChecker;

    @Override
    public String bizType() {
        return FilePolicy.COMPANY_LOGO_BIZ_TYPE;
    }

    @Override
    public void checkRead(long bizId) {
        if (bizId <= 0L) {
            throw new InvalidParameterException("bizId 必须大于 0");
        }
        currentUserAccessor.getCurrentUser()
                .filter(user -> !user.passwordChangeRequired())
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
    }

    @Override
    public void checkWrite(long bizId) {
        checkRead(bizId);
        if (!permissionChecker.hasPermission(PERM_COMPANY_UPDATE)) {
            throw new AccessDeniedException("缺少企业抬头维护权限：" + PERM_COMPANY_UPDATE);
        }
    }
}
