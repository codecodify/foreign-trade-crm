package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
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

    /** 按 ID 查询未删除菜单行（含禁用），供祖先链判断；空集合返回空列表。 */
    @Select("""
            <script>
            SELECT id, parent_id, type, perms, status
            FROM sys_menu WHERE deleted_millis = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<MenuRow> selectMenuRowsByIds(@Param("ids") Collection<Long> ids);
}
