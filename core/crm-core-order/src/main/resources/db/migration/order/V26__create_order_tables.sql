-- 01 Order 模块：创建外贸销售订单/合同主表 crm_order 与订单产品明细子表 crm_order_item。

CREATE TABLE crm_order
(
    id                        BIGINT         NOT NULL COMMENT '主键雪花 ID',
    order_no                  VARCHAR(64)    NOT NULL COMMENT '销售订单/合同编号（大写归一化，未删除范围内唯一）',
    title                     VARCHAR(128)   NOT NULL COMMENT '订单/合同名称',
    customer_id               BIGINT         NOT NULL COMMENT '所属私海客户 ID',
    opportunity_id            BIGINT         NULL COMMENT '关联商机 ID',
    quotation_id              BIGINT         NULL COMMENT '关联来源报价单/PI ID',
    contact_id                BIGINT         NULL COMMENT '关联客户签约联系人 ID',
    currency                  VARCHAR(8)     NOT NULL DEFAULT 'USD' COMMENT '订单结算币种（如 USD、EUR、CNY）',
    exchange_rate             DECIMAL(18, 6) NOT NULL DEFAULT 1.000000 COMMENT '建单时锁定的汇率（相对于主币种，之后汇率调整不影响本单据）',
    incoterm                  VARCHAR(16)    NOT NULL DEFAULT 'FOB' COMMENT '外贸贸易术语（EXW/FCA/FOB/CFR/CIF/DAP/DDP）',
    payment_terms             VARCHAR(255)   NULL COMMENT '付款条件说明（如 30% T/T in advance, 70% before shipment）',
    order_date                DATE           NOT NULL COMMENT '订单签约日期',
    delivery_date             DATE           NULL COMMENT '约定交货/出运日期',
    discount_percent          DECIMAL(5, 2)  NOT NULL DEFAULT 0.00 COMMENT '整单折扣百分比（0.00..100.00）',
    freight_amount            DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '附加运费金额',
    insurance_amount          DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '附加保险费金额',
    items_total_amount        DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '产品明细货值小计之和',
    total_amount              DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '折扣后含运保订单总金额',
    approval_status           TINYINT        NOT NULL DEFAULT 0 COMMENT '审批状态：0-草稿(DRAFT)，1-审批中(PENDING_APPROVAL)，2-已通过(APPROVED)，3-已驳回(REJECTED)',
    fulfillment_status        TINYINT        NOT NULL DEFAULT 0 COMMENT '外贸履约状态：0-待确认(PENDING_CONFIRM)，1-已确认/锁定(CONFIRMED)，2-生产中(IN_PRODUCTION)，3-待出运(READY_TO_SHIP)，4-已出运(SHIPPED)，5-已完成(COMPLETED)，6-已取消(CANCELLED)',
    locked                    TINYINT        NOT NULL DEFAULT 0 COMMENT '是否已确认锁定：0-未锁定，1-已确认锁定（锁定后严禁再编辑、撤回或删除）',
    reject_reason             VARCHAR(255)   NULL COMMENT '审批驳回原因',
    cancel_reason             VARCHAR(255)   NULL COMMENT '订单取消原因',
    approver_user_id          BIGINT         NULL COMMENT '审批人用户 ID',
    approve_time              DATETIME(3)    NULL COMMENT '审批完成时刻（UTC）',
    confirm_time              DATETIME(3)    NULL COMMENT '订单确认锁定时刻（UTC）',
    complete_time             DATETIME(3)    NULL COMMENT '订单履约完成时刻（UTC）',
    cancel_time               DATETIME(3)    NULL COMMENT '订单取消时刻（UTC）',
    owner_user_id             BIGINT         NOT NULL COMMENT '日常处理负责人用户 ID',
    dept_id                   BIGINT         NULL COMMENT '日常处理负责人所属部门 ID',
    performance_owner_user_id BIGINT         NOT NULL COMMENT '独立业绩归属人用户 ID（员工调部门或交接前已审批订单保留原业绩归属人）',
    performance_dept_id       BIGINT         NULL COMMENT '独立业绩归属部门 ID',
    remark                    VARCHAR(1000)  NULL COMMENT '订单备注与合同补充条款',
    creator                   BIGINT         NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time               DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater                   BIGINT         NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time               DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis            BIGINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    UNIQUE KEY uk_crm_order_no (order_no, deleted_millis),
    KEY idx_crm_order_customer (customer_id, deleted_millis),
    KEY idx_crm_order_opp (opportunity_id, deleted_millis),
    KEY idx_crm_order_quote (quotation_id, deleted_millis),
    KEY idx_crm_order_owner_status (owner_user_id, approval_status, fulfillment_status, deleted_millis),
    KEY idx_crm_order_dept_status (dept_id, approval_status, fulfillment_status, deleted_millis),
    KEY idx_crm_order_perf_owner (performance_owner_user_id, order_date, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸销售订单与合同主表';

CREATE TABLE crm_order_item
(
    id           BIGINT         NOT NULL COMMENT '主键雪花 ID',
    order_id     BIGINT         NOT NULL COMMENT '所属销售订单 ID',
    product_id   BIGINT         NOT NULL COMMENT '产品 ID',
    sku          VARCHAR(64)    NOT NULL COMMENT '建单时记录的产品 SKU',
    product_name VARCHAR(128)   NOT NULL COMMENT '建单时记录的产品名称',
    unit         VARCHAR(32)    NOT NULL DEFAULT 'PCS' COMMENT '建单时记录的计量单位',
    quantity     INT            NOT NULL DEFAULT 1 COMMENT '订购数量（>=1）',
    unit_price   DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '成交销售单价',
    total_price  DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '行小计金额（quantity * unit_price）',
    remark       VARCHAR(500)   NULL COMMENT '行备注',
    creator      BIGINT         NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time  DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater      BIGINT         NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time  DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_order_item_order (order_id, deleted_millis),
    KEY idx_crm_order_item_prod (product_id, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸销售订单产品明细子表';
