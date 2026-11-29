-- 01 Opportunity 模块：创建外贸商机主表 crm_opportunity 与商机意向产品明细子表 crm_opportunity_item。

CREATE TABLE crm_opportunity
(
    id                  BIGINT         NOT NULL COMMENT '主键雪花 ID',
    name                VARCHAR(255)   NOT NULL COMMENT '商机名称',
    customer_id         BIGINT         NOT NULL COMMENT '所属私海客户 ID',
    contact_id          BIGINT         NULL COMMENT '关联客户联系人 ID',
    stage               VARCHAR(32)    NOT NULL DEFAULT 'REQUIREMENT_CONFIRM' COMMENT '商机阶段（REQUIREMENT_CONFIRM/QUOTED/SAMPLING/NEGOTIATION/WON/LOST/INVALID）',
    win_rate            INT            NOT NULL DEFAULT 10 COMMENT '当前阶段赢率百分比（0..100）',
    currency            VARCHAR(8)     NOT NULL DEFAULT 'USD' COMMENT '报价币种（如 USD、EUR、CNY）',
    expected_amount     DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '预计成单金额',
    expected_close_date DATE           NULL COMMENT '预计成单日期',
    lose_reason         VARCHAR(255)   NULL COMMENT '输单或无效原因（stage=LOST/INVALID 时必填）',
    close_time          DATETIME(3)    NULL COMMENT '商机结束时刻（赢单/输单/无效时写入 UTC）',
    owner_user_id       BIGINT         NOT NULL COMMENT '负责人用户 ID',
    dept_id             BIGINT         NULL COMMENT '负责人所属部门 ID',
    last_activity_time  DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '最近一次有效活动时刻（用于计算阶段停滞天数）',
    remark              VARCHAR(1000)  NULL COMMENT '备注',
    creator             BIGINT         NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time         DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater             BIGINT         NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time         DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis      BIGINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_opp_customer (customer_id, deleted_millis),
    KEY idx_crm_opp_owner_stage (owner_user_id, stage, deleted_millis),
    KEY idx_crm_opp_dept_stage (dept_id, stage, deleted_millis),
    KEY idx_crm_opp_activity (owner_user_id, last_activity_time, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸商机主表';

CREATE TABLE crm_opportunity_item
(
    id             BIGINT         NOT NULL COMMENT '主键雪花 ID',
    opportunity_id BIGINT         NOT NULL COMMENT '所属商机 ID',
    product_id     BIGINT         NOT NULL COMMENT '产品 ID',
    sku            VARCHAR(64)    NOT NULL COMMENT '建单时记录的产品 SKU',
    product_name   VARCHAR(128)   NOT NULL COMMENT '建单时记录的产品名称',
    unit           VARCHAR(32)    NOT NULL DEFAULT 'PCS' COMMENT '建单时记录的计量单位',
    quantity       INT            NOT NULL DEFAULT 1 COMMENT '意向采购数量（>=1）',
    unit_price     DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '预计销售单价',
    total_price    DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '行小计金额（quantity * unit_price）',
    remark         VARCHAR(500)   NULL COMMENT '行备注',
    creator        BIGINT         NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time    DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater        BIGINT         NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time    DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_opp_item_opp (opportunity_id, deleted_millis),
    KEY idx_crm_opp_item_prod (product_id, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸商机意向产品明细子表';
