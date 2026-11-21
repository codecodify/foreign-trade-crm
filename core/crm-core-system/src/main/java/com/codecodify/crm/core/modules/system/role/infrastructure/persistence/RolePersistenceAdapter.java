package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuView;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleMenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageQuery;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageView;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleScopeGrant;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleView;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.support.persistence.SqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 角色与权限的 MyBatis 适配器，实现只读查询端口与授权写入端口。 */
@Repository
@RequiredArgsConstructor
public class RolePersistenceAdapter implements RoleQueryPort, RoleAssignmentPort {

    private final RoleMapper roleMapper;
    private final MenuMapper menuMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleMenuMapper roleMenuMapper;
    private final RoleDeptMapper roleDeptMapper;

    @Override
    public List<RoleGrant> findEnabledRoleGrants(long userId) {
        return userRoleMapper.selectEnabledRoleGrants(userId);
    }

    @Override
    public List<RoleGrant> findEnabledRoleGrantsByCode(String code) {
        return roleMapper.selectEnabledGrantByCode(code);
    }

    @Override
    public List<MenuRow> findGrantedMenuRows(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        return menuMapper.selectGrantedMenuRows(Set.copyOf(roleIds));
    }

    @Override
    public List<MenuRow> findAllMenuRows() {
        return menuMapper.selectAllMenuRows();
    }

    @Override
    public Set<Long> findExistingEnabledRoleIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(roleMapper.selectEnabledIds(Set.copyOf(ids)));
    }

    @Override
    public boolean existsEnabledRoleByCode(String code) {
        return !roleMapper.selectEnabledGrantByCode(code).isEmpty();
    }

    @Override
    public boolean existsUserRole(long userId, long roleId) {
        return userRoleMapper.selectActiveId(userId, roleId) != null;
    }

    @Override
    public RolePageView findRolePage(RolePageQuery query) {
        var condition = new LambdaQueryWrapper<RolePO>();
        if (query.status() != null) {
            condition.eq(RolePO::getStatus, query.status());
        }
        String pattern = SqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.and(match -> match.apply("code LIKE {0} ESCAPE '\\\\'", pattern)
                    .or().apply("name LIKE {0} ESCAPE '\\\\'", pattern));
        }
        condition.orderByAsc(RolePO::getSort).orderByAsc(RolePO::getId);
        Page<RolePO> page = roleMapper.selectPage(Page.of(query.pageNo(), query.pageSize()), condition);
        List<RoleView> items = page.getRecords().stream().map(RolePersistenceAdapter::toView).toList();
        return new RolePageView(page.getTotal(), items);
    }

    @Override
    public Optional<RoleView> findRoleView(long id) {
        return roleMapper.findRoleView(id);
    }

    @Override
    public Optional<RoleSnapshot> lockBossRoleForUpdate() {
        return roleMapper.findBossSnapshotForUpdate();
    }

    @Override
    public Optional<RoleSnapshot> lockRoleForUpdate(long id) {
        return roleMapper.findRoleSnapshotForUpdate(id);
    }

    @Override
    public boolean existsActiveCode(String code) {
        return roleMapper.selectActiveIdByCode(code) != null;
    }

    @Override
    public boolean hasActiveUserReferenceForUpdate(long roleId) {
        return userRoleMapper.selectBlockingReferenceForUpdate(roleId) != null;
    }

    @Override
    public List<MenuView> findAllMenus() {
        return menuMapper.selectAllMenuViews();
    }

    @Override
    public Set<Long> findGrantedMenuIds(long roleId) {
        return Set.copyOf(roleMenuMapper.selectActiveMenuIds(roleId));
    }

    @Override
    public Set<Long> findUserRoleIds(long userId) {
        return Set.copyOf(userRoleMapper.selectActiveRoleIds(userId));
    }

    @Override
    public boolean hasActiveBossBindingForUpdate(long userId) {
        return userRoleMapper.selectActiveBossBindingIdForUpdate(userId) != null;
    }

    @Override
    public List<Long> lockActiveMenuIds(long roleId) {
        return roleMenuMapper.selectActiveMenuIdsForUpdate(roleId);
    }

    @Override
    public List<Long> lockActiveUserRoleIds(long userId) {
        return userRoleMapper.selectActiveRoleIdsForUpdate(userId);
    }

    @Override
    public List<RoleSnapshot> lockRolesForUpdate(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return roleMapper.selectSnapshotsForUpdate(ids);
    }

    @Override
    public List<MenuRow> lockMenuRowsByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return menuMapper.selectMenuRowsByIdsForUpdate(ids);
    }

    @Override
    public List<RoleGrant> lockEnabledRoleGrants(long userId) {
        return userRoleMapper.selectEnabledRoleGrantsForUpdate(userId);
    }

    @Override
    public List<MenuRow> lockGrantedMenuRows(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        return menuMapper.selectGrantedMenuRowsForUpdate(roleIds);
    }

    @Override
    public void assignUserRoleIfAbsent(long userId, long roleId, long operator, Instant now) {
        if (userRoleMapper.selectActiveId(userId, roleId) != null) {
            return;
        }
        userRoleMapper.insert(UserRolePO.of(null, userId, roleId, operator, now.truncatedTo(ChronoUnit.MILLIS)));
    }

    @Override
    public long createRole(String code, String name, int dataScope, int sort, int status, String remark,
                           long operator, Instant now) {
        RolePO row = RolePO.ofNew(code, name, dataScope, sort, status, remark, operator, now.truncatedTo(ChronoUnit.MILLIS));
        if (roleMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("角色插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public void updateRole(long id, String name, int sort, int status, String remark, long operator, Instant now) {
        roleMapper.updateProfile(id, name, sort, status, remark, operator, now.truncatedTo(ChronoUnit.MILLIS));
    }

    @Override
    public void logicalDeleteRole(long id, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        roleMapper.logicalDelete(id, operator, millis);
    }

    @Override
    public void logicalDeleteRoleMenus(long roleId, long operator, Instant now) {
        roleMenuMapper.logicalDeleteByRole(roleId, operator, now.truncatedTo(ChronoUnit.MILLIS));
    }

    @Override
    public void setRoleMenus(long roleId, Set<Long> removeMenuIds, Set<Long> addMenuIds, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        if (removeMenuIds != null && !removeMenuIds.isEmpty()) {
            roleMenuMapper.logicalDeleteByMenus(roleId, removeMenuIds, operator, millis);
        }
        if (addMenuIds != null && !addMenuIds.isEmpty()) {
            List<RoleMenuPO> rows = addMenuIds.stream()
                    .map(menuId -> RoleMenuPO.of(IdWorker.getId(), roleId, menuId, operator, millis))
                    .toList();
            roleMenuMapper.insertBatch(rows);
        }
    }

    @Override
    public void setUserRoles(long userId, Set<Long> removeRoleIds, Set<Long> addRoleIds, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        if (removeRoleIds != null && !removeRoleIds.isEmpty()) {
            userRoleMapper.logicalDeleteByRoles(userId, removeRoleIds, operator, millis);
        }
        if (addRoleIds != null && !addRoleIds.isEmpty()) {
            List<UserRolePO> rows = addRoleIds.stream()
                    .map(roleId -> UserRolePO.of(IdWorker.getId(), userId, roleId, operator, millis))
                    .toList();
            userRoleMapper.insertBatch(rows);
        }
    }

    @Override
    public void revokeAllUserRoles(long userId, long operator, Instant now) {
        userRoleMapper.logicalDeleteByUser(userId, operator, now.truncatedTo(ChronoUnit.MILLIS));
    }

    @Override
    public Optional<MenuRow> lockMenuForUpdate(long id) {
        return Optional.ofNullable(menuMapper.selectMenuRowByIdForUpdate(id));
    }

    @Override
    public boolean hasActiveChildMenuForUpdate(long parentId) {
        return menuMapper.selectActiveChildIdForUpdate(parentId) != null;
    }

    @Override
    public Set<Long> findRoleDeptIds(long roleId) {
        return Set.copyOf(roleDeptMapper.selectActiveDeptIds(roleId));
    }

    @Override
    public List<RoleScopeGrant> findEnabledRoleScopeGrants(long userId) {
        return userRoleMapper.selectEnabledRoleScopeGrants(userId);
    }

    @Override
    public List<RoleMenuRow> findRoleGrantedMenuRows(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        return menuMapper.selectRoleGrantedMenuRows(Set.copyOf(roleIds));
    }

    @Override
    public Set<Long> findRoleDeptIdsByRoleIds(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(roleDeptMapper.selectActiveDeptIdsByRoleIds(Set.copyOf(roleIds)));
    }

    @Override
    public Set<Long> lockActiveDeptIds(long roleId) {
        return Set.copyOf(roleDeptMapper.selectActiveDeptIdsForUpdate(roleId));
    }

    @Override
    public boolean hasActiveDeptReferenceForUpdate(long deptId) {
        return roleDeptMapper.selectActiveBindingIdForUpdate(deptId) != null;
    }

    @Override
    public long createMenu(long parentId, String name, int type, String perms, String path, String icon,
                           int sort, int status, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        var po = new MenuPO();
        po.setId(IdWorker.getId());
        po.setParentId(parentId);
        po.setName(name);
        po.setType(type);
        po.setPerms(perms);
        po.setPath(path);
        po.setIcon(icon);
        po.setSort(sort);
        po.setStatus(status);
        po.setCreator(operator);
        po.setCreateTime(millis);
        po.setUpdater(operator);
        po.setUpdateTime(millis);
        po.setDeletedMillis(0L);
        if (menuMapper.insert(po) != 1 || po.getId() == null) {
            throw new IllegalStateException("菜单插入未返回有效 ID");
        }
        return po.getId();
    }

    @Override
    public void updateMenu(long id, long parentId, String name, int type, String perms, String path, String icon,
                           int sort, int status, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        menuMapper.updateMenuProfile(id, parentId, name, type, perms, path, icon, sort, status, operator, millis);
    }

    @Override
    public void logicalDeleteMenu(long id, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        menuMapper.logicalDelete(id, operator, millis);
    }

    @Override
    public void logicalDeleteRoleMenusByMenu(long menuId, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        roleMenuMapper.logicalDeleteByMenu(menuId, operator, millis);
    }

    @Override
    public void setRoleDepts(long roleId, Set<Long> removeDeptIds, Set<Long> addDeptIds, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        if (removeDeptIds != null && !removeDeptIds.isEmpty()) {
            roleDeptMapper.logicalDeleteByDepts(roleId, removeDeptIds, operator, millis);
        }
        if (addDeptIds != null && !addDeptIds.isEmpty()) {
            List<RoleDeptPO> rows = addDeptIds.stream()
                    .map(deptId -> RoleDeptPO.of(IdWorker.getId(), roleId, deptId, operator, millis))
                    .toList();
            roleDeptMapper.insertBatch(rows);
        }
    }

    @Override
    public void logicalDeleteRoleDepts(long roleId, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        roleDeptMapper.logicalDeleteByRole(roleId, operator, millis);
    }

    @Override
    public void updateRoleDataScope(long roleId, int dataScope, long operator, Instant now) {
        Instant millis = now.truncatedTo(ChronoUnit.MILLIS);
        roleMapper.updateDataScope(roleId, dataScope, operator, millis);
    }

    private static RoleView toView(RolePO row) {
        return new RoleView(row.getId(), row.getCode(), row.getName(), row.getDataScope(), row.getSort(),
                row.getStatus(), row.getRemark());
    }
}
