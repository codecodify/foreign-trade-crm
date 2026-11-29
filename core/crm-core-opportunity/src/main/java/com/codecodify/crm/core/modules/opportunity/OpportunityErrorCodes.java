package com.codecodify.crm.core.modules.opportunity;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Opportunity 模块（{@code 1008xxxxxx}）错误码定义。
 * <ul>
 *     <li>{@code 1008001xxx}：01-商机与销售漏斗（{@code pipeline}）</li>
 * </ul>
 */
public enum OpportunityErrorCodes implements ErrorCode {

    // ==================== 01 商机与销售漏斗 (1008001xxx) ====================
    OPPORTUNITY_NOT_FOUND(1_008_001_001, "商机不存在或已删除"),
    OPPORTUNITY_CUSTOMER_IN_POOL_CANNOT_CREATE(1_008_001_002, "关联客户不存在或当前处于公海，无法创建或编辑商机"),
    OPPORTUNITY_END_STAGE_IMMUTABLE(1_008_001_003, "商机已处于结束状态（赢单/输单/无效），不可继续推进阶段或修改资料"),
    OPPORTUNITY_STAGE_UNCHANGED(1_008_001_004, "提交的目标商机阶段与当前阶段一致，无需重复变更"),
    OPPORTUNITY_LOSE_REASON_REQUIRED(1_008_001_005, "商机标记为输单或无效时必须填写原因"),
    OPPORTUNITY_NOT_CLOSED_CANNOT_REOPEN(1_008_001_006, "仅处于输单或无效状态的商机允许由主管重新打开"),
    OPPORTUNITY_REFERENCED_BY_BIZ(1_008_001_007, "商机已被下游报价单或订单引用，无法直接删除"),
    OPPORTUNITY_OWNER_INVALID(1_008_001_008, "指定的商机负责人不存在、已停用或未分配启用部门"),
    OPPORTUNITY_ITEM_DUPLICATE_PRODUCT(1_008_001_009, "同一商机下的产品明细不能包含重复的产品"),
    OPPORTUNITY_CUSTOMER_MISMATCH(1_008_001_010, "该商机不属于指定的客户"),
    OPPORTUNITY_CONCURRENT_MODIFICATION(1_008_001_011, "商机数据存在并发修改，请刷新后重试");

    private final int code;
    private final String message;

    OpportunityErrorCodes(int code, String message) {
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
