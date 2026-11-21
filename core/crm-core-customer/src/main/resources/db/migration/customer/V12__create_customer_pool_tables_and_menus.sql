-- 03 公海与私海流转：公海与额度规则配置表（crm_customer_pool_config）、归属变更流水表（crm_customer_owner_record）、
-- 月度公海领取日志表（crm_customer_claim_log）及公海相关菜单按钮权限种子。

CREATE TABLE crm_customer_pool_config (
    id                         BIGINT       NOT NULL                              COMMENT '固定主键 1',
    enabled                    BOOLEAN      NOT NULL DEFAULT TRUE                 COMMENT '公海自动回收与冷却期总开关',
    default_follow_expire_days INT          NOT NULL DEFAULT 30                   COMMENT '默认未跟进回收天数（1..3650）',
    default_deal_expire_days   INT          NOT NULL DEFAULT 90                   COMMENT '默认未成交回收天数（1..3650）',
    level_follow_days_json     VARCHAR(255) NOT NULL                              COMMENT '按客户等级未跟进天数 JSON，如 {"A":60,"B":30,"C":15,"D":15,"E":30}',
    notify_days                INT          NOT NULL DEFAULT 3                    COMMENT '回收预警提前天数（1..90）',
    cooldown_days              INT          NOT NULL DEFAULT 15                   COMMENT '原负责人冷却期天数（0..365）',
    max_owner_count            INT          NOT NULL DEFAULT 300                  COMMENT '每人私海持有上限（1..100000）',
    deal_count_in_limit        BOOLEAN      NOT NULL DEFAULT FALSE                COMMENT '已成交客户是否计入持有上限',
    max_lock_count             INT          NOT NULL DEFAULT 20                   COMMENT '每人锁定上限（0..10000）',
    max_claim_per_month        INT          NOT NULL DEFAULT 50                   COMMENT '每人每月公海领取上限（1..100000）',
    creator                    BIGINT           NULL                              COMMENT '创建人 ID',
    create_time                DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater                    BIGINT           NULL                              COMMENT '更新人 ID',
    update_time                DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis             BIGINT       NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='客户公海与私海额度规则单行配置表（id 固定为 1）';

INSERT INTO crm_customer_pool_config (
    id, enabled, default_follow_expire_days, default_deal_expire_days, level_follow_days_json,
    notify_days, cooldown_days, max_owner_count, deal_count_in_limit, max_lock_count, max_claim_per_month,
    creator, updater
) VALUES (
    1, TRUE, 30, 90, '{"A":60,"B":30,"C":15,"D":15,"E":30}',
    3, 15, 300, FALSE, 20, 50,
    0, 0
);

CREATE TABLE crm_customer_owner_record (
    id               BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    customer_id      BIGINT       NOT NULL                              COMMENT '客户 ID，逻辑关联 crm_customer.id',
    action_type      SMALLINT     NOT NULL                              COMMENT '动作类型：1建档 2公海领取 3手动退回公海 4自动回收 5主管分配 6客户转移 7客户合并',
    from_user_id     BIGINT           NULL                              COMMENT '变更前负责人 ID（公海或新建时为 NULL）',
    to_user_id       BIGINT           NULL                              COMMENT '变更后负责人 ID（退回或回收进公海时为 NULL）',
    operator_user_id BIGINT       NOT NULL                              COMMENT '操作人 ID（系统自动回收固定写 0）',
    reason           VARCHAR(255)     NULL                              COMMENT '原因说明',
    create_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '发生时间（UTC）',
    PRIMARY KEY (id),
    KEY idx_crm_owner_record_customer (customer_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='客户归属变更流水表（只增不删）';

CREATE TABLE crm_customer_claim_log (
    id               BIGINT      NOT NULL                              COMMENT '主键，雪花 ID',
    customer_id      BIGINT      NOT NULL                              COMMENT '客户 ID',
    user_id          BIGINT      NOT NULL                              COMMENT '领取人 ID',
    claim_year_month INT         NOT NULL                              COMMENT '领取所属自然月，如 202611',
    claim_time       DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '领取时间（UTC）',
    PRIMARY KEY (id),
    KEY idx_crm_claim_log_user_month (user_id, claim_year_month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='公海月度领取计数流水表（只增不删）';

-- 冲突检查：菜单 ID 39..45 或公海权限串已占用时使迁移失败回滚
INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V12种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 39 AND 45
    OR perms IN ('customer:pool:query', 'customer:pool:claim', 'customer:pool:assign',
                 'customer:pool:put-back', 'customer:customer:lock',
                 'customer:pool-config:query', 'customer:pool-config:update'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 71 AND 90
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (39, 24, '公海客户',     2, 'customer:pool:query',         'pool',        4, 0, 0, 0),
    (40, 39, '领取公海客户', 3, 'customer:pool:claim',         NULL,          1, 0, 0, 0),
    (41, 39, '分配公海客户', 3, 'customer:pool:assign',        NULL,          2, 0, 0, 0),
    (42, 39, '退回公海',     3, 'customer:pool:put-back',      NULL,          3, 0, 0, 0),
    (43, 25, '锁定客户',     3, 'customer:customer:lock',      NULL,          5, 0, 0, 0),
    (44, 24, '公海规则配置', 2, 'customer:pool-config:query',  'pool-config', 5, 0, 0, 0),
    (45, 44, '修改公海规则', 3, 'customer:pool-config:update', NULL,          1, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES / 4 MERCHANDISER / 5 FINANCE）
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套公海、锁定与公海规则配置权限
    (71, 1, 39, 0, 0),
    (72, 1, 40, 0, 0),
    (73, 1, 41, 0, 0),
    (74, 1, 42, 0, 0),
    (75, 1, 43, 0, 0),
    (76, 1, 44, 0, 0),
    (77, 1, 45, 0, 0),
    -- SALES_MANAGER（业务主管）：公海查/领/分/退、客户锁定与查看公海规则
    (78, 2, 39, 0, 0),
    (79, 2, 40, 0, 0),
    (80, 2, 41, 0, 0),
    (81, 2, 42, 0, 0),
    (82, 2, 43, 0, 0),
    (83, 2, 44, 0, 0),
    -- SALES（业务员）：公海查/领/退、客户锁定与查看公海规则
    (84, 3, 39, 0, 0),
    (85, 3, 40, 0, 0),
    (86, 3, 42, 0, 0),
    (87, 3, 43, 0, 0),
    (88, 3, 44, 0, 0),
    -- MERCHANDISER（跟单）与 FINANCE（财务）：只读查看公海
    (89, 4, 39, 0, 0),
    (90, 5, 39, 0, 0);
