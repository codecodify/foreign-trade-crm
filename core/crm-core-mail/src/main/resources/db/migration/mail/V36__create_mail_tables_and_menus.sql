-- 01 Mail 模块：创建外贸企业邮箱账号配置表（crm_mail_account）、业务邮件往来表（crm_mail_message）与菜单权限种子（接续 V34 的 sys_menu ID 133、sys_role_menu ID 354）。

CREATE TABLE crm_mail_account
(
    id                 BIGINT       NOT NULL                                COMMENT '主键雪花 ID',
    owner_user_id      BIGINT       NOT NULL                                COMMENT '归属销售或员工用户 ID',
    display_name       VARCHAR(100) NOT NULL                                COMMENT '发件显示名称（如 Alice Wang）',
    email_address      VARCHAR(255) NOT NULL                                COMMENT '绑定邮箱地址',
    smtp_host          VARCHAR(255) NOT NULL                                COMMENT 'SMTP 服务器地址',
    smtp_port          INT          NOT NULL DEFAULT 465                    COMMENT 'SMTP 端口（常见 465 SSL 或 587 STARTTLS）',
    smtp_ssl           TINYINT(1)   NOT NULL DEFAULT 1                      COMMENT 'SMTP 是否启用 SSL/TLS：1 SSL，0 STARTTLS/明文',
    imap_host          VARCHAR(255) NOT NULL                                COMMENT 'IMAP 服务器地址',
    imap_port          INT          NOT NULL DEFAULT 993                    COMMENT 'IMAP 端口（常见 993 SSL）',
    imap_ssl           TINYINT(1)   NOT NULL DEFAULT 1                      COMMENT 'IMAP 是否启用 SSL/TLS：1 启用，0 关闭',
    username           VARCHAR(255) NOT NULL                                COMMENT 'SMTP/IMAP 登录用户名',
    encrypted_password VARCHAR(512) NOT NULL                                COMMENT 'AES-256-GCM 加密后的邮箱密码或客户端授权码',
    signature_html     TEXT             NULL                                COMMENT '邮件签名（已净化 HTML）',
    enabled            TINYINT(1)   NOT NULL DEFAULT 1                      COMMENT '是否启用：1 启用，0 停用',
    sync_enabled       TINYINT(1)   NOT NULL DEFAULT 1                      COMMENT '是否参与后台自动收取同步：1 启用，0 停用',
    last_sync_uid      BIGINT           NULL                                COMMENT '上次已同步的最大 IMAP UID',
    last_sync_time     DATETIME(3)      NULL                                COMMENT '上次同步完成时间（UTC）',
    last_sync_error    VARCHAR(500)     NULL                                COMMENT '最近一次同步或连接错误摘要',
    creator            BIGINT       NOT NULL DEFAULT 0                      COMMENT '创建人用户 ID',
    create_time        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)   COMMENT '创建时间（UTC）',
    updater            BIGINT       NOT NULL DEFAULT 0                      COMMENT '更新人用户 ID',
    update_time        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis     BIGINT       NOT NULL DEFAULT 0                      COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mail_account_owner_email (owner_user_id, email_address, deleted_millis),
    KEY idx_mail_account_sync (enabled, sync_enabled, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸企业邮箱账号配置表';

CREATE TABLE crm_mail_message
(
    id             BIGINT        NOT NULL                                COMMENT '主键雪花 ID',
    account_id     BIGINT        NOT NULL                                COMMENT '所属邮箱账号 ID（crm_mail_account.id）',
    owner_user_id  BIGINT        NOT NULL                                COMMENT '归属员工用户 ID',
    direction      VARCHAR(16)   NOT NULL                                COMMENT '收发方向：INBOUND 收件 / OUTBOUND 发件',
    message_uid    BIGINT            NULL                                COMMENT 'IMAP 文件夹消息 UID（发件或无 UID 时为 NULL）',
    rfc_message_id VARCHAR(255)      NULL                                COMMENT 'RFC 5322 Message-ID 头',
    in_reply_to    VARCHAR(255)      NULL                                COMMENT '所回复邮件的 Message-ID 头',
    subject        VARCHAR(500)  NOT NULL                                COMMENT '邮件主题',
    from_address   VARCHAR(255)  NOT NULL                                COMMENT '发件人邮箱地址',
    from_name      VARCHAR(255)      NULL                                COMMENT '发件人显示名称',
    to_addresses   VARCHAR(1000) NOT NULL                                COMMENT '收件人邮箱地址列表（逗号分隔）',
    cc_addresses   VARCHAR(1000)     NULL                                COMMENT '抄送人邮箱地址列表（逗号分隔）',
    body_text      MEDIUMTEXT        NULL                                COMMENT '纯文本正文',
    body_html      MEDIUMTEXT        NULL                                COMMENT '净化后的 HTML 正文',
    sent_at        DATETIME(3)   NOT NULL                                COMMENT '发送或接收时间（UTC）',
    customer_id    BIGINT            NULL                                COMMENT '自动或人工关联客户 ID（crm_customer.id）',
    contact_id     BIGINT            NULL                                COMMENT '自动或人工关联联系人 ID（crm_contact.id）',
    inquiry_id     BIGINT            NULL                                COMMENT '关联外贸询盘 ID（crm_inquiry.id）',
    read_flag      TINYINT(1)    NOT NULL DEFAULT 0                      COMMENT '已读标记：1 已读，0 未读',
    creator        BIGINT        NOT NULL DEFAULT 0                      COMMENT '创建人用户 ID',
    create_time    DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3)   COMMENT '创建时间（UTC）',
    updater        BIGINT        NOT NULL DEFAULT 0                      COMMENT '更新人用户 ID',
    update_time    DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT        NOT NULL DEFAULT 0                      COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mail_message_account_uid (account_id, message_uid, deleted_millis),
    KEY idx_mail_message_owner_sent (owner_user_id, sent_at, deleted_millis),
    KEY idx_mail_message_customer_sent (customer_id, sent_at, deleted_millis),
    KEY idx_mail_message_inquiry_sent (inquiry_id, sent_at, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸业务往来邮件表';

-- 活跃菜单冲突检查
INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V36种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id IN (134, 135, 136, 137)
    OR perms IN ('mail:account:query', 'mail:account:manage', 'mail:message:query', 'mail:message:send'))
LIMIT 1;

-- 活跃角色菜单冲突检查
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 355 AND 370
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (134, 0, '企业邮箱', 2, 'mail:account:query', 'mail', 11, 0, 0, 0),
    (135, 134, '配置邮箱账号', 3, 'mail:account:manage', NULL, 1, 0, 0, 0),
    (136, 134, '查看业务邮件', 3, 'mail:message:query', NULL, 2, 0, 0, 0),
    (137, 134, '发送业务邮件', 3, 'mail:message:send', NULL, 3, 0, 0, 0);

-- 默认授予 BOSS（1）、业务主管 SALES_MANAGER（2）、业务员 SALES（3）、跟单员 MERCHANDISER（4）
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (355, 1, 134, 0, 0),
    (356, 1, 135, 0, 0),
    (357, 1, 136, 0, 0),
    (358, 1, 137, 0, 0),
    (359, 2, 134, 0, 0),
    (360, 2, 135, 0, 0),
    (361, 2, 136, 0, 0),
    (362, 2, 137, 0, 0),
    (363, 3, 134, 0, 0),
    (364, 3, 135, 0, 0),
    (365, 3, 136, 0, 0),
    (366, 3, 137, 0, 0),
    (367, 4, 134, 0, 0),
    (368, 4, 135, 0, 0),
    (369, 4, 136, 0, 0),
    (370, 4, 137, 0, 0);
