-- 01 Infra 模块：创建本地文件存储元数据表（sys_file_object）与业务单据附件关联表（crm_biz_attachment）。

CREATE TABLE sys_file_object
(
    id             BIGINT       NOT NULL                                COMMENT '主键雪花 ID',
    storage_type   VARCHAR(32)  NOT NULL DEFAULT 'LOCAL'                COMMENT '存储方式（LOCAL）',
    relative_path  VARCHAR(500) NOT NULL                                COMMENT '相对存储路径（YYYY/MM/uuid.ext）',
    original_name  VARCHAR(255) NOT NULL                                COMMENT '原始文件名',
    extension      VARCHAR(32)  NOT NULL                                COMMENT '小写文件扩展名（不含点号）',
    content_type   VARCHAR(128) NOT NULL                                COMMENT '安全映射后的 MIME 类型',
    size_bytes     BIGINT       NOT NULL                                COMMENT '文件字节大小',
    sha256         VARCHAR(64)  NOT NULL                                COMMENT '文件内容 SHA-256 摘要（十六进制）',
    biz_type       VARCHAR(32)      NULL                                COMMENT '直属业务类型（如 company_logo、customer 等）',
    biz_id         BIGINT           NULL                                COMMENT '直属业务主键 ID',
    creator        BIGINT       NOT NULL DEFAULT 0                      COMMENT '上传人用户 ID',
    create_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)   COMMENT '上传时间（UTC）',
    updater        BIGINT       NOT NULL DEFAULT 0                      COMMENT '更新人用户 ID',
    update_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT       NOT NULL DEFAULT 0                      COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_sys_file_biz (biz_type, biz_id, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '系统文件存储元数据表';

CREATE TABLE crm_biz_attachment
(
    id             BIGINT       NOT NULL                                COMMENT '主键雪花 ID',
    biz_type       VARCHAR(32)  NOT NULL                                COMMENT '业务类型（customer/inquiry/quotation/order）',
    biz_id         BIGINT       NOT NULL                                COMMENT '业务单据主键 ID',
    file_id        BIGINT       NOT NULL                                COMMENT '关联文件 ID（逻辑关联 sys_file_object.id）',
    category       VARCHAR(64)      NULL                                COMMENT '附件分类（如 合同/PI、规格书）',
    remark         VARCHAR(255)     NULL                                COMMENT '备注说明',
    creator        BIGINT       NOT NULL DEFAULT 0                      COMMENT '上传人用户 ID',
    create_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)   COMMENT '创建时间（UTC）',
    updater        BIGINT       NOT NULL DEFAULT 0                      COMMENT '更新人用户 ID',
    update_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT       NOT NULL DEFAULT 0                      COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_biz_attachment_biz (biz_type, biz_id, deleted_millis),
    KEY idx_crm_biz_attachment_file (file_id, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸业务单据附件关联表';
