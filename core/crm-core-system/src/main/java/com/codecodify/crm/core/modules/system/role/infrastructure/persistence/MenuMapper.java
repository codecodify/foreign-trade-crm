package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuView;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleMenuRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 菜单（权限）表数据访问。授予菜单查询经 sys_role_menu 关联，仅返回启用且未删除的菜单；
 * 祖先查询返回未删除菜单（含禁用），供内存判定祖先链有效性。
 */
@Mapper
public interface MenuMapper extends BaseMapper<MenuPO> {

    /** 给定角色通过有效授权关联到的启用、未删除菜单行（含目录/菜单/按钮）。 */
    @Select("""
            <script>
            SELECT m.id, m.parent_id, m.type, m.perms, m.status
            FROM sys_menu m
            JOIN sys_role_menu rm ON rm.menu_id = m.id
            WHERE rm.role_id IN
            <foreach collection="roleIds" item="roleId" open="(" separator="," close=")">#{roleId}</foreach>
              AND rm.deleted_millis = 0 AND m.deleted_millis = 0 AND m.status = 0
            </script>
            """)
    List<MenuRow> selectGrantedMenuRows(@Param("roleIds") Collection<Long> roleIds);

    /** 给定角色各自关联到的启用、未删除菜单行（保留 roleId 供按角色隔离计算数据范围）。 */
    @Select("""
            <script>
            SELECT rm.role_id AS roleId, m.id AS id, m.parent_id AS parentId,
                   m.type AS type, m.perms AS perms, m.status AS status
            FROM sys_menu m
            JOIN sys_role_menu rm ON rm.menu_id = m.id
            WHERE rm.role_id IN
            <foreach collection="roleIds" item="roleId" open="(" separator="," close=")">#{roleId}</foreach>
              AND rm.deleted_millis = 0 AND m.deleted_millis = 0 AND m.status = 0
            </script>
            """)
    List<RoleMenuRow> selectRoleGrantedMenuRows(@Param("roleIds") Collection<Long> roleIds);

    /** 平铺菜单列表（未删除，含禁用），按 sort,id 升序。 */
    @Select("""
            SELECT id, parent_id, name, type, perms, sort, status
            FROM sys_menu WHERE deleted_millis = 0
            ORDER BY sort, id
            """)
    List<MenuView> selectAllMenuViews();

    @Select("""
            SELECT id, parent_id, type, perms, status
            FROM sys_menu WHERE deleted_millis = 0
            ORDER BY id
            """)
    List<MenuRow> selectAllMenuRows();

    /** 加锁实时查询未删除菜单行（含禁用）。 */
    @Select("""
            <script>
            SELECT id, parent_id, type, perms, status
            FROM sys_menu WHERE deleted_millis = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            ORDER BY id
            FOR UPDATE
            </script>
            """)
    List<MenuRow> selectMenuRowsByIdsForUpdate(@Param("ids") Collection<Long> ids);

    /** 加锁实时查询角色已授予且启用的菜单行。 */
    @Select("""
            <script>
            SELECT m.id, m.parent_id, m.type, m.perms, m.status
            FROM sys_menu m
            JOIN sys_role_menu rm ON rm.menu_id = m.id
            WHERE rm.role_id IN
            <foreach collection="roleIds" item="roleId" open="(" separator="," close=")">#{roleId}</foreach>
              AND rm.deleted_millis = 0 AND m.deleted_millis = 0 AND m.status = 0
            FOR UPDATE
            </script>
            """)
    List<MenuRow> selectGrantedMenuRowsForUpdate(@Param("roleIds") Collection<Long> roleIds);

    /** 加行锁实时查询单行未删除菜单（含禁用）。 */
    @Select("""
            SELECT id, parent_id, type, perms, status
            FROM sys_menu WHERE deleted_millis = 0 AND id = #{id}
            FOR UPDATE
            """)
    MenuRow selectMenuRowByIdForUpdate(@Param("id") long id);

    /** 加锁实时检查是否存在未删除的子菜单，返回首个匹配子菜单的 ID。 */
    @Select("""
            SELECT id FROM sys_menu
            WHERE parent_id = #{parentId} AND deleted_millis = 0
            LIMIT 1 FOR UPDATE
            """)
    Long selectActiveChildIdForUpdate(@Param("parentId") long parentId);

    /** 按主键唯一值设置 deleted_millis 完成逻辑删除。 */
    @org.apache.ibatis.annotations.Update("""
            UPDATE sys_menu
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDelete(@Param("id") long id, @Param("operator") long operator,
                      @Param("updateTime") java.time.Instant updateTime);

    /** 更新菜单各项属性。 */
    @org.apache.ibatis.annotations.Update("""
            UPDATE sys_menu
            SET parent_id = #{parentId}, name = #{name}, type = #{type}, perms = #{perms},
                path = #{path}, icon = #{icon}, sort = #{sort}, status = #{status},
                updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int updateMenuProfile(@Param("id") long id, @Param("parentId") long parentId, @Param("name") String name,
                          @Param("type") int type, @Param("perms") String perms, @Param("path") String path,
                          @Param("icon") String icon, @Param("sort") int sort, @Param("status") int status,
                          @Param("operator") long operator, @Param("updateTime") java.time.Instant updateTime);
}
