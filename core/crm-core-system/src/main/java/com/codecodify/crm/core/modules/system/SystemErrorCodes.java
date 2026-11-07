package com.codecodify.crm.core.modules.system;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * System 模块错误码，按子域分段。数值 1002xxxxxx 为 System 段。
 */
public enum SystemErrorCodes implements ErrorCode {

    SYSTEM_CONCURRENT_MODIFICATION(1002000001, "并发修改冲突，请重试"),

    DEPT_NOT_FOUND(1002001001, "部门不存在"),
    DEPT_PARENT_NOT_FOUND(1002001002, "父部门不存在"),
    DEPT_MOVE_NOT_SUPPORTED(1002001003, "M1 不支持移动部门（不能修改父部门）"),
    DEPT_HAS_CHILDREN(1002001004, "存在下级部门，无法删除"),
    DEPT_ROOT_DELETE_FORBIDDEN(1002001005, "根部门不允许删除"),
    DEPT_ANCESTORS_TOO_LONG(1002001006, "部门层级过深，ancestors 超长"),

    USER_NOT_FOUND(1002002001, "用户不存在"),
    USER_USERNAME_EXISTS(1002002002, "登录账号已存在"),
    USER_DEPT_NOT_FOUND(1002002003, "用户所属部门不存在"),
    USER_DEPT_DISABLED(1002002004, "用户所属部门已禁用"),
    USER_WORK_TIME_INVALID(1002002005, "个人工作时间不合法：起止须成对提供、精确到秒且开始早于结束"),
    USER_OLD_PASSWORD_MISMATCH(1002002006, "旧密码不正确"),
    USER_DEPT_HAS_ENABLED_USERS(1002002007, "部门下存在启用用户，无法删除"),
    USER_DISABLED(1002002008, "用户已禁用"),
    USER_DELETE_TOKEN_ACTIVE(1002002009, "用户存在有效登录会话，无法删除"),
    USER_REFERENCED_AS_DEPT_LEADER(1002002010, "用户是部门负责人，无法删除"),

    AUTH_LOGIN_FAILED(1002003001, "用户名或密码错误"),

    ROLE_NOT_FOUND(1002004001, "角色不存在"),
    ROLE_DISABLED(1002004002, "角色已禁用");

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
