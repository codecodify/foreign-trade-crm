package com.codecodify.crm.core.modules.customer;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Customer 模块业务错误码，统一使用 1003xxxxxx 段。
 */
public enum CustomerErrorCodes implements ErrorCode {

    // 1003000xxx 通用并发冲突
    CUSTOMER_CONCURRENT_MODIFICATION(1_003_000_001, "客户数据并发修改冲突，请重试"),

    // 1003001xxx 客户与联系人
    CUSTOMER_NOT_FOUND(1_003_001_001, "客户不存在"),
    CUSTOMER_HAS_CONTACTS(1_003_001_002, "客户名下存在联系人，无法删除"),
    CUSTOMER_DEAL_DELETE_FORBIDDEN(1_003_001_003, "已成交客户不允许删除"),
    CUSTOMER_LOCKED_CANNOT_DELETE(1_003_001_004, "已锁定客户不允许删除"),
    CUSTOMER_IN_POOL_READ_ONLY(1_003_001_005, "公海客户不允许直接编辑，请先领取"),
    CONTACT_NOT_FOUND(1_003_001_006, "联系人不存在"),
    CONTACT_MASKED_VALUE_REJECTED(1_003_001_007, "联系方式不能包含脱敏星号（*）"),
    CONTACT_CUSTOMER_MISMATCH(1_003_001_008, "联系人不属于指定客户"),
    CUSTOMER_REFERENCED_BY_BIZ(1_003_001_009, "客户存在关联业务单据，无法删除"),

    // 1003002xxx 查重与黑名单
    CUSTOMER_BLACKLISTED(1_003_002_001, "客户或联系方式命中建档黑名单，禁止建档"),
    CUSTOMER_DUPLICATE_IN_PRIVATE(1_003_002_002, "客户已存在并由他人跟进（撞单），禁止重复建档"),
    CUSTOMER_DUPLICATE_IN_POOL(1_003_002_003, "客户已在公海中存在，请直接前往公海领取"),
    BLACKLIST_NOT_FOUND(1_003_002_004, "黑名单记录不存在"),
    BLACKLIST_ALREADY_EXISTS(1_003_002_005, "该黑名单条目已存在"),
    BLACKLIST_PUBLIC_DOMAIN_FORBIDDEN(1_003_002_006, "公共邮箱域名不允许加入域名黑名单"),
    DEDUP_INPUT_EMPTY(1_003_002_007, "查重条件不能全部为空"),

    // 1003003xxx 公海与额度流转
    CUSTOMER_ALREADY_CLAIMED(1_003_003_001, "该公海客户已被他人领取"),
    CUSTOMER_DEAL_CANNOT_CLAIM(1_003_003_002, "已成交客户不能从公海领取"),
    CUSTOMER_CLAIM_IN_COOLDOWN(1_003_003_003, "处于原负责人冷却期内，暂时无法领回"),
    CUSTOMER_OWNER_LIMIT_EXCEEDED(1_003_003_004, "已达到私海客户持有数量上限"),
    CUSTOMER_MONTHLY_CLAIM_LIMIT_EXCEEDED(1_003_003_005, "已达到本月公海客户领取数量上限"),
    CUSTOMER_LOCKED_CANNOT_PUT_POOL(1_003_003_006, "客户已锁定，不能退回公海"),
    CUSTOMER_LOCK_LIMIT_EXCEEDED(1_003_003_007, "已达到个人可锁定客户数量上限"),
    CUSTOMER_DEAL_LOCK_NOT_NEEDED(1_003_003_008, "已成交客户默认免回收，无需锁定"),
    CUSTOMER_ALREADY_IN_POOL(1_003_003_009, "客户已在公海中"),
    CUSTOMER_NOT_IN_POOL(1_003_003_010, "客户不在公海中，无法执行公海领取或分配"),
    CUSTOMER_TARGET_OWNER_INVALID(1_003_003_011, "目标负责人不存在、已停用或未分配启用部门"),

    // 1003004xxx 转移、合并与团队协作
    CUSTOMER_OWNER_ONLY_OPERATION(1_003_004_001, "仅客户负责人或上级主管可执行该操作，协作成员无权操作"),
    CUSTOMER_OWNER_CANNOT_BE_MEMBER(1_003_004_002, "客户当前负责人无需重复添加为协作成员"),
    CUSTOMER_TRANSFER_SAME_OWNER(1_003_004_003, "目标接收人已是该客户的当前负责人"),
    CUSTOMER_MERGE_SAME_ID(1_003_004_004, "不能将同一条客户记录与自身合并"),
    CUSTOMER_MERGE_TARGET_MUST_BE_OLDER(1_003_004_005, "客户合并必须保留较早创建的记录为主客户"),
    CUSTOMER_MERGE_SOURCE_LOCKED(1_003_004_006, "被合并的源客户处于锁定状态，请先解锁后再合并"),
    CUSTOMER_TRANSFER_BATCH_TOO_LARGE(1_003_004_007, "单次批量转移客户数量不能超过 100 条");

    private final int code;
    private final String message;

    CustomerErrorCodes(int code, String message) {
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
