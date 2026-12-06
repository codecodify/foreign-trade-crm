package com.codecodify.crm.core.modules.infra.api.file;

import java.util.Optional;

/**
 * 文件存储跨模块访问接口。
 */
public interface FileStorageApi {

    /** 按文件 ID 查询未删除文件元数据。 */
    Optional<FileObjectDto> getFile(long fileId);

    /** 判断指定文件 ID 是否存在且未删除。 */
    boolean exists(long fileId);

    /** 逻辑删除指定文件并清理无引用的本地磁盘文件。 */
    void deleteFile(long fileId);
}
