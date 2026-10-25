package com.codecodify.crm.core.modules.system;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * System 模块错误码，按子域分段。数值 1002xxxxxx 为 System 段。
 */
public enum SystemErrorCodes implements ErrorCode {

    DEPT_NOT_FOUND(1002001001, "部门不存在"),
    DEPT_PARENT_NOT_FOUND(1002001002, "父部门不存在"),
    DEPT_MOVE_NOT_SUPPORTED(1002001003, "M1 不支持移动部门（不能修改父部门）"),
    DEPT_HAS_CHILDREN(1002001004, "存在下级部门，无法删除"),
    DEPT_ROOT_DELETE_FORBIDDEN(1002001005, "根部门不允许删除"),
    DEPT_ANCESTORS_TOO_LONG(1002001006, "部门层级过深，ancestors 超长");

    private final int code;
    private final String message;

    SystemErrorCodes(int code, String message) {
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
