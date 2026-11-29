-- 01 Receipt 模块：创建外贸回款计划表 crm_receipt_plan 与回款单表 crm_receipt。

CREATE TABLE crm_receipt_plan
(
    id             BIGINT         NOT NULL COMMENT '主键雪花 ID',
    customer_id    BIGINT         NOT NULL COMMENT '所属私海客户 ID',
    order_id       BIGINT         NOT NULL COMMENT '关联已审批通过的销售订单 ID',
    period_no      INT            NOT NULL DEFAULT 1 COMMENT '回款期数（第 1 期、第 2 期...，>=1）',
    payment_type   VARCHAR(16)    NOT NULL DEFAULT 'DEPOSIT' COMMENT '款项类型（DEPOSIT-定金，INTERIM-中期款，BALANCE-尾款）',
    currency       VARCHAR(8)     NOT NULL DEFAULT 'USD' COMMENT '结算币种（与关联销售订单一致）',
    planned_amount DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '计划回款金额（>0）',
    planned_date   DATE           NOT NULL COMMENT '计划回款日期',
    remind_days    INT            NOT NULL DEFAULT 3 COMMENT '提前提醒天数（>=0）',
    receipt_id     BIGINT         NULL COMMENT '已绑定的有效回款单 ID（一个计划只能对应一笔回款）',
    status         TINYINT        NOT NULL DEFAULT 0 COMMENT '计划状态：0-待回款(PENDING)，1-已完成(COMPLETED)',
    owner_user_id  BIGINT         NOT NULL COMMENT '负责人用户 ID',
    dept_id        BIGINT         NULL COMMENT '负责人所属部门 ID',
    remark         VARCHAR(500)   NULL COMMENT '回款计划备注',
    creator        BIGINT         NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time    DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater        BIGINT         NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time    DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_receipt_plan_order (order_id, period_no, deleted_millis),
    KEY idx_crm_receipt_plan_customer (customer_id, deleted_millis),
    KEY idx_crm_receipt_plan_owner_due (owner_user_id, status, planned_date, deleted_millis),
    KEY idx_crm_receipt_plan_dept (dept_id, status, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸销售订单分期回款计划表';

CREATE TABLE crm_receipt
(
    id                  BIGINT         NOT NULL COMMENT '主键雪花 ID',
    receipt_no          VARCHAR(64)    NOT NULL COMMENT '回款单编号（大写归一化，未删除范围内唯一）',
    customer_id         BIGINT         NOT NULL COMMENT '所属私海客户 ID',
    order_id            BIGINT         NOT NULL COMMENT '关联已审批通过的销售订单 ID',
    plan_id             BIGINT         NULL COMMENT '关联回款计划 ID（可选）',
    payment_type        VARCHAR(16)    NOT NULL DEFAULT 'DEPOSIT' COMMENT '款项类型（DEPOSIT-定金，INTERIM-中期款，BALANCE-尾款）',
    payment_method      VARCHAR(16)    NOT NULL DEFAULT 'TT' COMMENT '收款方式（TT-电汇，LC-信用证，DP-托收，PAYPAL，CREDIT_CARD，OTHER）',
    currency            VARCHAR(8)     NOT NULL DEFAULT 'USD' COMMENT '收款币种（与关联销售订单一致）',
    exchange_rate       DECIMAL(18, 6) NOT NULL DEFAULT 1.000000 COMMENT '到账时锁定的汇率（相对于主币种，之后汇率调整不影响本单据）',
    amount              DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '本次回款冲抵订单金额（>0）',
    bank_fee_amount     DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '外贸银行扣费/手续费金额（>=0 且 < amount）',
    net_received_amount DECIMAL(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '实收净额（amount - bank_fee_amount）',
    receipt_date        DATE           NOT NULL COMMENT '实际到账/收款日期',
    bank_reference      VARCHAR(128)   NULL COMMENT '银行水单号或交易流水号',
    status              TINYINT        NOT NULL DEFAULT 0 COMMENT '审批状态：0-草稿(DRAFT)，1-审批中(PENDING_APPROVAL)，2-已通过(APPROVED)，3-已驳回(REJECTED)',
    reject_reason       VARCHAR(255)   NULL COMMENT '审批驳回原因',
    approver_user_id    BIGINT         NULL COMMENT '审批人用户 ID',
    approve_time        DATETIME(3)    NULL COMMENT '审批完成时刻（UTC）',
    owner_user_id       BIGINT         NOT NULL COMMENT '负责人用户 ID',
    dept_id             BIGINT         NULL COMMENT '负责人所属部门 ID',
    remark              VARCHAR(1000)  NULL COMMENT '回款备注说明',
    creator             BIGINT         NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time         DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater             BIGINT         NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time         DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis      BIGINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    UNIQUE KEY uk_crm_receipt_no (receipt_no, deleted_millis),
    KEY idx_crm_receipt_order (order_id, status, deleted_millis),
    KEY idx_crm_receipt_customer (customer_id, deleted_millis),
    KEY idx_crm_receipt_plan (plan_id, deleted_millis),
    KEY idx_crm_receipt_owner_status (owner_user_id, status, deleted_millis),
    KEY idx_crm_receipt_dept_status (dept_id, status, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸销售回款单表';
