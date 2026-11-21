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

/** 角色菜单授权表数据访问接口，负责授权差异写入及角色删除时的关联清理。 */
@Mapper
public interface RoleMenuMapper extends BaseMapper<RoleMenuPO> {

    /** 角色当前有效（未逻辑删除）关联的菜单 ID，按 ID 升序。 */
    @Select("""
            SELECT menu_id FROM sys_role_menu WHERE role_id = #{roleId} AND deleted_millis = 0 ORDER BY menu_id
            """)
    List<Long> selectActiveMenuIds(@Param("roleId") long roleId);

    /** 加锁实时查询角色已关联的菜单 ID。 */
    @Select("""
            SELECT menu_id FROM sys_role_menu
            WHERE role_id = #{roleId} AND deleted_millis = 0
            ORDER BY menu_id
            FOR UPDATE
            """)
    List<Long> selectActiveMenuIdsForUpdate(@Param("roleId") long roleId);

    /** 批量写入角色菜单授权记录（调用方负责生成主键 id 与时间戳）。 */
    @Insert("""
            <script>
            INSERT INTO sys_role_menu (id, role_id, menu_id, creator, create_time, updater, update_time, deleted_millis)
            VALUES
            <foreach collection="rows" item="row" separator=",">
                (#{row.id}, #{row.roleId}, #{row.menuId}, #{row.creator}, #{row.createTime},
                 #{row.updater}, #{row.updateTime}, #{row.deletedMillis})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("rows") Collection<RoleMenuPO> rows);

    /** 逻辑删除指定菜单关系并写审计，返回影响行数。 */
    @Update("""
            <script>
            UPDATE sys_role_menu
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE role_id = #{roleId} AND deleted_millis = 0 AND menu_id IN
            <foreach collection="menuIds" item="menuId" open="(" separator="," close=")">#{menuId}</foreach>
            </script>
            """)
    int logicalDeleteByMenus(@Param("roleId") long roleId, @Param("menuIds") Collection<Long> menuIds,
                             @Param("operator") long operator, @Param("updateTime") Instant updateTime);

    /** 逻辑删除角色全部菜单关系并写审计，返回影响行数。 */
    @Update("""
            UPDATE sys_role_menu
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE role_id = #{roleId} AND deleted_millis = 0
            """)
    int logicalDeleteByRole(@Param("roleId") long roleId, @Param("operator") long operator,
                            @Param("updateTime") Instant updateTime);

    /** 逻辑删除指定菜单的全部角色授权关系并写审计，返回影响行数。 */
    @Update("""
            UPDATE sys_role_menu
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE menu_id = #{menuId} AND deleted_millis = 0
            """)
    int logicalDeleteByMenu(@Param("menuId") long menuId, @Param("operator") long operator,
                            @Param("updateTime") Instant updateTime);
}
