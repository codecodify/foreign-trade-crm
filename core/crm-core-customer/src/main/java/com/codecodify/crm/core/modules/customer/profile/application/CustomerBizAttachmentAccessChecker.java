package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.infra.api.file.BizAttachmentAccessChecker;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 客户档案附件（{@code bizType = "customer"}）读写权限校验器。
 */
@Component
@RequiredArgsConstructor
class CustomerBizAttachmentAccessChecker implements BizAttachmentAccessChecker {

    private static final String PERM_CUSTOMER_UPDATE = "customer:customer:update";

    private final CustomerQueryPort customerQueries;
    private final CustomerAccessAuthorizer accessAuthorizer;
    private final DataPermissionApi dataPermissionApi;

    @Override
    public String bizType() {
        return CustomerAccessAuthorizer.BIZ_TYPE_CUSTOMER;
    }

    @Override
    public void checkRead(long bizId) {
        CustomerView customer = customerQueries.getCustomer(bizId)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
        accessAuthorizer.checkReadPermissionAndResolveLevel(customer);
    }

    @Override
    public void checkWrite(long bizId) {
        CustomerView customer = customerQueries.getCustomer(bizId)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
        if (customer.ownerUserId() == null) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_IN_POOL_READ_ONLY);
        }
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        CustomerAccessAuthorizer.BIZ_TYPE_CUSTOMER,
                        customer.id(),
                        customer.ownerUserId(),
                        customer.deptId()),
                PERM_CUSTOMER_UPDATE);
    }
}
