package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/** 角色与权限的 MyBatis 适配：实现只读查询端口与授权写入端口；ORM 对象只在基础设施内使用。 */
@Repository
public class RolePersistenceAdapter implements RoleQueryPort, RoleAssignmentPort {

    private final RoleMapper roleMapper;
    private final MenuMapper menuMapper;
    private final UserRoleMapper userRoleMapper;

    public RolePersistenceAdapter(RoleMapper roleMapper, MenuMapper menuMapper, UserRoleMapper userRoleMapper) {
        this.roleMapper = roleMapper;
        this.menuMapper = menuMapper;
        this.userRoleMapper = userRoleMapper;
    }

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
    public List<MenuRow> findMenuRowsByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return menuMapper.selectMenuRowsByIds(Set.copyOf(ids));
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
    public void assignUserRoleIfAbsent(long userId, long roleId, long operator, Instant now) {
        if (userRoleMapper.selectActiveId(userId, roleId) != null) {
            return;
        }
        UserRolePO row = new UserRolePO();
        row.setUserId(userId);
        row.setRoleId(roleId);
        row.setCreator(operator);
        row.setCreateTime(now);
        row.setUpdater(operator);
        row.setUpdateTime(now);
        userRoleMapper.insert(row);
    }
}
