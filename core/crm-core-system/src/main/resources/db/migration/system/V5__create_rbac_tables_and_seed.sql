-- 最小 RBAC 基础：角色、菜单（权限）、用户角色、角色菜单关联表及预置种子。
-- 只增版本，不改历史迁移；不建物理外键；业务唯一索引含 deleted_millis。
-- admin 用户与 sys_user_role 授权由运行时 AdminProvisioning 建立，初始密码由部署注入，不在本脚本写死凭据。

CREATE TABLE sys_role (
    id          BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    code        VARCHAR(64)  NOT NULL                              COMMENT '角色编码，如 BOSS',
    name        VARCHAR(64)  NOT NULL                              COMMENT '显示名',
    data_scope  SMALLINT     NOT NULL DEFAULT 5                    COMMENT '数据范围：1 全部 2 自定义部门 3 本部门 4 本部门及以下 5 仅本人',
    sort        INT          NOT NULL DEFAULT 0                    COMMENT '显示顺序，升序',
    status      SMALLINT     NOT NULL DEFAULT 0                    COMMENT '状态：0 启用，1 禁用',
    remark      VARCHAR(500)      NULL                             COMMENT '说明',
    creator     BIGINT           NULL                              COMMENT '创建人 ID',
    create_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater     BIGINT           NULL                              COMMENT '更新人 ID',
    update_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT    NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_code (code, deleted_millis),
    KEY idx_sys_role_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='角色表；预置角色不允许删除或改 code';

CREATE TABLE sys_menu (
    id          BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    parent_id   BIGINT       NOT NULL DEFAULT 0                    COMMENT '父菜单 ID，根为 0',
    name        VARCHAR(64)  NOT NULL                              COMMENT '显示名',
    type        SMALLINT     NOT NULL                              COMMENT '类型：1 目录 2 菜单 3 按钮',
    perms       VARCHAR(128)      NULL                             COMMENT '权限串 模块:资源:动作；目录为空',
    path        VARCHAR(255)      NULL                             COMMENT '前端路由路径（菜单才有）',
    icon        VARCHAR(64)       NULL                             COMMENT '图标',
    sort        INT          NOT NULL DEFAULT 0                    COMMENT '同级排序，升序',
    status      SMALLINT     NOT NULL DEFAULT 0                    COMMENT '状态：0 启用，1 禁用（禁用即权限串失效）',
    creator     BIGINT           NULL                              COMMENT '创建人 ID',
    create_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater     BIGINT           NULL                              COMMENT '更新人 ID',
    update_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT    NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id),
    KEY idx_sys_menu_parent_id (parent_id),
    KEY idx_sys_menu_perms (perms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='菜单权限表；parent_id 为浅树关系，内存组树，无 ancestors';

CREATE TABLE sys_user_role (
    id          BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    user_id     BIGINT       NOT NULL                              COMMENT '用户 ID，逻辑关联 sys_user.id',
    role_id     BIGINT       NOT NULL                              COMMENT '角色 ID，逻辑关联 sys_role.id',
    creator     BIGINT           NULL                              COMMENT '创建人 ID',
    create_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater     BIGINT           NULL                              COMMENT '更新人 ID',
    update_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT    NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_role (user_id, role_id, deleted_millis),
    KEY idx_sys_user_role_role_id (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='用户角色授权关联表';

CREATE TABLE sys_role_menu (
    id          BIGINT       NOT NULL                              COMMENT '主键，雪花 ID',
    role_id     BIGINT       NOT NULL                              COMMENT '角色 ID，逻辑关联 sys_role.id',
    menu_id     BIGINT       NOT NULL                              COMMENT '菜单 ID，逻辑关联 sys_menu.id',
    creator     BIGINT           NULL                              COMMENT '创建人 ID',
    create_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    updater     BIGINT           NULL                              COMMENT '更新人 ID',
    update_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
    deleted_millis BIGINT    NOT NULL DEFAULT 0                    COMMENT '逻辑删除标记：0 未删除，非 0 为删除时刻 UTC 毫秒',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_menu (role_id, menu_id, deleted_millis),
    KEY idx_sys_role_menu_menu_id (menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='角色菜单授权关联表';

-- 预置角色：data_scope 见 04 文档；功能权限另由菜单授权控制。
INSERT INTO sys_role (id, code, name, data_scope, sort, status, remark, creator, updater) VALUES
    (1, 'BOSS',           '老板',     1, 1, 0, '具备相应功能权限时覆盖全部记录', 0, 0),
    (2, 'SALES_MANAGER',  '业务主管', 4, 2, 0, '改派、审批等另需功能权限',       0, 0),
    (3, 'SALES',          '业务员',   5, 3, 0, '共享记录通过成员层补充',         0, 0),
    (4, 'MERCHANDISER',   '跟单',     5, 4, 0, '以只读权限和协助录单为主',       0, 0),
    (5, 'FINANCE',        '财务',     1, 5, 0, '只读、回款，不因此取得销售写权限', 0, 0);

-- System 现有端点权限种子：目录/菜单/按钮三级；按钮承载写权限串，菜单承载查询权限串。
INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (1,  0, '系统管理',        1, NULL,                  'system',   1, 0, 0, 0),
    (2,  1, '用户管理',        2, 'system:user:query',   'user',     1, 0, 0, 0),
    (3,  2, '新增用户',        3, 'system:user:create',  NULL,       1, 0, 0, 0),
    (4,  2, '编辑用户',        3, 'system:user:update',  NULL,       2, 0, 0, 0),
    (5,  2, '删除用户',        3, 'system:user:delete',  NULL,       3, 0, 0, 0),
    (6,  2, '强制下线',        3, 'system:user:delete-token', NULL,   4, 0, 0, 0),
    (7,  1, '部门管理',        2, 'system:dept:query',   'dept',     2, 0, 0, 0),
    (8,  7, '新增部门',        3, 'system:dept:create',  NULL,       1, 0, 0, 0),
    (9,  7, '编辑部门',        3, 'system:dept:update',  NULL,       2, 0, 0, 0),
    (10, 7, '删除部门',        3, 'system:dept:delete',  NULL,       3, 0, 0, 0);

-- BOSS 初始授予全部 System 菜单；业务模块安装时登记其菜单并配置角色授权。
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (1, 1, 1, 0, 0),
    (2, 1, 2, 0, 0),
    (3, 1, 3, 0, 0),
    (4, 1, 4, 0, 0),
    (5, 1, 5, 0, 0),
    (6, 1, 6, 0, 0),
    (7, 1, 7, 0, 0),
    (8, 1, 8, 0, 0),
    (9, 1, 9, 0, 0),
    (10, 1, 10, 0, 0);
