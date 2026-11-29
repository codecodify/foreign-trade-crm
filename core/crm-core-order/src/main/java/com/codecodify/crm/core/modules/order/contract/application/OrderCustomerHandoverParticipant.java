package com.codecodify.crm.core.modules.order.contract.application;

import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.order.contract.domain.repository.OrderRepository;
import com.codecodify.crm.core.modules.order.support.audit.OrderAuditOperatorResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * 客户转移与合并时的销售订单级联同步参与者（包内可见，对齐业务规则手册 §3.9 与 §3.10）：
 * <ul>
 *     <li>客户负责人转移且勾选了 {@code "order"} 时：同事务移交该客户名下原负责人的进行中销售订单；
 *     交接前已审批通过的订单保留原业绩归属人与原业绩归属部门，仅更新日常处理人</li>
 *     <li>重复客户合并时：同事务将被合并源客户名下的销售订单归并到保留主客户名下</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
class OrderCustomerHandoverParticipant implements CustomerHandoverParticipant {

    private final OrderRepository orderRepository;
    private final OrderAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return OrderAccessAuthorizer.BIZ_TYPE_ORDER;
    }

    @Override
    public void onCustomerTransferred(long customerId, Long fromUserId, long toUserId, Long toDeptId) {
        orderRepository.transferOpenOrdersByCustomer(
                customerId,
                fromUserId,
                toUserId,
                toDeptId,
                operatorResolver.resolve(),
                clock.instant());
    }

    @Override
    public void onCustomerMerged(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId) {
        orderRepository.rebindCustomerOrders(
                sourceCustomerId,
                targetCustomerId,
                targetOwnerUserId,
                targetDeptId,
                operatorResolver.resolve(),
                clock.instant());
    }
}
