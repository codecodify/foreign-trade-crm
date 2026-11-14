package com.codecodify.crm.core.modules.system.dept.application.port;

/**
 * System 模块内部的部门负责人校验扩展点（仅校验部门负责人本身是否有效，不处理业务归属）。
 * 当系统中存在多个实现 Bean 时需指定唯一首选 Bean，未注册实现时应用服务会跳过此项校验。
 */
public interface DeptLeaderValidator {

    /** 校验负责人用户是否有效，无效时抛出业务异常。 */
    void validate(Long leaderUserId);
}
