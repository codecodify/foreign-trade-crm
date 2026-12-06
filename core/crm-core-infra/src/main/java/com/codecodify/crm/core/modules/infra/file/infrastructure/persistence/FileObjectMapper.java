package com.codecodify.crm.core.modules.infra.file.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;

/**
 * 系统文件元数据表（{@code sys_file_object}）MyBatis-Plus Mapper。
 */
@Mapper
public interface FileObjectMapper extends BaseMapper<FileObjectPO> {

    @Select("""
            SELECT *
            FROM sys_file_object
            WHERE id = #{id} AND deleted_millis = 0
            """)
    FileObjectPO selectRawById(@Param("id") long id);

    @Select("""
            SELECT *
            FROM sys_file_object
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    FileObjectPO selectByIdForUpdate(@Param("id") long id);

    @Update("""
            UPDATE sys_file_object
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);
}
