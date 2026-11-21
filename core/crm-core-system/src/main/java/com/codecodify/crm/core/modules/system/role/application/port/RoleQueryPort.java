package com.codecodify.crm.core.modules.system.role.application.port;

import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuView;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleMenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageQuery;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageView;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleScopeGrant;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleView;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 角色与权限的只读查询接口，由持久化适配器实现。所有查询自动过滤已删除记录，
 * 授权/禁用/删除的变更在下次加载时生效，不跨请求缓存。
 * 以 ForUpdate 结尾的方法会加行锁实时查询，调用方必须处于持有相应行锁的写事务内。
 */
public interface RoleQueryPort {

    /** 用户启用且有效授权的角色记录（角色 ID、编码）；无有效角色返回空列表。 */
    List<RoleGrant> findEnabledRoleGrants(long userId);

    /** 按编码查询启用且未删除的角色记录（用于初始化绑定 BOSS 等内部流程），无匹配返回空列表。 */
    List<RoleGrant> findEnabledRoleGrantsByCode(String code);

    /** 给定角色通过有效授权关联到的、启用且未删除的菜单行（含目录/菜单/按钮）。 */
    List<MenuRow> findGrantedMenuRows(Collection<Long> roleIds);

    /** 查询所有未删除菜单行（含禁用），供只读权限计算一次建树避免逐层 SQL。 */
    List<MenuRow> findAllMenuRows();

    /** 返回给定 ID 中存在、启用且未删除的角色 ID 子集；空集合返回空集合。 */
    Set<Long> findExistingEnabledRoleIds(Collection<Long> ids);

    /** 是否存在给定编码、启用且未删除的角色。 */
    boolean existsEnabledRoleByCode(String code);

    /** 是否存在未删除的同一用户-角色授权。 */
    boolean existsUserRole(long userId, long roleId);

    /** 角色分页：关键词匹配编码或名称，按 sort,id 升序；含禁用角色。 */
    RolePageView findRolePage(RolePageQuery query);

    /** 角色详情视图（含禁用，未删除）；不存在返回空。 */
    Optional<RoleView> findRoleView(long id);

    /** 加行锁查询 BOSS 角色行以串行化角色管理写操作，返回其当前信息。 */
    Optional<RoleSnapshot> lockBossRoleForUpdate();

    /** 加行锁查询目标角色行；已删除或不存在返回空。 */
    Optional<RoleSnapshot> lockRoleForUpdate(long id);

    /** 是否存在未删除的同编码角色（含禁用），供新建唯一性预检。 */
    boolean existsActiveCode(String code);

    /** 加锁实时检查角色是否仍被用户引用，仅锁关联记录；调用方须已持有 BOSS 和目标角色行锁。 */
    boolean hasActiveUserReferenceForUpdate(long roleId);

    /** 平铺菜单列表（未删除，含禁用），按 sort,id 升序；保留禁用行供识别旧授权。 */
    List<MenuView> findAllMenus();

    /** 角色当前有效（未逻辑删除）关联的菜单 ID 集合，按 ID 升序。 */
    Set<Long> findGrantedMenuIds(long roleId);

    /** 用户当前有效（未逻辑删除）关联的角色 ID 集合，按 ID 升序；含已绑定的禁用角色。 */
    Set<Long> findUserRoleIds(long userId);

    /** 加锁实时检查是否存在有效的 BOSS 绑定，仅锁关联记录；调用方须已锁定用户行。 */
    boolean hasActiveBossBindingForUpdate(long userId);

    /** 加锁实时查询角色已关联的菜单 ID，按 ID 升序。调用方须处于写事务中。 */
    List<Long> lockActiveMenuIds(long roleId);

    /** 加锁实时查询用户已关联的角色 ID，按 ID 升序。调用方须处于写事务中。 */
    List<Long> lockActiveUserRoleIds(long userId);

    /** 按 ID 升序锁定未删除角色；缺失 ID 不返回。空集合返回空列表。 */
    List<RoleSnapshot> lockRolesForUpdate(Collection<Long> ids);

    /** 加锁实时查询未删除菜单行（含禁用）。空集合返回空列表。 */
    List<MenuRow> lockMenuRowsByIds(Collection<Long> ids);

    /** 加锁实时查询用户启用角色的授权记录。 */
    List<RoleGrant> lockEnabledRoleGrants(long userId);

    /** 加锁实时查询角色已授予且启用的菜单行。空集合返回空列表。 */
    List<MenuRow> lockGrantedMenuRows(Collection<Long> roleIds);

    /** 加行锁实时查询单行未删除菜单（含禁用）；已删除或不存在返回空。 */
    Optional<MenuRow> lockMenuForUpdate(long id);

    /** 加锁实时检查是否存在未删除的子菜单；调用方须处于写事务中。 */
    boolean hasActiveChildMenuForUpdate(long parentId);

    /** 角色当前有效（未逻辑删除）关联的部门 ID 集合，按 ID 升序。 */
    Set<Long> findRoleDeptIds(long roleId);

    /** 用户启用且有效授权的角色及其数据范围；无有效角色返回空列表。 */
    List<RoleScopeGrant> findEnabledRoleScopeGrants(long userId);

    /** 给定角色各自关联到的启用、未删除菜单行（保留所属角色 ID）。 */
    List<RoleMenuRow> findRoleGrantedMenuRows(Collection<Long> roleIds);

    /** 批量查询多个角色有效关联的部门 ID 去重集合。 */
    Set<Long> findRoleDeptIdsByRoleIds(Collection<Long> roleIds);

    /** 加锁实时查询角色已关联的部门 ID 集合，按 ID 升序。调用方须处于写事务中。 */
    Set<Long> lockActiveDeptIds(long roleId);

    /** 加锁实时检查部门是否被有效角色的自定义数据范围引用。 */
    boolean hasActiveDeptReferenceForUpdate(long deptId);
}
