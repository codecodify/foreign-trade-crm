-- 认证登录会话表：不透明 Bearer Token 与登录日志。只增版本，不改历史迁移；不建物理外键。
-- 发生时刻 datetime(3)/UTC，Java 用 Instant；sys_user_token 带审计与逻辑删除，sys_login_log 只增无逻辑删除。

CREATE TABLE sys_user_token (
    id               BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    user_id          BIGINT       NOT NULL                              COMMENT '用户 ID，逻辑关联 sys_user.id',
    token            VARCHAR(64)  COLLATE utf8mb4_bin NOT NULL           COMMENT '不透明令牌，安全随机 UUID，大小写敏感精确比较',
    expire_time      DATETIME(3)  NOT NULL                              COMMENT '过期时刻（UTC）',
    last_access_time DATETIME(3)  NOT NULL                              COMMENT '最近成功访问（UTC），仅用于滑动续期',
    ip               VARCHAR(64)       NULL                             COMMENT '来源 IP',
    user_agent       VARCHAR(512)      NULL                             COMMENT '客户端标识',
    creator          BIGINT           NULL                              COMMENT '创建人 ID',
    create_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater          BIGINT           NULL                              COMMENT '更新人 ID',
    update_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis   BIGINT       NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为吊销时刻 UTC 毫秒',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_token (token, deleted_millis),
    KEY idx_sys_user_token_user_id (user_id),
    KEY idx_sys_user_token_expire_time (expire_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='登录会话令牌表；认证始终限定未删除且未过期，吊销统一逻辑删除';

CREATE TABLE sys_login_log (
    id          BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    username    VARCHAR(64)  NOT NULL                              COMMENT '尝试登录账号，可无对应用户',
    success     TINYINT(1)   NOT NULL                              COMMENT '登录结果：1 成功，0 失败',
    ip          VARCHAR(64)       NULL                             COMMENT '来源 IP',
    user_agent  VARCHAR(512)      NULL                             COMMENT '客户端标识',
    message     VARCHAR(256)      NULL                             COMMENT '受控原因码，不含密码或明文 Token',
    create_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC），只增日志无逻辑删除',
    PRIMARY KEY (id),
    KEY idx_sys_login_log_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='登录日志；按账号留痕，失败账号可能不存在，不做外键';
