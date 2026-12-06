package com.codecodify.crm.core.modules.infra.file.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/**
 * 业务单据附件关联表（{@code crm_biz_attachment}）MyBatis-Plus Mapper。
 */
@Mapper
public interface BizAttachmentMapper extends BaseMapper<BizAttachmentPO> {

    @Select("""
            SELECT *
            FROM crm_biz_attachment
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    BizAttachmentPO selectByIdForUpdate(@Param("id") long id);

    @Select("""
            SELECT *
            FROM crm_biz_attachment
            WHERE file_id = #{fileId} AND deleted_millis = 0
            ORDER BY id ASC
            """)
    List<BizAttachmentPO> selectByFileId(@Param("fileId") long fileId);

    @Select("""
            SELECT COUNT(*)
            FROM crm_biz_attachment
            WHERE file_id = #{fileId} AND deleted_millis = 0
            """)
    long countActiveByFileId(@Param("fileId") long fileId);

    @Select("""
            SELECT a.id            AS id,
                   a.biz_type      AS bizType,
                   a.biz_id        AS bizId,
                   a.file_id       AS fileId,
                   f.original_name AS originalName,
                   f.extension     AS extension,
                   f.content_type  AS contentType,
                   f.size_bytes    AS sizeBytes,
                   a.category      AS category,
                   a.remark        AS remark,
                   a.creator       AS creator,
                   a.create_time   AS createTime
            FROM crm_biz_attachment a
            INNER JOIN sys_file_object f ON a.file_id = f.id AND f.deleted_millis = 0
            WHERE a.biz_type = #{bizType}
              AND a.biz_id = #{bizId}
              AND a.deleted_millis = 0
            ORDER BY a.id DESC
            """)
    List<BizAttachmentJoinRow> selectAttachmentsByBiz(@Param("bizType") String bizType,
                                                      @Param("bizId") long bizId);

    @Update("""
            UPDATE crm_biz_attachment
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);

    record BizAttachmentJoinRow(
            long id,
            String bizType,
            long bizId,
            long fileId,
            String originalName,
            String extension,
            String contentType,
            long sizeBytes,
            String category,
            String remark,
            long creator,
            Instant createTime) {
    }
}
