package com.codecodify.crm.core.modules.system.user.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

/** 用户表数据访问接口，负责 sys_user 的查询、行锁读取与逻辑删除。 */
@Mapper
public interface UserMapper extends BaseMapper<UserPO> {

    /** 查询给定 ID 中未删除且启用的用户 ID。 */
    @Select("""
            <script>
            SELECT id FROM sys_user WHERE deleted_millis = 0 AND status = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Long> selectEnabledIds(@Param("ids") Collection<Long> ids);

    /** 查询挂靠任一给定部门的未删除用户（含禁用），按 ID 升序。 */
    @Select("""
            <script>
            SELECT * FROM sys_user WHERE deleted_millis = 0 AND dept_id IN
            <foreach collection="deptIds" item="deptId" open="(" separator="," close=")">#{deptId}</foreach>
            ORDER BY id
            </script>
            """)
    List<UserPO> selectByDeptIds(@Param("deptIds") Collection<Long> deptIds);

    /** 是否存在未删除的同名登录账号。 */
    @Select("""
            SELECT id FROM sys_user WHERE username = #{username} AND deleted_millis = 0 LIMIT 1
            """)
    Long selectActiveIdByUsername(@Param("username") String username);

    /** 强制通过主键加行锁查询目标用户，避免按账号索引扫描时锁住其他记录。 */
    @Select("""
            SELECT id FROM sys_user FORCE INDEX (PRIMARY)
            WHERE id = #{id} AND deleted_millis = 0 AND username = #{username}
            FOR UPDATE
            """)
    Long selectIdMatchingUsernameForUpdate(@Param("id") long id, @Param("username") String username);

    /** 按账号查询未删除用户的登录凭据（含密码哈希），仅限认证逻辑使用。 */
    @Select("""
            SELECT id, password AS passwordHash, status, dept_id, password_change_required
            FROM sys_user WHERE username = #{username} AND deleted_millis = 0 LIMIT 1
            """)
    UserCredential selectCredentialByUsername(@Param("username") String username);

    /** 按主键无锁查询未删除用户的登录凭据，供只读认证流程使用。 */
    @Select("""
            SELECT id, password AS passwordHash, status, dept_id, password_change_required
            FROM sys_user WHERE id = #{id} AND deleted_millis = 0
            """)
    UserCredential selectCredentialById(@Param("id") long id);

    /** 加行锁实时查询登录凭据，供登录与禁用并发发生时复核用户最新状态。 */
    @Select("""
            SELECT id, password AS passwordHash, status, dept_id, password_change_required
            FROM sys_user WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    UserCredential selectCredentialByIdForUpdate(@Param("id") long id);

    /** 按主键加行锁读取未删除用户，不存在返回 null。 */
    @Select("""
            SELECT *
            FROM sys_user
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    UserPO selectByIdForUpdate(@Param("id") long id);

    /**
     * 检查部门下是否存在未删除且启用的用户（加锁查询首条命中记录）。
     * 供部门删除前置检查使用；调用方必须已锁定部门行。
     */
    @Select("""
            SELECT id FROM sys_user
            WHERE dept_id = #{deptId} AND status = 0 AND deleted_millis = 0
            ORDER BY id
            LIMIT 1
            FOR UPDATE
            """)
    Long selectEnabledUserIdByDeptForUpdate(@Param("deptId") long deptId);

    /** 逻辑删除并写入审计字段，返回影响行数。 */
    @Update("""
            UPDATE sys_user
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id, @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime, @Param("deletedMillis") long deletedMillis);
}
