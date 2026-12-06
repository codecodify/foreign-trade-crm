package com.codecodify.crm.core.modules.infra.file.application.port;

import java.nio.file.Path;

/**
 * 本地文件二进制读写端口。
 */
public interface FileBinaryStoragePort {

    void write(String relativePath, byte[] bytes);

    Path resolveExisting(String relativePath);

    void deleteQuietly(String relativePath);
}
