package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.infra.api.file.BizAttachmentAccessChecker;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * 询盘附件（{@code bizType = "inquiry"}）读写权限校验器。
 */
@Component
@RequiredArgsConstructor
class InquiryBizAttachmentAccessChecker implements BizAttachmentAccessChecker {

    private static final String PERM_INQUIRY_QUERY = "inquiry:inquiry:query";
    private static final String PERM_INQUIRY_REPLY = "inquiry:inquiry:reply";
    private static final String PERM_INQUIRY_CREATE = "inquiry:inquiry:create";

    private final InquiryQueryPort inquiryQueries;
    private final InquiryAccessAuthorizer accessAuthorizer;
    private final DataPermissionApi dataPermissionApi;
    private final PermissionChecker permissionChecker;

    @Override
    public String bizType() {
        return InquiryAccessAuthorizer.BIZ_TYPE_INQUIRY;
    }

    @Override
    public void checkRead(long bizId) {
        InquiryView inquiry = inquiryQueries.getInquiry(bizId)
                .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
        accessAuthorizer.checkReadable(inquiry, PERM_INQUIRY_QUERY);
    }

    @Override
    public void checkWrite(long bizId) {
        InquiryView inquiry = inquiryQueries.getInquiry(bizId)
                .orElseThrow(() -> new BusinessException(InquiryErrorCodes.INQUIRY_NOT_FOUND));
        if (inquiry.ownerUserId() != null) {
            dataPermissionApi.checkWritePermission(
                    new ResourcePermissionContext(
                            InquiryAccessAuthorizer.BIZ_TYPE_INQUIRY,
                            inquiry.id(),
                            inquiry.ownerUserId(),
                            inquiry.deptId()),
                    PERM_INQUIRY_REPLY);
            return;
        }
        if (!permissionChecker.hasPermission(PERM_INQUIRY_CREATE)) {
            throw new AccessDeniedException("缺少待分配询盘附件操作权限：" + PERM_INQUIRY_CREATE);
        }
    }
}
