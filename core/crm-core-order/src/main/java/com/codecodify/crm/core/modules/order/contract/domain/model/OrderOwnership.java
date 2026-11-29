package com.codecodify.crm.core.modules.order.contract.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 销售订单日常处理负责人与独立业绩归属人不可变值对象（对齐业务规则手册 §3.9 与 §3.10）：
 * <ul>
 *     <li>{@code ownerUserId} / {@code deptId}：当前跟进与履约处理负责人及所属部门</li>
 *     <li>{@code performanceOwnerUserId} / {@code performanceDeptId}：独立业绩归属人与归属部门（员工调部门或交接前已审批通过的订单保留原业绩归属人）</li>
 * </ul>
 */
public record OrderOwnership(
        long ownerUserId,
        Long deptId,
        long performanceOwnerUserId,
        Long performanceDeptId) {

    public OrderOwnership {
        if (ownerUserId <= 0L) {
            throw new InvalidParameterException("订单负责人 ownerUserId 必须大于 0");
        }
        if (deptId != null && deptId <= 0L) {
            throw new InvalidParameterException("订单所属部门 deptId 必须大于 0");
        }
        if (performanceOwnerUserId <= 0L) {
            throw new InvalidParameterException("订单业绩归属人 performanceOwnerUserId 必须大于 0");
        }
        if (performanceDeptId != null && performanceDeptId <= 0L) {
            throw new InvalidParameterException("订单业绩归属部门 performanceDeptId 必须大于 0");
        }
    }

    /** 新建订单时的归属工厂：若未单独指定业绩归属人，默认与日常处理负责人相同。 */
    public static OrderOwnership of(
            long ownerUserId,
            Long deptId,
            Long performanceOwnerUserId,
            Long performanceDeptId) {
        long effectivePerfOwner = performanceOwnerUserId != null ? performanceOwnerUserId : ownerUserId;
        Long effectivePerfDept = performanceOwnerUserId != null ? performanceDeptId : deptId;
        return new OrderOwnership(ownerUserId, deptId, effectivePerfOwner, effectivePerfDept);
    }

    /**
     * 转移订单负责人：
     * 当 {@code alsoTransferPerformance == true} 时同步转移业绩归属人；
     * 当 {@code alsoTransferPerformance == false} 时仅转移日常处理人，保留原业绩归属人与原业绩归属部门不变。
     */
    public OrderOwnership transferTo(long newOwnerUserId, Long newDeptId, boolean alsoTransferPerformance) {
        if (alsoTransferPerformance) {
            return new OrderOwnership(newOwnerUserId, newDeptId, newOwnerUserId, newDeptId);
        }
        return new OrderOwnership(newOwnerUserId, newDeptId, this.performanceOwnerUserId, this.performanceDeptId);
    }
}
