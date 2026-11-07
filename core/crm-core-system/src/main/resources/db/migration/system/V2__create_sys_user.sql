CREATE TABLE sys_user (
    id                       BIGINT        NOT NULL                                 COMMENT '主键，应用侧生成的雪花 ID',
    username                 VARCHAR(64)   NOT NULL                                 COMMENT '登录账号，创建后不允许修改',
    password                 VARCHAR(128)  NOT NULL                                 COMMENT 'BCrypt 密码哈希',
    nickname                 VARCHAR(64)   NOT NULL                                 COMMENT '显示名（真实姓名）',
    dept_id                  BIGINT            NULL                                 COMMENT '所属部门 ID，逻辑关联 sys_dept.id；空表示未分配部门',
    email                    VARCHAR(128)      NULL                                 COMMENT '工作邮箱',
    mobile                   VARCHAR(32)       NULL                                 COMMENT '手机号',
    work_start_time          TIME              NULL                                 COMMENT '个人上班时间；空 = 跟随全局',
    work_end_time            TIME              NULL                                 COMMENT '个人下班时间；必须与上班时间同时为空或同时非空',
    password_change_required TINYINT(1)    NOT NULL DEFAULT 0                      COMMENT '是否强制改密：种子管理员为 1，普通用户默认 0',
    status                   SMALLINT      NOT NULL DEFAULT 0                      COMMENT '状态：0 启用，1 禁用；离职采用禁用并吊销会话',
    remark                   VARCHAR(500)      NULL                                 COMMENT '备注',
    creator                  BIGINT            NULL                                 COMMENT '创建人 ID',
    create_time              DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3)    COMMENT '创建时间（UTC）',
    updater                  BIGINT            NULL                                 COMMENT '更新人 ID',
    update_time              DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3)    COMMENT '更新时间（UTC）',
    deleted_millis           BIGINT        NOT NULL DEFAULT 0                      COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻的 UTC 毫秒时间戳',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username, deleted_millis),
    KEY idx_sys_user_dept_id (dept_id),
    KEY idx_sys_user_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='员工用户表；种子管理员由部署注入初始密码后创建，不在迁移中写死凭据';
