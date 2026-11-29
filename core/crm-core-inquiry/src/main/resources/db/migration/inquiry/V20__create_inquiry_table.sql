-- 01 Inquiry 模块：创建外贸询盘收件箱表 crm_inquiry。

CREATE TABLE crm_inquiry
(
    id                  BIGINT        NOT NULL COMMENT '主键雪花 ID',
    source              VARCHAR(32)   NOT NULL COMMENT '询盘来源渠道（WEBSITE_FORM/EMAIL/PLATFORM/MANUAL）',
    subject             VARCHAR(255)  NOT NULL COMMENT '询盘主题',
    content             VARCHAR(4000) NOT NULL COMMENT '询盘正文内容',
    company_name        VARCHAR(255)  NULL COMMENT '发件人公司名称',
    contact_name        VARCHAR(128)  NULL COMMENT '发件人联系人姓名',
    email               VARCHAR(255)  NULL COMMENT '发件人邮箱（小写化）',
    mobile              VARCHAR(64)   NULL COMMENT '发件人电话',
    whatsapp            VARCHAR(64)   NULL COMMENT '发件人 WhatsApp 号码',
    website             VARCHAR(255)  NULL COMMENT '发件人公司网址',
    country_code        VARCHAR(16)   NULL COMMENT '国家/地区代码（ISO 二字码大写）',
    product_id          BIGINT        NULL COMMENT '意向产品 ID',
    product_category_id BIGINT        NULL COMMENT '意向产品分类 ID',
    expected_quantity   INT           NULL COMMENT '意向采购数量',
    grade               VARCHAR(16)   NOT NULL DEFAULT 'B' COMMENT '询盘分级建议（A/B/C/SPAM）',
    grade_reason        VARCHAR(500)  NULL COMMENT '分级说明或人工调整原因',
    status              TINYINT       NOT NULL DEFAULT 1 COMMENT '状态：1-已分级(CLASSIFIED)，2-待分配(PENDING_ASSIGN)，3-已分配(ASSIGNED)，4-已回复(REPLIED)，5-已转化(CONVERTED)，6-已忽略(IGNORED)',
    owner_user_id       BIGINT        NULL COMMENT '当前负责人用户 ID（待分配或垃圾待处理时为 NULL）',
    dept_id             BIGINT        NULL COMMENT '负责人所属部门 ID',
    assign_rule         VARCHAR(32)   NULL COMMENT '分配命中规则（OLD_CUSTOMER/PRODUCT_LINE/MANUAL/CLAIMED/MANAGER_ASSIGN）',
    assign_time         DATETIME(3)   NULL COMMENT '分配给当前负责人的时刻（UTC）',
    sla_deadline_time   DATETIME(3)   NULL COMMENT '首次回复 SLA 截止时刻（默认 assign_time + 24h）',
    first_reply_at      DATETIME(3)   NULL COMMENT '首次发出回复的时刻（UTC）',
    lead_id             BIGINT        NULL COMMENT '转化生成的线索 ID',
    customer_id         BIGINT        NULL COMMENT '关联或转化的客户 ID',
    convert_time        DATETIME(3)   NULL COMMENT '转化为线索或关联客户的时刻（UTC）',
    ignore_reason       VARCHAR(255)  NULL COMMENT '标记忽略的原因',
    creator             BIGINT        NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    create_time         DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater             BIGINT        NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    update_time         DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis      BIGINT        NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，>0 删除时的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_inquiry_owner_status (owner_user_id, status, deleted_millis),
    KEY idx_crm_inquiry_dept_status (dept_id, status, deleted_millis),
    KEY idx_crm_inquiry_status_sla (status, owner_user_id, sla_deadline_time, deleted_millis),
    KEY idx_crm_inquiry_email (email, deleted_millis)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '外贸询盘收件箱表';
