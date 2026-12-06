package com.codecodify.crm.core.modules.system.api.datapermission;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 数据权限与记录协作对外纯 Java 接口。
 * 基于业务模块查库传入的记录负责人与部门信息判断单条记录读写权限，或管理业务记录协作成员。
 */
public interface DataPermissionApi {

    /**
     * 校验当前登录用户对单条记录的只读权限；无权访问时抛出权限拒绝异常。
     *
     * @param resource   记录权限上下文（须由服务端查库组装）
     * @param permission 操作对应的功能权限串
     */
    void checkReadPermission(ResourcePermissionContext resource, String permission);

    /**
     * 校验当前登录用户对单条记录的写入权限；无权修改或仅具备只读协作权限时抛出权限拒绝异常。
     *
     * @param resource   记录权限上下文（须由服务端查库组装）
     * @param permission 操作对应的功能权限串
     */
    void checkWritePermission(ResourcePermissionContext resource, String permission);

    /** 添加或更新业务记录协作成员（若已存在有效绑定则更新其权限级别）。 */
    void addMember(BizMemberAddCommand command);

    /** 移除业务记录协作成员。 */
    void removeMember(String bizType, long bizId, long userId);

    /** 获取指定业务记录的所有未删除协作成员列表。 */
    List<BizMemberDto> getMembers(String bizType, long bizId);

    /**
     * 获取当前登录用户在指定业务记录上的协作权限级别：
     * 0 表示负责人，10 表示读写协作成员，20 表示只读协作成员，null 表示无成员身份。
     */
    Integer getMyPermissionLevel(ResourcePermissionContext resource);

    /**
     * 解析当前登录用户执行指定功能权限时的数据范围，供无法直接按“负责人列、所属部门列”过滤的统计场景使用，
     * 例如按流水上的原负责人、领取人过滤。结果不含协作成员条件，因为协作成员与具体业务记录相关。
     * 未登录、待修改初始密码或缺少该功能权限时返回 permitted = false。
     *
     * @param permission 功能权限串（如 customer:customer:query）
     */
    DataScopeDto resolveDataScope(String permission);

    /**
     * 在显式指定的业务类型作用域内以系统后台上下文执行无返回值操作；退出作用域时自动清理。
     * 仅供定时任务、公开接入等无登录会话的后台流程调用，禁止传入通配符 '*'。
     */
    void runWithSystemBypass(Set<String> allowedBizTypes, Runnable action);

    /**
     * 在显式指定的业务类型作用域内以系统后台上下文执行有返回值操作；退出作用域时自动清理。
     */
    <T> T callWithSystemBypass(Set<String> allowedBizTypes, Supplier<T> action);
}
