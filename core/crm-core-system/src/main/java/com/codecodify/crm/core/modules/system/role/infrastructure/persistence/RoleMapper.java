package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/** 角色表数据访问；启用/未删除过滤在此统一收口。 */
@Mapper
public interface RoleMapper extends BaseMapper<RolePO> {

    /** 查询给定 ID 中存在、启用且未删除的角色 ID。 */
    @Select("""
            <script>
            SELECT id FROM sys_role WHERE deleted_millis = 0 AND status = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Long> selectEnabledIds(@Param("ids") Collection<Long> ids);

    /** 按编码查询启用且未删除的角色授予；用于种子绑定等内部编排。 */
    @Select("""
            SELECT id, code FROM sys_role WHERE code = #{code} AND deleted_millis = 0 AND status = 0
            """)
    List<RoleGrant> selectEnabledGrantByCode(@Param("code") String code);
}
