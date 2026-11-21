package com.codecodify.crm.core.modules.system.role.application.port;

import java.time.Instant;
import java.util.Set;

/**
 * 角色与授权关系的写入接口，由持久化适配器实现。所有写入均记录审计信息并遵守逻辑删除与唯一索引约定；
 * 分配操作只按差异写入（撤销的记录逻辑删除，新增的记录插入），未变动的关联保留原 ID 与审计。需在写事务内调用。
 */
public interface RoleAssignmentPort {

    /** 幂等绑定：已存在未删除授权则不处理，否则写入并记录审计（用于初始化等内部流程）。 */
    void assignUserRoleIfAbsent(long userId, long roleId, long operator, Instant now);

    /** 新建角色并返回雪花 ID；dataScope 由调用方给定（自定义角色固定 5）。 */
    long createRole(String code, String name, int dataScope, int sort, int status, String remark,
                    long operator, Instant now);

    /** 更新角色显示名、排序、状态与备注（不含编码与 dataScope）。 */
    void updateRole(long id, String name, int sort, int status, String remark, long operator, Instant now);

    /** 逻辑删除角色并写审计。 */
    void logicalDeleteRole(long id, long operator, Instant now);

    /** 逻辑删除角色的全部菜单关系；随角色删除同一事务执行。 */
    void logicalDeleteRoleMenus(long roleId, long operator, Instant now);

    /** 逻辑删除指定菜单的全部角色授权关系；随菜单删除同一事务执行。 */
    void logicalDeleteRoleMenusByMenu(long menuId, long operator, Instant now);

    /** 角色菜单分配差异写：移除集合逻辑删除，新增集合插入；空集合对应操作为空。 */
    void setRoleMenus(long roleId, Set<Long> removeMenuIds, Set<Long> addMenuIds, long operator, Instant now);

    /** 新建菜单并返回雪花 ID。 */
    long createMenu(long parentId, String name, int type, String perms, String path, String icon,
                    int sort, int status, long operator, Instant now);

    /** 更新菜单各项属性。 */
    void updateMenu(long id, long parentId, String name, int type, String perms, String path, String icon,
                    int sort, int status, long operator, Instant now);

    /** 逻辑删除菜单并写审计。 */
    void logicalDeleteMenu(long id, long operator, Instant now);

    /** 角色自定义部门范围差异写：移除集合逻辑删除，新增集合插入；空集合对应操作为空。 */
    void setRoleDepts(long roleId, Set<Long> removeDeptIds, Set<Long> addDeptIds, long operator, Instant now);

    /** 逻辑删除角色的全部自定义部门关联；随角色删除或数据范围切换同一事务执行。 */
    void logicalDeleteRoleDepts(long roleId, long operator, Instant now);

    /** 更新角色的数据范围 (dataScope) 并写审计。 */
    void updateRoleDataScope(long roleId, int dataScope, long operator, Instant now);

    /** 用户角色分配差异写：移除集合逻辑删除，新增集合插入；空集合对应操作为空。 */
    void setUserRoles(long userId, Set<Long> removeRoleIds, Set<Long> addRoleIds, long operator, Instant now);

    /** 逻辑删除用户的全部角色关系；随用户删除同一事务执行。 */
    void revokeAllUserRoles(long userId, long operator, Instant now);
}
