-- 01 Lead 模块：创建外贸线索表 crm_lead。

CREATE TABLE crm_lead
(
    id                BIGINT        NOT NULL COMMENT '主键雪花 ID',
    name              VARCHAR(255)  NOT NULL COMMENT '线索名称（潜在客户公司名或客户标识）',
    contact_name      VARCHAR(128)  NULL COMMENT '联系人姓名',
    contact_title     VARCHAR(128)  NULL COMMENT '联系人职位',
    email             VARCHAR(255)  NULL COMMENT '联系邮箱（归一化小写）',
    mobile            VARCHAR(64)   NULL COMMENT '联系电话',
    whatsapp          VARCHAR(64)   NULL COMMENT 'WhatsApp 号码',
    website           VARCHAR(255)  NULL COMMENT '公司网址',
    country_code      VARCHAR(16)   NULL COMMENT '国家/地区代码（ISO 二字码大写）',
    source            VARCHAR(64)   NULL COMMENT '来源渠道（WEBSITE/EMAIL/EXHIBITION/ALIBABA/LINKEDIN/MANUAL 等）',
    product_intent    VARCHAR(500)  NULL COMMENT '意向产品与采购需求简述',
    status            TINYINT       NOT NULL DEFAULT 0 COMMENT '线索状态：0-未跟进(UNFOLLOWED)，1-跟进中(FOLLOWING)，2-已转化(TRANSFORMED)，3-无效(INVALID)',
    disqualify_reason VARCHAR(255)  NULL COMMENT '标记无效的原因（status=3 时必填）',
    customer_id       BIGINT        NULL COMMENT '转化后的目标客户 ID（status=2 时回填）',
    transform_time    DATETIME(3)   NULL COMMENT '转化为客户的时刻（UTC）',
    owner_user_id     BIGINT        NOT NULL COMMENT '负责人用户 ID',
    dept_id           BIGINT        NULL COMMENT '负责人所属部门 ID（供部门数据权限过滤）',
    contact_last_time DATETIME(3)   NULL COMMENT '最近一次跟进时刻（UTC）',
    contact_next_time DATETIME(3)   NULL COMMENT '下次计划联系时刻（UTC）',
    remark            VARCHAR(1000) NULL COMMENT '备注',
    creator           BIGINT        NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time       DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater           BIGINT        NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time       DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis    BIGINT        NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_lead_owner_status (owner_user_id, status, deleted_millis),
    KEY idx_crm_lead_dept_status (dept_id, status, deleted_millis),
    KEY idx_crm_lead_email (email, deleted_millis),
    KEY idx_crm_lead_customer (customer_id, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸线索表';
