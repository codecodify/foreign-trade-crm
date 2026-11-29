package com.codecodify.crm.core.modules.order;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Order 模块（{@code 1010xxxxxx}）错误码定义。
 * <ul>
 *     <li>{@code 1010001xxx}：01-销售订单与合同（{@code contract}）</li>
 * </ul>
 */
public enum OrderErrorCodes implements ErrorCode {

    // ==================== 01 销售订单与合同 (1010001xxx) ====================
    ORDER_NOT_FOUND(1_010_001_001, "销售订单不存在或已删除"),
    ORDER_NO_DUPLICATE(1_010_001_002, "销售订单编号已存在"),
    ORDER_CUSTOMER_IN_POOL(1_010_001_003, "关联客户不存在或当前处于公海，无法创建或修改销售订单"),
    ORDER_NOT_EDITABLE(1_010_001_004, "仅草稿或已驳回状态的销售订单允许修改，若需修改请先撤回"),
    ORDER_LOCKED_IMMUTABLE(1_010_001_005, "销售订单已确认锁定或已进入履约阶段，不可再修改、撤回或删除"),
    ORDER_ITEMS_REQUIRED(1_010_001_006, "销售订单至少需要包含一条产品明细"),
    ORDER_NOT_SUBMITTABLE(1_010_001_007, "仅草稿或已驳回状态的销售订单允许提交审批"),
    ORDER_NOT_PENDING_APPROVAL(1_010_001_008, "仅处于审批中状态的销售订单允许执行审批通过或驳回"),
    ORDER_REJECT_REASON_REQUIRED(1_010_001_009, "驳回销售订单时必须填写驳回原因"),
    ORDER_NOT_APPROVED_CANNOT_OPERATE(1_010_001_010, "销售订单尚未审批通过，无法执行确认或推进履约状态"),
    ORDER_INVALID_FULFILLMENT_TRANSITION(1_010_001_011, "不支持从当前履约状态流转到目标状态"),
    ORDER_CANCEL_REASON_REQUIRED(1_010_001_012, "取消销售订单时必须填写取消原因"),
    ORDER_QUOTATION_NOT_CONVERTIBLE(1_010_001_013, "仅已批准、已发送、客户已确认或已转 PI 的报价单允许关联或转化为销售订单"),
    ORDER_QUOTATION_CUSTOMER_MISMATCH(1_010_001_014, "关联报价单不属于当前指定的客户"),
    ORDER_REFERENCED_BY_BIZ(1_010_001_015, "销售订单已有关联回款或回款计划，无法删除或取消"),
    ORDER_ITEM_DUPLICATE_PRODUCT(1_010_001_016, "同一张销售订单下的产品明细不能包含重复的产品"),
    ORDER_OWNER_INVALID(1_010_001_017, "指定的销售订单负责人或业绩归属人不存在、已停用或未分配启用部门"),
    ORDER_NOT_WITHDRAWABLE(1_010_001_018, "仅审批中或已审批通过但尚未确认锁定的销售订单允许撤回至草稿"),
    ORDER_NOT_DELETABLE(1_010_001_019, "仅草稿或已驳回且未锁定的销售订单允许删除"),
    ORDER_CONCURRENT_MODIFICATION(1_010_001_020, "销售订单数据存在并发修改，请刷新后重试");

    private final int code;
    private final String message;

    OrderErrorCodes(int code, String message) {
        this.code = code;
        this.message = message;
    }

    @Override
    public int code() {
        return code;
    }

    @Override
    public String message() {
        return message;
    }
}
