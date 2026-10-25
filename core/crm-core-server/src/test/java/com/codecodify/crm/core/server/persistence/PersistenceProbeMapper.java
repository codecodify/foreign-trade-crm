package com.codecodify.crm.core.server.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PersistenceProbeMapper extends BaseMapper<PersistenceProbe> {

    @Select("""
            SELECT id, username, dept_id AS deptId
            FROM crm_persistence_probe
            WHERE id = #{id} AND deleted_millis = 0
            """)
    PersistenceProbeView selectView(@Param("id") Long id);
}
