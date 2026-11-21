-- 02 查重与黑名单：建档黑名单表（crm_customer_blacklist）及黑名单菜单权限种子。
-- 只增版本，不改历史迁移；不建物理外键；唯一索引纳入 deleted_millis。

CREATE TABLE crm_customer_blacklist (
    id               BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    match_type       SMALLINT     NOT NULL                              COMMENT '匹配类型：1 邮箱（EMAIL）、2 域名（DOMAIN）、3 公司名（COMPANY_NAME）',
    match_value      VARCHAR(128) NOT NULL                              COMMENT '原始输入值',
    normalized_value VARCHAR(128) NOT NULL                              COMMENT '规范化匹配值（唯一索引列）',
    reason           VARCHAR(255)     NULL                              COMMENT '拉黑原因',
    status           SMALLINT     NOT NULL DEFAULT 0                    COMMENT '状态：0 启用，1 停用',
    creator          BIGINT           NULL                              COMMENT '创建人 ID',
    create_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater          BIGINT           NULL                              COMMENT '更新人 ID',
    update_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis   BIGINT       NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id),
    UNIQUE KEY uk_crm_customer_blacklist (match_type, normalized_value, deleted_millis),
    KEY idx_crm_customer_blacklist_status (status, deleted_millis)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='客户建档黑名单表；支持按完整邮箱、企业域名与规范化公司名拉黑拦截';

-- 冲突检查：菜单 ID 35..38 或黑名单权限串已占用时使迁移失败回滚
INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V11种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 35 AND 38
    OR perms IN ('customer:blacklist:query', 'customer:blacklist:create',
                 'customer:blacklist:update', 'customer:blacklist:delete'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 62 AND 70
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (35, 24, '建档黑名单', 2, 'customer:blacklist:query',  'blacklist', 3, 0, 0, 0),
    (36, 35, '新增黑名单', 3, 'customer:blacklist:create', NULL,        1, 0, 0, 0),
    (37, 35, '启停黑名单', 3, 'customer:blacklist:update', NULL,        2, 0, 0, 0),
    (38, 35, '删除黑名单', 3, 'customer:blacklist:delete', NULL,        3, 0, 0, 0);

-- 默认授权给 BOSS（1）、SALES_MANAGER（2）完整维护权，SALES（3）只读查看权
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (62, 1, 35, 0, 0),
    (63, 1, 36, 0, 0),
    (64, 1, 37, 0, 0),
    (65, 1, 38, 0, 0),
    (66, 2, 35, 0, 0),
    (67, 2, 36, 0, 0),
    (68, 2, 37, 0, 0),
    (69, 2, 38, 0, 0),
    (70, 3, 35, 0, 0);
