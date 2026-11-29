-- 01 Quotation 模块：创建外贸报价单/PI 主表 crm_quotation 与报价产品明细子表 crm_quotation_item。

CREATE TABLE crm_quotation
(
    id                 BIGINT         NOT NULL COMMENT '主键雪花 ID',
    quote_no           VARCHAR(64)    NOT NULL COMMENT '报价单编号（大写归一化，未删除范围内唯一）',
    customer_id        BIGINT         NOT NULL COMMENT '所属私海客户 ID',
    opportunity_id     BIGINT         NULL COMMENT '关联商机 ID',
    contact_id         BIGINT         NULL COMMENT '关联客户联系人 ID',
    currency           VARCHAR(8)     NOT NULL DEFAULT 'USD' COMMENT '报价币种（如 USD、EUR、CNY）',
    exchange_rate      DECIMAL(18, 6) NOT NULL DEFAULT 1.000000 COMMENT '建单时锁定的汇率（相对于主币种，之后汇率调整不影响本单据）',
    incoterm           VARCHAR(16)    NOT NULL DEFAULT 'FOB' COMMENT '外贸贸易术语（EXW/FCA/FOB/CFR/CIF/DAP/DDP）',
    valid_until        DATE           NOT NULL COMMENT '报价有效期截止日期（默认新建 +30 天）',
    discount_percent   DECIMAL(5, 2)  NOT NULL DEFAULT 0.00 COMMENT '整单折扣百分比（0.00..100.00）',
    freight_amount     DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '附加运费金额',
    insurance_amount   DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '附加保险费金额',
    items_total_amount DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '产品明细货值小计之和',
    total_amount       DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '折扣后含运保报价总金额',
    approval_required  TINYINT        NOT NULL DEFAULT 0 COMMENT '是否触发审批红线：0-免审，1-需主管审批（低于底价或折扣超限）',
    status             TINYINT        NOT NULL DEFAULT 0 COMMENT '状态：0-草稿(DRAFT)，1-待审批(PENDING_APPROVAL)，2-已批准(APPROVED)，3-已驳回(REJECTED)，4-已发送(SENT)，5-客户已确认(CONFIRMED)，6-已转PI(CONVERTED_PI)',
    reject_reason      VARCHAR(255)   NULL COMMENT '审批驳回原因',
    approver_user_id   BIGINT         NULL COMMENT '审批人用户 ID',
    approve_time       DATETIME(3)    NULL COMMENT '审批完成时刻（UTC）',
    sent_time          DATETIME(3)    NULL COMMENT '发送给客户的时刻（UTC）',
    confirm_time       DATETIME(3)    NULL COMMENT '客户确认报价的时刻（UTC）',
    pi_no              VARCHAR(64)    NULL COMMENT '转化生成的形式发票 PI 编号',
    pi_time            DATETIME(3)    NULL COMMENT '生成形式发票 PI 的时刻（UTC）',
    owner_user_id      BIGINT         NOT NULL COMMENT '负责人用户 ID',
    dept_id            BIGINT         NULL COMMENT '负责人所属部门 ID',
    remark             VARCHAR(1000)  NULL COMMENT '备注与付款条款说明',
    creator            BIGINT         NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time        DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater            BIGINT         NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time        DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis     BIGINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    UNIQUE KEY uk_crm_quote_no (quote_no, deleted_millis),
    KEY idx_crm_quote_customer (customer_id, deleted_millis),
    KEY idx_crm_quote_opp (opportunity_id, deleted_millis),
    KEY idx_crm_quote_owner_status (owner_user_id, status, deleted_millis),
    KEY idx_crm_quote_dept_status (dept_id, status, deleted_millis),
    KEY idx_crm_quote_valid (owner_user_id, status, valid_until, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸报价单与形式发票（PI）主表';

CREATE TABLE crm_quotation_item
(
    id                     BIGINT         NOT NULL COMMENT '主键雪花 ID',
    quotation_id           BIGINT         NOT NULL COMMENT '所属报价单 ID',
    product_id             BIGINT         NOT NULL COMMENT '产品 ID',
    sku                    VARCHAR(64)    NOT NULL COMMENT '建单时记录的产品 SKU',
    product_name           VARCHAR(128)   NOT NULL COMMENT '建单时记录的产品名称',
    unit                   VARCHAR(32)    NOT NULL DEFAULT 'PCS' COMMENT '建单时记录的计量单位',
    quantity               INT            NOT NULL DEFAULT 1 COMMENT '报价采购数量（>=1）',
    recommended_unit_price DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '该数量对应的阶梯建议销售单价',
    unit_price             DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '实际拟报销售单价',
    total_price            DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '行小计金额（quantity * unit_price）',
    below_moq              TINYINT        NOT NULL DEFAULT 0 COMMENT '是否低于起订量 MOQ：0-否，1-是',
    below_floor_price      TINYINT        NOT NULL DEFAULT 0 COMMENT '是否低于产品底价红线：0-否，1-是',
    remark                 VARCHAR(500)   NULL COMMENT '行备注',
    creator                BIGINT         NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time            DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater                BIGINT         NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time            DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis         BIGINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_quote_item_quote (quotation_id, deleted_millis),
    KEY idx_crm_quote_item_prod (product_id, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸报价单产品明细子表';
