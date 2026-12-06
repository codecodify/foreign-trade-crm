package com.codecodify.crm.core.modules.system;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * System 模块错误码，按子域分段。数值 1002xxxxxx 为 System 段。
 */
public enum SystemErrorCodes implements ErrorCode {

    SYSTEM_CONCURRENT_MODIFICATION(1002000001, "并发修改冲突，请重试"),

    DEPT_NOT_FOUND(1002001001, "部门不存在"),
    DEPT_PARENT_NOT_FOUND(1002001002, "父部门不存在"),
    DEPT_MOVE_NOT_SUPPORTED(1002001003, "暂不支持移动部门（不能修改父部门）"),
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
    INITIAL_ADMIN_PROTECTED(1002002011, "初始管理员账号受保护，不允许该操作"),

    AUTH_LOGIN_FAILED(1002003001, "用户名或密码错误"),

    ROLE_NOT_FOUND(1002004001, "角色不存在"),
    ROLE_DISABLED(1002004002, "角色已禁用"),
    ROLE_CODE_EXISTS(1002004003, "角色编码已存在"),
    ROLE_CODE_INVALID(1002004004, "角色编码须以大写字母开头，仅含大写字母、数字和下划线，最长 64"),
    ROLE_PRESET_PROTECTED(1002004005, "预置角色不允许删除、修改编码或禁用 BOSS"),
    ROLE_REFERENCED_BY_USER(1002004006, "角色已被用户绑定，无法删除"),
    ROLE_ASSIGN_INVALID(1002004007, "授权目标无效、已禁用、已删除或超出可授予范围"),
    BOSS_REQUIRED(1002004008, "该操作需要 BOSS 角色"),
    BOSS_MIN_PERMISSION_REQUIRED(1002004009, "BOSS 必须保留最低管理权限"),
    ROLE_BOSS_ASSIGN_FORBIDDEN(1002004010, "不能通过该接口新增 BOSS 角色"),

    ROLE_DATA_SCOPE_DEPT_REFERENCED(1002004011, "部门已被角色自定义数据范围引用，无法删除"),
    MENU_NOT_FOUND(1002004012, "菜单不存在"),
    MENU_PARENT_NOT_FOUND(1002004013, "父菜单不存在"),
    MENU_HAS_CHILDREN(1002004014, "存在子菜单，无法删除"),
    MENU_PRESET_PROTECTED(1002004015, "预置菜单受保护，不允许删除"),
    MENU_PARENT_CYCLIC(1002004016, "父菜单不能设置为自身或其子菜单"),

    CURRENCY_CODE_INVALID(1002005001, "币种须为 3 位大写的 ISO 4217 代码，如 CNY、USD"),
    CURRENCY_RATE_INVALID(1002005002, "固定汇率必须大于 0，且整数位不超过 12 位"),
    CURRENCY_RATE_DUPLICATED(1002005003, "同一币种只能设置一个固定汇率"),
    CURRENCY_MAIN_ALREADY_SET(1002005004, "主币种已设置，不能修改"),
    CURRENCY_RATE_FOR_MAIN(1002005005, "固定汇率不能包含主币种自身"),
    CURRENCY_MAIN_REQUIRED(1002005006, "请先设置主币种，再维护固定汇率"),

    COMPANY_CURRENCY_INVALID(1002008001, "收款账户币种须为 3 位大写的 ISO 4217 代码，如 USD、EUR"),
    COMPANY_BANK_ACCOUNT_INVALID(1002008002, "收款账户的简称、受益人、开户行与账号均不能为空"),
    COMPANY_BANK_DEFAULT_DUPLICATED(1002008003, "同一币种最多只能设置一个默认收款账户"),
    COMPANY_BANK_COUNT_EXCEEDED(1002008004, "收款银行账户最多只能维护 20 个"),

    USER_HANDOVER_SAME_USER(1002009001, "交接目标接收人不能与离职员工相同"),
    USER_HANDOVER_TARGET_DISABLED(1002009002, "目标接收人不存在或已被禁用，无法接收工作交接"),
    USER_HANDOVER_SELF_DISABLE_FORBIDDEN(1002009003, "不允许在离职交接中禁用当前登录账号自身");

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

    @Override
    public int httpStatus() {
        return this == AUTH_LOGIN_FAILED ? 401 : 400;
    }
}
