package com.codecodify.crm.core.modules.infra;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Infra 模块（{@code 1013xxxxxx}）错误码定义。
 */
public enum InfraErrorCodes implements ErrorCode {

    INFRA_CONCURRENT_MODIFICATION(1_013_000_001, "基础设施数据存在并发修改，请刷新后重试"),

    FILE_NOT_FOUND(1_013_001_001, "文件不存在或已删除"),
    FILE_EMPTY(1_013_001_002, "上传文件不能为空"),
    FILE_TOO_LARGE(1_013_001_003, "文件大小超过系统允许上限"),
    FILE_TYPE_NOT_ALLOWED(1_013_001_004, "不支持该文件类型或文件头内容与扩展名不匹配"),
    FILE_STORAGE_ERROR(1_013_001_005, "文件存储或读取失败", 500),
    ATTACHMENT_NOT_FOUND(1_013_001_006, "业务附件不存在或已删除"),
    ATTACHMENT_BIZ_TYPE_UNSUPPORTED(1_013_001_007, "不支持的附件业务类型");

    private final int code;
    private final String message;
    private final int httpStatus;

    InfraErrorCodes(int code, String message) {
        this(code, message, 400);
    }

    InfraErrorCodes(int code, String message, int httpStatus) {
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
