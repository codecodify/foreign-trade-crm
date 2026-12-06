-- 08 企业抬头与收款银行账户：单行企业抬头表（sys_company_profile）、多币种收款账户表（sys_company_bank_account）及菜单权限种子。
-- 只增版本，不改 V1–V31；不建物理外键。种子 ID 接续 V31（菜单 126、角色菜单 343），显式主键插入。

CREATE TABLE sys_company_profile (
    id               BIGINT       NOT NULL                                COMMENT '固定主键 1',
    company_name     VARCHAR(200)     NULL                                COMMENT '企业中文名称',
    company_name_en  VARCHAR(200)     NULL                                COMMENT '企业英文名称',
    address          VARCHAR(500)     NULL                                COMMENT '中文地址',
    address_en       VARCHAR(500)     NULL                                COMMENT '英文地址',
    phone            VARCHAR(64)      NULL                                COMMENT '联系电话',
    email            VARCHAR(128)     NULL                                COMMENT '联系邮箱',
    website          VARCHAR(255)     NULL                                COMMENT '企业官网',
    tax_no           VARCHAR(100)     NULL                                COMMENT '税号 / 注册号',
    logo_file_id     BIGINT           NULL                                COMMENT '企业 Logo 文件 ID',
    default_pi_terms TEXT             NULL                                COMMENT '默认形式发票（PI）底部商业条款',
    creator          BIGINT           NULL                                COMMENT '创建人 ID',
    create_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)   COMMENT '创建时间（UTC）',
    updater          BIGINT           NULL                                COMMENT '更新人 ID',
    update_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)   COMMENT '更新时间（UTC）',
    deleted_millis   BIGINT       NOT NULL DEFAULT 0                      COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='企业抬头信息单行配置表（id 固定为 1）';

INSERT INTO sys_company_profile (id, creator, updater) VALUES (1, 0, 0);

CREATE TABLE sys_company_bank_account (
    id               BIGINT       NOT NULL                                COMMENT '主键，雪花 ID',
    currency         VARCHAR(3)   NOT NULL                                COMMENT '收款币种（ISO 4217，如 USD、EUR）',
    account_label    VARCHAR(100) NOT NULL                                COMMENT '账户简称（如 香港汇丰美元户）',
    beneficiary_name VARCHAR(200) NOT NULL                                COMMENT '受益人名称（Beneficiary Name）',
    bank_name        VARCHAR(200) NOT NULL                                COMMENT '开户行名称（Bank Name）',
    bank_address     VARCHAR(300)     NULL                                COMMENT '开户行地址（Bank Address）',
    account_no       VARCHAR(100) NOT NULL                                COMMENT '银行账号（Account No.）',
    swift_code       VARCHAR(32)      NULL                                COMMENT 'SWIFT / BIC 代码',
    iban             VARCHAR(64)      NULL                                COMMENT 'IBAN 号',
    is_default       TINYINT(1)   NOT NULL DEFAULT 0                      COMMENT '是否该币种默认收款账户：1 是，0 否',
    sort             INT          NOT NULL DEFAULT 0                      COMMENT '显示排序，升序',
    remark           VARCHAR(255)     NULL                                COMMENT '备注',
    creator          BIGINT           NULL                                COMMENT '创建人 ID',
    create_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)   COMMENT '创建时间（UTC）',
    updater          BIGINT           NULL                                COMMENT '更新人 ID',
    update_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)   COMMENT '更新时间（UTC）',
    deleted_millis   BIGINT       NOT NULL DEFAULT 0                      COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id),
    KEY idx_sys_company_bank_currency (currency, deleted_millis)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='企业多币种收款银行账户表';

-- 活跃菜单冲突检查
INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V32种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id IN (127, 128) OR perms IN ('system:company:query', 'system:company:update'))
LIMIT 1;

-- 活跃角色菜单冲突检查
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id IN (344, 345)
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (127, 1,   '企业抬头与收款', 2, 'system:company:query',  'company', 7, 0, 0, 0),
    (128, 127, '维护企业抬头',   3, 'system:company:update', NULL,      1, 0, 0, 0);

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (344, 1, 127, 0, 0),
    (345, 1, 128, 0, 0);
