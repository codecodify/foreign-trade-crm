package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/** 角色自定义部门范围关联表数据访问接口。 */
@Mapper
public interface RoleDeptMapper extends BaseMapper<RoleDeptPO> {

    /** 角色当前有效（未逻辑删除）关联的部门 ID，按 ID 升序。 */
    @Select("""
            SELECT dept_id FROM sys_role_dept WHERE role_id = #{roleId} AND deleted_millis = 0 ORDER BY dept_id
            """)
    List<Long> selectActiveDeptIds(@Param("roleId") long roleId);

    /** 查询多个角色当前有效关联的去重部门 ID，按 ID 升序。 */
    @Select("""
            <script>
            SELECT DISTINCT dept_id FROM sys_role_dept
            WHERE deleted_millis = 0 AND role_id IN
            <foreach collection="roleIds" item="roleId" open="(" separator="," close=")">#{roleId}</foreach>
            ORDER BY dept_id
            </script>
            """)
    List<Long> selectActiveDeptIdsByRoleIds(@Param("roleIds") Collection<Long> roleIds);

    /** 加锁实时查询角色已关联的部门 ID。 */
    @Select("""
            SELECT dept_id FROM sys_role_dept
            WHERE role_id = #{roleId} AND deleted_millis = 0
            ORDER BY dept_id
            FOR UPDATE
            """)
    List<Long> selectActiveDeptIdsForUpdate(@Param("roleId") long roleId);

    /** 批量写入角色部门关联记录。 */
    @Insert("""
            <script>
            INSERT INTO sys_role_dept (id, role_id, dept_id, creator, create_time, updater, update_time, deleted_millis)
            VALUES
            <foreach collection="rows" item="row" separator=",">
                (#{row.id}, #{row.roleId}, #{row.deptId}, #{row.creator}, #{row.createTime},
                 #{row.updater}, #{row.updateTime}, #{row.deletedMillis})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("rows") Collection<RoleDeptPO> rows);

    /** 逻辑删除指定角色的部分部门关联并写审计，返回影响行数。 */
    @Update("""
            <script>
            UPDATE sys_role_dept
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE role_id = #{roleId} AND deleted_millis = 0 AND dept_id IN
            <foreach collection="deptIds" item="deptId" open="(" separator="," close=")">#{deptId}</foreach>
            </script>
            """)
    int logicalDeleteByDepts(@Param("roleId") long roleId, @Param("deptIds") Collection<Long> deptIds,
                             @Param("operator") long operator, @Param("updateTime") Instant updateTime);

    /** 逻辑删除角色全部部门关联并写审计，返回影响行数。 */
    @Update("""
            UPDATE sys_role_dept
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE role_id = #{roleId} AND deleted_millis = 0
            """)
    int logicalDeleteByRole(@Param("roleId") long roleId, @Param("operator") long operator,
                            @Param("updateTime") Instant updateTime);

    /** 加行锁查询部门是否被任意有效角色自定义数据范围引用。 */
    @Select("""
            SELECT id FROM sys_role_dept
            WHERE dept_id = #{deptId} AND deleted_millis = 0
            LIMIT 1 FOR UPDATE
            """)
    Long selectActiveBindingIdForUpdate(@Param("deptId") long deptId);
}
