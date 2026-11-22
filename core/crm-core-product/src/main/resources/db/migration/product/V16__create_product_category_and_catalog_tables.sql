-- 01 产品分类与 02 产品档案与阶梯定价：创建产品分类表（crm_product_category）、
-- 产品主表（crm_product）与产品数量价格阶梯表（crm_product_price_tier）。

CREATE TABLE crm_product_category (
    id             BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    parent_id      BIGINT       NOT NULL DEFAULT 0                    COMMENT '父分类 ID，顶级分类为 0',
    ancestors      VARCHAR(512) NOT NULL DEFAULT '0'                  COMMENT '祖级路径，如 0,1001',
    name           VARCHAR(64)  NOT NULL                              COMMENT '分类名称',
    code           VARCHAR(64)  NOT NULL                              COMMENT '分类编码（规范化大写）',
    owner_user_id  BIGINT           NULL                              COMMENT '产品线默认负责人用户 ID（供询盘按产品线分配，可空）',
    sort           INT          NOT NULL DEFAULT 0                    COMMENT '显示排序',
    status         SMALLINT     NOT NULL DEFAULT 0                    COMMENT '状态：0启用 1停用',
    creator        BIGINT           NULL                              COMMENT '创建人 ID',
    create_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater        BIGINT           NULL                              COMMENT '更新人 ID',
    update_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT       NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时间戳',
    PRIMARY KEY (id),
    UNIQUE KEY uk_crm_product_category_code (code, deleted_millis),
    UNIQUE KEY uk_crm_product_category_parent_name (parent_id, name, deleted_millis),
    KEY idx_crm_product_category_parent (parent_id, deleted_millis, sort)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='产品分类表';

CREATE TABLE crm_product (
    id             BIGINT         NOT NULL                              COMMENT '主键，雪花 ID',
    sku            VARCHAR(64)    NOT NULL                              COMMENT '产品 SKU 编码（规范化大写）',
    name           VARCHAR(128)   NOT NULL                              COMMENT '中文品名',
    name_en        VARCHAR(255)       NULL                              COMMENT '英文品名（报价单/PI 展示）',
    category_id    BIGINT         NOT NULL                              COMMENT '所属产品分类 ID',
    unit           VARCHAR(32)    NOT NULL DEFAULT 'PCS'                COMMENT '计量单位，如 PCS / SET / KG',
    moq            INT            NOT NULL DEFAULT 1                    COMMENT '最小起订量（>= 1）',
    spec           VARCHAR(255)       NULL                              COMMENT '规格型号说明',
    hs_code        VARCHAR(32)        NULL                              COMMENT '海关编码 HS Code',
    currency       VARCHAR(8)     NOT NULL DEFAULT 'USD'                COMMENT '定价主币种，如 USD / CNY / EUR',
    base_price     DECIMAL(18, 4) NOT NULL                              COMMENT '基准销售单价',
    floor_price    DECIMAL(18, 4)     NULL                              COMMENT '销售底价（受 product:price:view-cost 保护）',
    cost_price     DECIMAL(18, 4)     NULL                              COMMENT '核算成本价（受 product:price:view-cost 保护）',
    status         SMALLINT       NOT NULL DEFAULT 0                    COMMENT '状态：0上架启用 1下架停用',
    remark         VARCHAR(1000)      NULL                              COMMENT '备注',
    creator        BIGINT             NULL                              COMMENT '创建人 ID',
    create_time    DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater        BIGINT             NULL                              COMMENT '更新人 ID',
    update_time    DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT         NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时间戳',
    PRIMARY KEY (id),
    UNIQUE KEY uk_crm_product_sku (sku, deleted_millis),
    KEY idx_crm_product_category (category_id, deleted_millis),
    KEY idx_crm_product_status (status, deleted_millis)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='外贸产品档案表';

CREATE TABLE crm_product_price_tier (
    id             BIGINT         NOT NULL                              COMMENT '主键，雪花 ID',
    product_id     BIGINT         NOT NULL                              COMMENT '所属产品 ID',
    min_quantity   INT            NOT NULL                              COMMENT '阶梯起始数量（含，>= 1）',
    max_quantity   INT                NULL                              COMMENT '阶梯上限数量（含，NULL 表示不限上限）',
    unit_price     DECIMAL(18, 4) NOT NULL                              COMMENT '阶梯销售单价',
    creator        BIGINT             NULL                              COMMENT '创建人 ID',
    create_time    DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater        BIGINT             NULL                              COMMENT '更新人 ID',
    update_time    DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT         NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_product_tier_product (product_id, deleted_millis, min_quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='产品数量价格阶梯表';
