package com.codecodify.crm.core.modules.system.user.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.user.application.dto.DeptFact;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 用户表数据访问接口。除 sys_user 外，还承担用户对 sys_dept 的引用保护锁定读：
 * 与部门子域共用"先锁部门行、再锁用户行"的统一锁顺序，均为有界当前读。
 */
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

    /** 按账号查询未删除用户的登录凭据投影（含密码哈希）；仅供认证子域。 */
    @Select("""
            SELECT id, password AS passwordHash, status, dept_id, password_change_required
            FROM sys_user WHERE username = #{username} AND deleted_millis = 0 LIMIT 1
            """)
    UserCredential selectCredentialByUsername(@Param("username") String username);

    /** 加行锁当前读登录凭据投影；供登录与禁用竞争下复核状态。 */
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
     * 有界当前读：用户被登记为负责人的第一个未删除部门（锁定该部门行）。
     * 供删除用户前的部门引用保护，锁顺序为先部门行后用户行。
     */
    @Select("""
            SELECT id FROM sys_dept
            WHERE leader_user_id = #{userId} AND deleted_millis = 0
            ORDER BY id
            LIMIT 1
            FOR UPDATE
            """)
    Long selectLeaderDeptIdForUpdate(@Param("userId") long userId);

    /**
     * 有界当前读：部门下第一个启用且未删除的用户（锁定该用户行）。
     * 供部门删除守卫使用；调用方必须已锁定部门行。
     */
    @Select("""
            SELECT id FROM sys_user
            WHERE dept_id = #{deptId} AND status = 0 AND deleted_millis = 0
            ORDER BY id
            LIMIT 1
            FOR UPDATE
            """)
    Long selectEnabledUserIdByDeptForUpdate(@Param("deptId") long deptId);

    /**
     * 加行锁当前读未删除部门的存在与状态事实。
     * 供用户挂靠部门的写入校验，与部门状态修改/删除保持一致的锁协议。
     */
    @Select("""
            SELECT id, status
            FROM sys_dept
            WHERE id = #{deptId} AND deleted_millis = 0
            FOR UPDATE
            """)
    DeptFact selectDeptForUpdate(@Param("deptId") long deptId);

    /** 逻辑删除并写入审计字段，返回影响行数。 */
    @Update("""
            UPDATE sys_user
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id, @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime, @Param("deletedMillis") long deletedMillis);
}
