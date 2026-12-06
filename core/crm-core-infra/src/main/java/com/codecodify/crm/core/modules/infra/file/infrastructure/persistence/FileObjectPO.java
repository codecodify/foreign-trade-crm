package com.codecodify.crm.core.modules.infra.file.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.infra.file.domain.model.FileObject;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 系统文件元数据持久化对象，对应表 {@code sys_file_object}。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("sys_file_object")
public class FileObjectPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String storageType;
    private String relativePath;
    private String originalName;
    private String extension;
    private String contentType;
    private Long sizeBytes;
    private String sha256;
    private String bizType;
    private Long bizId;

    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static FileObjectPO fromNew(FileObject file, long operator, Instant now) {
        var po = new FileObjectPO();
        po.setStorageType(file.storageType());
        po.setRelativePath(file.relativePath());
        po.setOriginalName(file.originalName());
        po.setExtension(file.extension());
        po.setContentType(file.contentType());
        po.setSizeBytes(file.sizeBytes());
        po.setSha256(file.sha256());
        po.setBizType(file.bizType());
        po.setBizId(file.bizId());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    FileObject toDomain() {
        return new FileObject(
                id,
                storageType,
                relativePath,
                originalName,
                extension,
                contentType,
                sizeBytes == null ? 0L : sizeBytes,
                sha256,
                bizType,
                bizId,
                creator == null ? 0L : creator,
                createTime);
    }
}
