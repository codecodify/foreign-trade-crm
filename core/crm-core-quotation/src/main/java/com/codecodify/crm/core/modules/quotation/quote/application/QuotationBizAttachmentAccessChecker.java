package com.codecodify.crm.core.modules.quotation.quote.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.infra.api.file.BizAttachmentAccessChecker;
import com.codecodify.crm.core.modules.quotation.QuotationErrorCodes;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationView;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 报价单与 PI 附件（{@code bizType = "quotation"}）读写权限校验器。
 */
@Component
@RequiredArgsConstructor
class QuotationBizAttachmentAccessChecker implements BizAttachmentAccessChecker {

    private static final String PERM_QUOTATION_QUERY = "quotation:quotation:query";
    private static final String PERM_QUOTATION_UPDATE = "quotation:quotation:update";

    private final QuotationQueryPort quotationQueries;
    private final QuotationAccessAuthorizer accessAuthorizer;
    private final DataPermissionApi dataPermissionApi;

    @Override
    public String bizType() {
        return QuotationAccessAuthorizer.BIZ_TYPE_QUOTATION;
    }

    @Override
    public void checkRead(long bizId) {
        QuotationView quotation = quotationQueries.getQuotation(bizId)
                .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
        accessAuthorizer.checkReadable(quotation, PERM_QUOTATION_QUERY);
    }

    @Override
    public void checkWrite(long bizId) {
        QuotationView quotation = quotationQueries.getQuotation(bizId)
                .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_NOT_FOUND));
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        QuotationAccessAuthorizer.BIZ_TYPE_QUOTATION,
                        quotation.id(),
                        quotation.ownerUserId(),
                        quotation.deptId()),
                PERM_QUOTATION_UPDATE);
    }
}
