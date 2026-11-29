package com.codecodify.crm.core.modules.quotation;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Quotation 模块（{@code 1009xxxxxx}）错误码定义。
 * <ul>
 *     <li>{@code 1009001xxx}：01-报价单与形式发票 PI（{@code quote}）</li>
 * </ul>
 */
public enum QuotationErrorCodes implements ErrorCode {

    // ==================== 01 报价单与形式发票 PI (1009001xxx) ====================
    QUOTATION_NOT_FOUND(1_009_001_001, "报价单不存在或已删除"),
    QUOTATION_NO_DUPLICATE(1_009_001_002, "报价单编号已存在"),
    QUOTATION_CUSTOMER_IN_POOL(1_009_001_003, "关联客户不存在或当前处于公海，无法创建或修改报价单"),
    QUOTATION_NOT_EDITABLE(1_009_001_004, "仅草稿或已驳回状态的报价单允许修改，若需修改已批准报价请先撤回"),
    QUOTATION_ITEMS_REQUIRED(1_009_001_005, "报价单至少需要包含一条产品明细"),
    QUOTATION_NOT_SUBMITTABLE(1_009_001_006, "仅草稿或已驳回状态的报价单允许提交"),
    QUOTATION_NOT_PENDING_APPROVAL(1_009_001_007, "仅处于待审批状态的报价单允许执行审批通过或驳回"),
    QUOTATION_REJECT_REASON_REQUIRED(1_009_001_008, "驳回报价单时必须填写驳回原因"),
    QUOTATION_NOT_APPROVED_CANNOT_SEND_OR_CONFIRM(1_009_001_009, "报价单尚未批准，请先完成审批后再发送或确认"),
    QUOTATION_CANNOT_CONVERT_PI(1_009_001_010, "仅已批准、已发送或客户已确认的报价单允许生成形式发票 PI"),
    QUOTATION_ITEM_DUPLICATE_PRODUCT(1_009_001_011, "同一张报价单下的产品明细不能包含重复的产品"),
    QUOTATION_OWNER_INVALID(1_009_001_012, "指定的报价单负责人不存在、已停用或未分配启用部门"),
    QUOTATION_NOT_WITHDRAWABLE(1_009_001_013, "仅待审批或已批准（尚未发送/转 PI）的报价单允许撤回至草稿"),
    QUOTATION_NOT_DELETABLE(1_009_001_014, "仅草稿或已驳回状态的报价单允许删除"),
    QUOTATION_CONCURRENT_MODIFICATION(1_009_001_015, "报价单数据存在并发修改，请刷新后重试"),
    QUOTATION_REFERENCED_BY_BIZ(1_009_001_016, "报价单已被下游销售订单引用，无法直接删除");

    private final int code;
    private final String message;

    QuotationErrorCodes(int code, String message) {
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
