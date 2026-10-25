package com.codecodify.crm.core.modules.system.dept.application.port;

/**
 * System 内部的部门负责人有效性校验契约。02 用户管理实现后注册实现 Bean；
 * 缺失时 DeptApplicationService 跳过校验（文档声明的临时缺口，不是永久豁免）。
 * 应用服务通过 Optional 构造注入在启动时选择实现；多个候选须有唯一首选，否则启动失败。
 * 只校验组织负责人，不负责客户所有人、销售归属或业绩归属规则。
 */
public interface DeptLeaderValidator {

    /** 校验负责人用户是否有效，无效时抛出业务异常。 */
    void validate(Long leaderUserId);
}
