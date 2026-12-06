-- 02 Inquiry Webhook 接收渠道配置表及菜单按钮权限种子（接续 V33 的 sys_menu ID 132、sys_role_menu ID 352）。

CREATE TABLE crm_inquiry_webhook_channel
(
    id                          BIGINT       NOT NULL                                COMMENT '主键雪花 ID',
    name                        VARCHAR(100) NOT NULL                                COMMENT '渠道名称（如 官网联系我们表单）',
    channel_key                 VARCHAR(64)  NOT NULL                                COMMENT '渠道唯一标识（请求头 X-Webhook-Key）',
    signing_secret              VARCHAR(128) NOT NULL                                COMMENT 'HMAC-SHA256 签名密钥（64 位十六进制）',
    default_source              VARCHAR(32)  NOT NULL DEFAULT 'WEBSITE_FORM'         COMMENT '默认询盘来源（WEBSITE_FORM/EMAIL/PLATFORM）',
    default_product_category_id BIGINT           NULL                                COMMENT '默认意向产品分类 ID',
    rate_limit_per_min          INT          NOT NULL DEFAULT 60                     COMMENT '单 IP 每分钟限流次数',
    enabled                     TINYINT(1)   NOT NULL DEFAULT 1                      COMMENT '是否启用：1 启用，0 停用',
    remark                      VARCHAR(255)     NULL                                COMMENT '备注说明',
    creator                     BIGINT       NOT NULL DEFAULT 0                      COMMENT '创建人用户 ID',
    create_time                 DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)   COMMENT '创建时间（UTC）',
    updater                     BIGINT       NOT NULL DEFAULT 0                      COMMENT '更新人用户 ID',
    update_time                 DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis              BIGINT       NOT NULL DEFAULT 0                      COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    UNIQUE KEY uk_crm_inquiry_webhook_key (channel_key, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸询盘 Webhook 接收渠道配置表';

-- 活跃菜单冲突检查
INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V34种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id = 133 OR perms = 'inquiry:webhook:manage')
LIMIT 1;

-- 活跃角色菜单冲突检查
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id IN (353, 354)
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (133, 76, '独立站Webhook配置', 3, 'inquiry:webhook:manage', NULL, 11, 0, 0, 0);

-- 默认授予 BOSS（1）与业务主管 SALES_MANAGER（2）
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (353, 1, 133, 0, 0),
    (354, 2, 133, 0, 0);
