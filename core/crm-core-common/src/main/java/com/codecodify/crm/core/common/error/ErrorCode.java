package com.codecodify.crm.core.common.error;

/**
 * 业务错误码契约。数值分段由所属模块规划，接口保持纯 Java。
 */
public interface ErrorCode {

    int code();

    String message();
}
