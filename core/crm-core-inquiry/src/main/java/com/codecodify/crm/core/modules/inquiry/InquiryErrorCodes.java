package com.codecodify.crm.core.modules.inquiry;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Inquiry 模块（{@code 1007xxxxxx}）错误码定义。
 * <ul>
 *     <li>{@code 1007001xxx}：01-询盘收件箱与分级分配（{@code inbox}）</li>
 *     <li>{@code 1007002xxx}：02-公共 Webhook 接收渠道（{@code webhook}）</li>
 * </ul>
 */
public enum InquiryErrorCodes implements ErrorCode {

    // ==================== 01 询盘收件箱与分级分配 (1007001xxx) ====================
    INQUIRY_NOT_FOUND(1_007_001_001, "询盘不存在或已删除"),
    INQUIRY_ALREADY_CONVERTED(1_007_001_002, "询盘已转化为线索或关联客户，不可重复转化、修改或删除"),
    INQUIRY_IGNORED_CANNOT_OPERATE(1_007_001_003, "询盘已标记为忽略，请先恢复后再执行该操作"),
    INQUIRY_NOT_PENDING_CANNOT_CLAIM(1_007_001_004, "该询盘已被分配或不在待领询盘池中，无法抢单"),
    INQUIRY_CLAIM_LIMIT_EXCEEDED(1_007_001_005, "您名下未处理的待回复询盘数量已达上限（20 条），请先处理现有询盘后再抢单"),
    INQUIRY_OWNER_REQUIRED_BEFORE_REPLY(1_007_001_006, "询盘尚未分配负责人，请先认领或分配后再登记回复或转化"),
    INQUIRY_ALREADY_REPLIED(1_007_001_007, "该询盘已登记过首次回复时间，不可重复登记"),
    INQUIRY_NOT_CONVERTED_CANNOT_UNLINK(1_007_001_008, "仅处于已转化状态的询盘允许执行解除关联操作"),
    INQUIRY_NOT_IGNORED_CANNOT_RESTORE(1_007_001_009, "仅处于已忽略状态的询盘允许执行恢复操作"),
    INQUIRY_OWNER_INVALID(1_007_001_010, "指定的询盘负责人不存在、已停用或未分配启用部门"),
    INQUIRY_IGNORE_REASON_REQUIRED(1_007_001_011, "忽略垃圾或推销询盘时必须填写忽略原因"),
    INQUIRY_CUSTOMER_IN_POOL_CANNOT_LINK(1_007_001_012, "目标客户当前处于公海，请先领取客户后再关联询盘"),
    INQUIRY_CONCURRENT_MODIFICATION(1_007_001_013, "询盘数据存在并发修改，请刷新后重试"),

    // ==================== 02 公共 Webhook 接收渠道 (1007002xxx) ====================
    WEBHOOK_CHANNEL_NOT_FOUND(1_007_002_001, "Webhook 渠道不存在或已删除"),
    WEBHOOK_CHANNEL_KEY_EXISTS(1_007_002_002, "Webhook 渠道标识已存在，请更换"),
    WEBHOOK_CHANNEL_DISABLED(1_007_002_003, "Webhook 渠道已停用", 403),
    WEBHOOK_SIGNATURE_INVALID(1_007_002_004, "Webhook 签名校验失败", 401),
    WEBHOOK_TIMESTAMP_EXPIRED(1_007_002_005, "Webhook 请求时间戳已过期或偏差过大", 401),
    WEBHOOK_RATE_LIMIT_EXCEEDED(1_007_002_006, "Webhook 请求过于频繁，请稍后重试", 429),
    WEBHOOK_PAYLOAD_INVALID(1_007_002_007, "Webhook 请求体 JSON 格式错误或缺少必填字段");

    private final int code;
    private final String message;
    private final int httpStatus;

    InquiryErrorCodes(int code, String message) {
        this(code, message, 400);
    }

    InquiryErrorCodes(int code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    @Override
    public int code() {
        return code;
    }

    @Override
    public String message() {
        return message;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }
}
