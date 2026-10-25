CREATE TABLE sys_dept (
    id             BIGINT       NOT NULL                              COMMENT '主键，应用侧生成的雪花 ID',
    parent_id      BIGINT       NOT NULL DEFAULT 0                    COMMENT '父部门 ID，0 表示顶级部门',
    ancestors      VARCHAR(500) NOT NULL DEFAULT '0'                  COMMENT '祖先路径，逗号分隔的祖先部门 ID，根部门为 0',
    name           VARCHAR(64)  NOT NULL                              COMMENT '部门名称',
    leader_user_id BIGINT           NULL                              COMMENT '负责人用户 ID，可为空',
    sort           INT          NOT NULL DEFAULT 0                    COMMENT '同级排序值，升序排列',
    status         SMALLINT     NOT NULL DEFAULT 0                    COMMENT '状态：0 启用，1 停用',
    creator        BIGINT           NULL                              COMMENT '创建人 ID',
    create_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updater        BIGINT           NULL                              COMMENT '更新人 ID',
    update_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted_millis BIGINT       NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    KEY idx_sys_dept_parent_id (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='部门表，ancestors 保存祖先路径';

INSERT INTO sys_dept (id, parent_id, ancestors, name, sort, status, creator, updater)
VALUES (100, 0, '0', '总公司', 0, 0, 0, 0);
