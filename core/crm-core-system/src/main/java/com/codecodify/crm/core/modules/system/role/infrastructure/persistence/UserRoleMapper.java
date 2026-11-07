package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 用户角色授权表数据访问；启用角色授予查询关联 sys_role。 */
@Mapper
public interface UserRoleMapper extends BaseMapper<UserRolePO> {

    /** 用户启用且有效授权的角色授予：关联未删除、角色启用且未删除，按角色 ID 升序。 */
    @Select("""
            SELECT r.id AS id, r.code AS code
            FROM sys_user_role ur
            JOIN sys_role r ON r.id = ur.role_id
            WHERE ur.user_id = #{userId} AND ur.deleted_millis = 0
              AND r.deleted_millis = 0 AND r.status = 0
            ORDER BY r.id
            """)
    List<RoleGrant> selectEnabledRoleGrants(@Param("userId") long userId);

    /** 是否存在未删除的同一用户-角色授权。 */
    @Select("""
            SELECT id FROM sys_user_role
            WHERE user_id = #{userId} AND role_id = #{roleId} AND deleted_millis = 0 LIMIT 1
            """)
    Long selectActiveId(@Param("userId") long userId, @Param("roleId") long roleId);
}
