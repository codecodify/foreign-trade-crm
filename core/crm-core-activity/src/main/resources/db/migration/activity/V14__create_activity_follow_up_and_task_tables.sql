-- 01 跟进记录与 02 待办任务：创建销售跟进记录表（crm_follow_up）与销售待办任务表（crm_activity_task）。

CREATE TABLE crm_follow_up (
    id                BIGINT        NOT NULL                              COMMENT '主键，雪花 ID',
    biz_type          VARCHAR(32)   NOT NULL                              COMMENT '挂载业务类型：customer / lead / opportunity',
    biz_id            BIGINT        NOT NULL                              COMMENT '挂载业务记录 ID',
    customer_id       BIGINT            NULL                              COMMENT '归属客户 ID（线索未转化时可为 NULL，转化后回填）',
    contact_id        BIGINT            NULL                              COMMENT '关联客户联系人 ID（可空）',
    follow_up_way     VARCHAR(32)   NOT NULL                              COMMENT '跟进方式：EMAIL / PHONE / WHATSAPP / MEETING / EXHIBITION / OTHER',
    content           VARCHAR(2000) NOT NULL                              COMMENT '跟进内容纪要',
    follow_up_time    DATETIME(3)   NOT NULL                              COMMENT '实际跟进发生时刻（UTC）',
    next_contact_time DATETIME(3)       NULL                              COMMENT '计划下次联系时刻（UTC，可空）',
    owner_user_id     BIGINT        NOT NULL                              COMMENT '跟进记录人用户 ID',
    dept_id           BIGINT            NULL                              COMMENT '记录人当时的所属部门 ID',
    creator           BIGINT            NULL                              COMMENT '创建人 ID',
    create_time       DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater           BIGINT            NULL                              COMMENT '更新人 ID',
    update_time       DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis    BIGINT        NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_follow_up_biz (biz_type, biz_id, deleted_millis, follow_up_time),
    KEY idx_crm_follow_up_customer (customer_id, deleted_millis, follow_up_time),
    KEY idx_crm_follow_up_owner_time (owner_user_id, deleted_millis, follow_up_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='销售跟进记录表';

CREATE TABLE crm_activity_task (
    id                  BIGINT        NOT NULL                              COMMENT '主键，雪花 ID',
    title               VARCHAR(128)  NOT NULL                              COMMENT '任务标题',
    content             VARCHAR(1000)     NULL                              COMMENT '任务详情说明',
    task_type           VARCHAR(32)   NOT NULL DEFAULT 'FOLLOW_UP'          COMMENT '任务类型：FOLLOW_UP / QUOTE / SAMPLE / PAYMENT / OTHER',
    priority            SMALLINT      NOT NULL DEFAULT 2                    COMMENT '优先级：1低 2中 3高 4紧急',
    status              SMALLINT      NOT NULL DEFAULT 0                    COMMENT '状态：0待处理(PENDING) 1已完成(COMPLETED) 2已取消(CANCELLED)',
    due_time            DATETIME(3)   NOT NULL                              COMMENT '计划截止时刻（UTC）',
    completed_time      DATETIME(3)       NULL                              COMMENT '实际完成时刻（UTC，可空）',
    biz_type            VARCHAR(32)       NULL                              COMMENT '关联业务类型：customer / lead / opportunity',
    biz_id              BIGINT            NULL                              COMMENT '关联业务记录 ID',
    customer_id         BIGINT            NULL                              COMMENT '关联客户 ID',
    contact_id          BIGINT            NULL                              COMMENT '关联联系人 ID',
    source_follow_up_id BIGINT            NULL                              COMMENT '派生该任务的来源跟进记录 ID',
    assignee_user_id    BIGINT        NOT NULL                              COMMENT '执行负责人用户 ID',
    dept_id             BIGINT            NULL                              COMMENT '执行负责人所属部门 ID',
    creator             BIGINT            NULL                              COMMENT '创建人 ID',
    create_time         DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater             BIGINT            NULL                              COMMENT '更新人 ID',
    update_time         DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis      BIGINT        NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时间戳',
    PRIMARY KEY (id),
    KEY idx_crm_task_assignee_status_due (assignee_user_id, status, deleted_millis, due_time),
    KEY idx_crm_task_dept (dept_id, deleted_millis),
    KEY idx_crm_task_customer (customer_id, deleted_millis),
    KEY idx_crm_task_biz (biz_type, biz_id, deleted_millis)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='销售待办任务表';
