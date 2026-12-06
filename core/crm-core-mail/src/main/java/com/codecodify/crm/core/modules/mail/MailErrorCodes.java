package com.codecodify.crm.core.modules.mail;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Mail 模块（{@code 1014xxxxxx}）错误码定义。
 */
public enum MailErrorCodes implements ErrorCode {

    MAIL_CONCURRENT_MODIFICATION(1_014_000_001, "邮箱数据存在并发修改，请刷新后重试"),

    MAIL_SECRET_KEY_NOT_CONFIGURED(1_014_001_001,
            "未配置合法的邮箱加密主密钥 CRM_SECRET_KEY（至少 16 个字符），无法保存或使用邮箱凭据", 500),
    MAIL_ACCOUNT_NOT_FOUND(1_014_001_002, "邮箱账号不存在或已删除", 404),
    MAIL_ACCOUNT_DISABLED(1_014_001_003, "邮箱账号已停用，请先启用后再操作"),
    MAIL_ACCOUNT_DUPLICATE(1_014_001_004, "您已绑定过相同邮箱地址的账号", 409),
    MAIL_ACCOUNT_ACCESS_DENIED(1_014_001_005, "无权操作他人的邮箱账号", 403),
    MAIL_CONNECTION_FAILED(1_014_001_006, "邮箱服务器连接失败，请核对主机、端口、SSL 与账号授权码"),
    MAIL_SEND_FAILED(1_014_001_007, "邮件发送失败，请检查 SMTP 服务器状态与收件人地址", 502),
    MAIL_RECIPIENT_INVALID(1_014_001_008, "收件人邮箱格式不合法，或包含不支持的群发多收件人"),
    MAIL_RATE_LIMIT_EXCEEDED(1_014_001_009, "单小时发送邮件次数已达上限，请稍后再试", 429),
    MAIL_CUSTOMER_COLLISION(1_014_001_010, "该收件人邮箱已归属其他业务员的私海客户，请先确认协作权限", 409),
    MAIL_MESSAGE_NOT_FOUND(1_014_001_011, "邮件记录不存在或已删除", 404),
    MAIL_TARGET_NOT_FOUND(1_014_001_012, "关联的客户或询盘不存在", 404);

    private final int code;
    private final String message;
    private final int httpStatus;

    MailErrorCodes(int code, String message) {
        this(code, message, 400);
    }

    MailErrorCodes(int code, String message, int httpStatus) {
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
