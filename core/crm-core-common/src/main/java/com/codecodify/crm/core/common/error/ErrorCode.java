package com.codecodify.crm.core.common.error;

/**
 * 业务错误码定义。数值分段由各模块自行规划，不依赖框架类型。
 */
public interface ErrorCode {

    int code();

    String message();

    /**
     * 对应的 HTTP 状态码，默认按参数或业务校验失败返回 400。
     */
    default int httpStatus() {
        return 400;
    }
}
