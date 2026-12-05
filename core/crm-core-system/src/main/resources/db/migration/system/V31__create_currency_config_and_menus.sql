-- 07 币种与汇率：企业币种设置单行配置表（sys_currency_config）、固定汇率表（sys_currency_rate）及菜单权限种子。
-- 只增版本，不改 V1–V30；不建物理外键。种子 ID 接续 V30（菜单 124、角色菜单 341），显式主键插入。
-- 活跃菜单或角色菜单冲突检查命中后用重复主键使本语句失败，全部回滚。

CREATE TABLE sys_currency_config (
    id             BIGINT       NOT NULL                                COMMENT '固定主键 1',
    main_currency  VARCHAR(3)       NULL                                COMMENT '主币种（ISO 4217 代码，如 CNY、USD）；NULL 表示尚未设置，设置后不可修改',
    creator        BIGINT           NULL                                COMMENT '创建人 ID',
    create_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)  COMMENT '创建时间（UTC）',
    updater        BIGINT           NULL                                COMMENT '更新人 ID',
    update_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)  COMMENT '更新时间（UTC）',
    deleted_millis BIGINT       NOT NULL DEFAULT 0                     COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='企业币种设置单行配置表（id 固定为 1）';

-- 预置唯一一行，主币种留空，等待首次设置
INSERT INTO sys_currency_config (id, main_currency, creator, updater) VALUES (1, NULL, 0, 0);

CREATE TABLE sys_currency_rate (
    id             BIGINT        NOT NULL                              COMMENT '主键，雪花 ID',
    currency       VARCHAR(3)    NOT NULL                              COMMENT '币种（ISO 4217 代码，如 USD）',
    rate           DECIMAL(18,6) NOT NULL                              COMMENT '1 单位该币种可兑换的主币种金额',
    creator        BIGINT            NULL                              COMMENT '创建人 ID',
    create_time    DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater        BIGINT            NULL                              COMMENT '更新人 ID',
    update_time    DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT        NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_currency_rate (currency, deleted_millis)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='固定汇率表：各币种相对主币种的兑换比例，每个币种一条';

-- 活跃菜单已占用种子 ID 或权限串时使迁移失败
INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V31种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id IN (125, 126) OR perms IN ('system:currency:query', 'system:currency:update'))
LIMIT 1;

-- 活跃角色菜单已占用种子 ID 时使迁移失败
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id IN (342, 343)
LIMIT 1;

-- 系统管理下的“币种与汇率”页面及维护按钮
INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (125, 1,   '币种与汇率', 2, 'system:currency:query',  'currency', 6, 0, 0, 0),
    (126, 125, '维护币种汇率', 3, 'system:currency:update', NULL,       1, 0, 0, 0);

-- 主币种只能设置一次、影响全公司金额折算，默认只授予 BOSS
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (342, 1, 125, 0, 0),
    (343, 1, 126, 0, 0);
