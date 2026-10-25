package com.codecodify.crm.core.modules.system.dept.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/** 部门表数据访问接口。 */
@Mapper
public interface DeptMapper extends BaseMapper<DeptPO> {

    /** 查询给定 ID 中未删除的部门 ID。 */
    @Select("""
            <script>
            SELECT id FROM sys_dept WHERE deleted_millis = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Long> selectActiveIds(@Param("ids") Collection<Long> ids);

    /** 查询指定部门的全部后代 ID（不含自身）。 */
    @Select("""
            SELECT id
            FROM sys_dept
            WHERE deleted_millis = 0
              AND LOCATE(CONCAT(',', #{deptId}, ','), CONCAT(',', ancestors, ',')) > 0
            """)
    List<Long> selectDescendantIds(@Param("deptId") long deptId);

    /** 按主键加行锁读取未删除部门，不存在返回 null。 */
    @Select("""
            SELECT *
            FROM sys_dept
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    DeptPO selectByIdForUpdate(@Param("id") long id);

    /** 调用方先锁父行；这里使用有界当前读，不能复用外层 RR 事务的旧快照。 */
    @Select("""
            SELECT id FROM sys_dept
            WHERE parent_id = #{parentId} AND deleted_millis = 0
            ORDER BY id
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveChildIdForUpdate(@Param("parentId") long parentId);

    /** 逻辑删除并写入审计字段，返回影响行数。 */
    @Update("""
            UPDATE sys_dept
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id, @Param("operator") long operator,
                              @Param("updateTime") Instant updateTime, @Param("deletedMillis") long deletedMillis);
}
