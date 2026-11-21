package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleScopeGrant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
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

    /** 用户启用且有效授权的角色及其数据范围。 */
    @Select("""
            SELECT r.id AS id, r.code AS code, r.data_scope AS dataScope
            FROM sys_user_role ur
            JOIN sys_role r ON r.id = ur.role_id
            WHERE ur.user_id = #{userId} AND ur.deleted_millis = 0
              AND r.deleted_millis = 0 AND r.status = 0
            ORDER BY r.id
            """)
    List<RoleScopeGrant> selectEnabledRoleScopeGrants(@Param("userId") long userId);

    /** 是否存在未删除的同一用户-角色授权。 */
    @Select("""
            SELECT id FROM sys_user_role
            WHERE user_id = #{userId} AND role_id = #{roleId} AND deleted_millis = 0 LIMIT 1
            """)
    Long selectActiveId(@Param("userId") long userId, @Param("roleId") long roleId);

    /** 用户当前有效（未逻辑删除）关联的角色 ID，按 ID 升序；含已绑定的禁用角色。 */
    @Select("""
            SELECT role_id FROM sys_user_role WHERE user_id = #{userId} AND deleted_millis = 0 ORDER BY role_id
            """)
    List<Long> selectActiveRoleIds(@Param("userId") long userId);

    /** 加锁实时查询用户已关联的角色 ID。 */
    @Select("""
            SELECT role_id FROM sys_user_role
            WHERE user_id = #{userId} AND deleted_millis = 0
            ORDER BY role_id
            FOR UPDATE
            """)
    List<Long> selectActiveRoleIdsForUpdate(@Param("userId") long userId);

    /**
     * 加锁实时检查角色是否仍被用户关联（仅锁关联行，避免倒序等待用户行锁）。
     * 删除用户时会在同一事务中解绑角色且用户 ID 不复用，仅排除当前视图中已知的历史孤儿关联，
     * 其余关联均视为有效引用。
     */
    @Select("""
            SELECT ur.id
            FROM sys_user_role ur
            WHERE ur.role_id = #{roleId} AND ur.deleted_millis = 0
              AND NOT EXISTS (
                SELECT 1
                FROM sys_user_role prior_ref
                LEFT JOIN sys_user u ON u.id = prior_ref.user_id AND u.deleted_millis = 0
                WHERE prior_ref.id = ur.id AND u.id IS NULL
              )
            LIMIT 1 FOR UPDATE OF ur
            """)
    Long selectBlockingReferenceForUpdate(@Param("roleId") long roleId);

    /** 加锁实时检查 BOSS 绑定（BOSS 角色默认启用且不可删除，此处不倒序锁角色行）。 */
    @Select("""
            SELECT ur.id FROM sys_user_role ur
            JOIN sys_role r ON r.id = ur.role_id
            WHERE ur.user_id = #{userId} AND ur.deleted_millis = 0
              AND r.code = 'BOSS' AND r.deleted_millis = 0 AND r.status = 0
            LIMIT 1 FOR UPDATE OF ur
            """)
    Long selectActiveBossBindingIdForUpdate(@Param("userId") long userId);

    /** 批量写入用户角色授权记录（调用方负责生成主键 id 与时间戳）。 */
    @Insert("""
            <script>
            INSERT INTO sys_user_role (id, user_id, role_id, creator, create_time, updater, update_time, deleted_millis)
            VALUES
            <foreach collection="rows" item="row" separator=",">
                (#{row.id}, #{row.userId}, #{row.roleId}, #{row.creator}, #{row.createTime},
                 #{row.updater}, #{row.updateTime}, #{row.deletedMillis})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("rows") Collection<UserRolePO> rows);

    /** 加锁实时查询用户已启用角色的授权记录。 */
    @Select("""
            SELECT r.id AS id, r.code AS code
            FROM sys_user_role ur
            JOIN sys_role r ON r.id = ur.role_id
            WHERE ur.user_id = #{userId} AND ur.deleted_millis = 0
              AND r.deleted_millis = 0 AND r.status = 0
            ORDER BY r.id
            FOR UPDATE
            """)
    List<RoleGrant> selectEnabledRoleGrantsForUpdate(@Param("userId") long userId);

    /** 逻辑删除指定角色关系并写审计，返回影响行数。 */
    @Update("""
            <script>
            UPDATE sys_user_role
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE user_id = #{userId} AND deleted_millis = 0 AND role_id IN
            <foreach collection="roleIds" item="roleId" open="(" separator="," close=")">#{roleId}</foreach>
            </script>
            """)
    int logicalDeleteByRoles(@Param("userId") long userId, @Param("roleIds") Collection<Long> roleIds,
                             @Param("operator") long operator, @Param("updateTime") Instant updateTime);

    /** 逻辑删除用户全部角色关系并写审计，返回影响行数。 */
    @Update("""
            UPDATE sys_user_role
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE user_id = #{userId} AND deleted_millis = 0
            """)
    int logicalDeleteByUser(@Param("userId") long userId, @Param("operator") long operator,
                            @Param("updateTime") Instant updateTime);
}
