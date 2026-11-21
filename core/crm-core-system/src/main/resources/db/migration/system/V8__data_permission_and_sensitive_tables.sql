-- 05 数据权限与 06 敏感字段脱敏基础表及菜单权限种子。
-- 只增版本，不改 V1–V7；不建物理外键。种子 ID 接续 V7（菜单 11–17、角色菜单 11–17），显式主键插入。
-- 活跃菜单或角色菜单冲突检查命中后用重复主键使本语句失败，全部回滚。

CREATE TABLE sys_role_dept (
    id             BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    role_id        BIGINT       NOT NULL                              COMMENT '角色 ID，逻辑关联 sys_role.id',
    dept_id        BIGINT       NOT NULL                              COMMENT '部门 ID，逻辑关联 sys_dept.id',
    creator        BIGINT           NULL                              COMMENT '创建人 ID',
    create_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater        BIGINT           NULL                              COMMENT '更新人 ID',
    update_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT       NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_dept (role_id, dept_id, deleted_millis),
    KEY idx_sys_role_dept_dept_id (dept_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='角色自定义部门范围关联表；仅在 sys_role.data_scope = 2 时生效';

CREATE TABLE sys_biz_member (
    id               BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    biz_type         VARCHAR(32)  NOT NULL                              COMMENT '业务类型，如 customer / opportunity / order',
    biz_id           BIGINT       NOT NULL                              COMMENT '业务记录 ID',
    user_id          BIGINT       NOT NULL                              COMMENT '协作员工 ID，逻辑关联 sys_user.id',
    permission_level SMALLINT     NOT NULL                              COMMENT '权限级别：10 读写，20 只读',
    creator          BIGINT           NULL                              COMMENT '创建人 ID',
    create_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater          BIGINT           NULL                              COMMENT '更新人 ID',
    update_time      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis   BIGINT       NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_biz_member (biz_type, biz_id, user_id, deleted_millis),
    KEY idx_sys_biz_member_user_biz (user_id, biz_type, deleted_millis)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='业务记录协作成员表；记录负责人直接存业务表，协作成员在此登记';

-- 活跃菜单已占用种子 ID 或权限串时使迁移失败
INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V8种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id IN (18, 19, 20, 21, 22, 23)
    OR perms IN ('system:menu:create', 'system:menu:update', 'system:menu:delete',
                 'system:user:plain', 'system:user:plain-mobile', 'system:login-log:query'))
LIMIT 1;

-- 活跃角色菜单已占用种子 ID 时使迁移失败
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id IN (18, 19, 20, 21, 22, 23)
LIMIT 1;

-- 菜单管理写操作按钮、用户敏感字段明文查看权限、登录日志查询菜单
INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (18, 16, '新增菜单',         3, 'system:menu:create',       NULL,        1, 0, 0, 0),
    (19, 16, '编辑菜单',         3, 'system:menu:update',       NULL,        2, 0, 0, 0),
    (20, 16, '删除菜单',         3, 'system:menu:delete',       NULL,        3, 0, 0, 0),
    (21,  2, '查看用户明文',     3, 'system:user:plain',        NULL,        6, 0, 0, 0),
    (22,  2, '查看用户明文手机', 3, 'system:user:plain-mobile', NULL,        7, 0, 0, 0),
    (23,  1, '登录日志',         2, 'system:login-log:query',   'login-log', 5, 0, 0, 0);

-- BOSS 授予全部新增权限
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (18, 1, 18, 0, 0),
    (19, 1, 19, 0, 0),
    (20, 1, 20, 0, 0),
    (21, 1, 21, 0, 0),
    (22, 1, 22, 0, 0),
    (23, 1, 23, 0, 0);
