package com.codecodify.crm.core.modules.system.api.datapermission;

import java.util.List;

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
}
