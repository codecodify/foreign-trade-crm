package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 角色表数据访问接口，统一在此过滤逻辑删除与启用状态。 */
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

    /** 按编码查询启用且未删除的角色记录（用于初始化绑定 BOSS 等内部流程）。 */
    @Select("""
            SELECT id, code FROM sys_role WHERE code = #{code} AND deleted_millis = 0 AND status = 0
            """)
    List<RoleGrant> selectEnabledGrantByCode(@Param("code") String code);

    /** 角色详情视图（含禁用，未删除）。 */
    @Select("""
            SELECT id, code, name, data_scope, sort, status, remark
            FROM sys_role WHERE id = #{id} AND deleted_millis = 0
            """)
    RoleView selectRoleView(@Param("id") long id);

    /** 是否存在未删除的同编码角色（含禁用）。 */
    @Select("""
            SELECT id FROM sys_role WHERE code = #{code} AND deleted_millis = 0 LIMIT 1
            """)
    Long selectActiveIdByCode(@Param("code") String code);

    /** 加行锁查询目标角色基本信息；已删除或不存在返回 null。 */
    @Select("""
            SELECT id, code, data_scope, status
            FROM sys_role WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    RoleSnapshot selectRoleSnapshotForUpdate(@Param("id") long id);

    /** 加行锁查询 BOSS 角色基本信息，用于串行化角色管理写操作。 */
    @Select("""
            SELECT id, code, data_scope, status
            FROM sys_role WHERE code = 'BOSS' AND deleted_millis = 0
            FOR UPDATE
            """)
    RoleSnapshot selectBossSnapshotForUpdate();

    /** 未删除角色视图，不存在返回空。 */
    default Optional<RoleView> findRoleView(long id) {
        return Optional.ofNullable(selectRoleView(id));
    }

    /** 查询未删除角色基本信息，不存在返回空。 */
    default Optional<RoleSnapshot> findRoleSnapshotForUpdate(long id) {
        return Optional.ofNullable(selectRoleSnapshotForUpdate(id));
    }

    /** 查询未删除 BOSS 角色基本信息，不存在返回空。 */
    default Optional<RoleSnapshot> findBossSnapshotForUpdate() {
        return Optional.ofNullable(selectBossSnapshotForUpdate());
    }

    /** 按 ID 升序锁定未删除角色。 */
    @Select("""
            <script>
            SELECT id, code, data_scope, status FROM sys_role
            WHERE deleted_millis = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            ORDER BY id
            FOR UPDATE
            </script>
            """)
    List<RoleSnapshot> selectSnapshotsForUpdate(@Param("ids") Collection<Long> ids);

    /** 更新角色资料。remark 允许写成空，表示清除备注。 */
    @org.apache.ibatis.annotations.Update("""
            UPDATE sys_role
            SET name = #{name}, sort = #{sort}, status = #{status}, remark = #{remark},
                updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int updateProfile(@Param("id") long id, @Param("name") String name, @Param("sort") int sort,
                      @Param("status") int status, @Param("remark") String remark,
                      @Param("operator") long operator, @Param("updateTime") java.time.Instant updateTime);

    /** 按主键唯一值设置 deleted_millis 完成逻辑删除。 */
    @org.apache.ibatis.annotations.Update("""
            UPDATE sys_role
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDelete(@Param("id") long id, @Param("operator") long operator,
                      @Param("updateTime") java.time.Instant updateTime);

    /** 更新角色的数据范围 (dataScope)。 */
    @org.apache.ibatis.annotations.Update("""
            UPDATE sys_role
            SET data_scope = #{dataScope}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int updateDataScope(@Param("id") long id, @Param("dataScope") int dataScope,
                        @Param("operator") long operator, @Param("updateTime") java.time.Instant updateTime);
}
