package com.codecodify.crm.core.modules.order.contract.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.infra.api.file.BizAttachmentAccessChecker;
import com.codecodify.crm.core.modules.order.OrderErrorCodes;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderView;
import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 销售订单附件（{@code bizType = "order"}）读写权限校验器。
 */
@Component
@RequiredArgsConstructor
class OrderBizAttachmentAccessChecker implements BizAttachmentAccessChecker {

    private static final String PERM_ORDER_QUERY = "order:order:query";
    private static final String PERM_ORDER_UPDATE = "order:order:update";

    private final OrderQueryPort orderQueries;
    private final OrderAccessAuthorizer accessAuthorizer;
    private final DataPermissionApi dataPermissionApi;

    @Override
    public String bizType() {
        return OrderAccessAuthorizer.BIZ_TYPE_ORDER;
    }

    @Override
    public void checkRead(long bizId) {
        OrderView order = orderQueries.getOrder(bizId)
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
        accessAuthorizer.checkReadable(order, PERM_ORDER_QUERY);
    }

    @Override
    public void checkWrite(long bizId) {
        OrderView order = orderQueries.getOrder(bizId)
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        OrderAccessAuthorizer.BIZ_TYPE_ORDER,
                        order.id(),
                        order.ownerUserId(),
                        order.deptId()),
                PERM_ORDER_UPDATE);
    }
}
