package com.codecodify.crm.core.modules.receipt;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Receipt 模块（{@code 1011xxxxxx}）错误码定义。
 * <ul>
 *     <li>{@code 1011001xxx}：01-回款与回款计划（{@code payment}）</li>
 * </ul>
 */
public enum ReceiptErrorCodes implements ErrorCode {

    // ==================== 01 回款与回款计划 (1011001xxx) ====================
    RECEIPT_NOT_FOUND(1_011_001_001, "回款单不存在或已删除"),
    RECEIPT_PLAN_NOT_FOUND(1_011_001_002, "回款计划不存在或已删除"),
    RECEIPT_NO_DUPLICATE(1_011_001_003, "回款单编号已存在"),
    RECEIPT_CUSTOMER_IN_POOL(1_011_001_004, "关联客户不存在或当前处于公海，无法登记回款计划或回款单"),
    RECEIPT_ORDER_NOT_APPROVED(1_011_001_005, "关联销售订单不存在、尚未审批通过或已取消，无法登记回款计划或回款单"),
    RECEIPT_ORDER_CUSTOMER_MISMATCH(1_011_001_006, "关联销售订单不属于当前指定的客户"),
    RECEIPT_CURRENCY_MISMATCH(1_011_001_007, "回款或回款计划的币种必须与关联销售订单的结算币种一致"),
    RECEIPT_PLAN_AMOUNT_EXCEEDS_ORDER(1_011_001_008, "该销售订单下的回款计划总金额不能超过订单总金额"),
    RECEIPT_PLAN_ALREADY_BOUND(1_011_001_009, "该回款计划已关联一笔有效回款单或已完成，不可重复绑定、修改或删除"),
    RECEIPT_PLAN_ORDER_MISMATCH(1_011_001_010, "关联回款计划不属于当前指定的销售订单"),
    RECEIPT_AMOUNT_EXCEEDS_ORDER_REMAINING(1_011_001_011, "本次回款金额超过销售订单剩余可回款金额（禁止超收）"),
    RECEIPT_APPROVED_IMMUTABLE(1_011_001_012, "回款单已审批通过，不可再修改、撤回或删除"),
    RECEIPT_NOT_EDITABLE(1_011_001_013, "仅草稿或已驳回状态的回款单允许修改，若需修改审批中回款单请先撤回"),
    RECEIPT_NOT_SUBMITTABLE(1_011_001_014, "仅草稿或已驳回状态的回款单允许提交审批"),
    RECEIPT_NOT_PENDING_APPROVAL(1_011_001_015, "仅处于审批中状态的回款单允许执行审批通过或驳回"),
    RECEIPT_REJECT_REASON_REQUIRED(1_011_001_016, "驳回回款单时必须填写驳回原因"),
    RECEIPT_NOT_WITHDRAWABLE(1_011_001_017, "仅处于审批中状态的回款单允许撤回至草稿"),
    RECEIPT_OWNER_INVALID(1_011_001_018, "指定的回款负责人不存在、已停用或未分配启用部门"),
    RECEIPT_CONCURRENT_MODIFICATION(1_011_001_019, "回款数据存在并发修改，请刷新后重试");

    private final int code;
    private final String message;

    ReceiptErrorCodes(int code, String message) {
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
