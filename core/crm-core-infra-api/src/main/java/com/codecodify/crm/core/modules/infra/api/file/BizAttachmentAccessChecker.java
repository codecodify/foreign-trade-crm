package com.codecodify.crm.core.modules.infra.api.file;

/**
 * 业务单据附件权限校验扩展接口：
 * 各业务模块针对自身 {@code bizType} 提供实现，确保上传、列表查询与下载环节均与所属单据的数据权限保持一致。
 */
public interface BizAttachmentAccessChecker {

    /** 负责的业务类型标识（小写，如 customer、inquiry、quotation、order、company_logo）。 */
    String bizType();

    /** 校验当前登录用户对指定业务单据的读权限，无权或不存在时抛出对应异常。 */
    void checkRead(long bizId);

    /** 校验当前登录用户对指定业务单据的写权限，无权、只读或不存在时抛出对应异常。 */
    void checkWrite(long bizId);
}
