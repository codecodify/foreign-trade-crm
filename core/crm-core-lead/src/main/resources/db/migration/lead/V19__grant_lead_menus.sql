-- 01 Lead 模块菜单与按钮权限种子（接续 V17 的 sys_menu ID 68..76、sys_role_menu ID 162..185）。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V19种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 68 AND 76
    OR perms IN ('lead:lead:query', 'lead:lead:create', 'lead:lead:update', 'lead:lead:delete',
                 'lead:lead:transform', 'lead:lead:disqualify', 'lead:lead:reopen', 'lead:lead:transfer'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 162 AND 185
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (68,  0, '线索管理',     2, 'lead:lead:query',      'lead', 5, 0, 0, 0),
    (69, 68, '新建线索',     3, 'lead:lead:create',     NULL,   1, 0, 0, 0),
    (70, 68, '修改线索',     3, 'lead:lead:update',     NULL,   2, 0, 0, 0),
    (71, 68, '删除线索',     3, 'lead:lead:delete',     NULL,   3, 0, 0, 0),
    (72, 68, '线索转客户',   3, 'lead:lead:transform',  NULL,   4, 0, 0, 0),
    (73, 68, '标记无效线索', 3, 'lead:lead:disqualify', NULL,   5, 0, 0, 0),
    (74, 68, '恢复无效线索', 3, 'lead:lead:reopen',     NULL,   6, 0, 0, 0),
    (75, 68, '转移线索',     3, 'lead:lead:transfer',   NULL,   7, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES）
-- 对齐业务规则手册 §2.2：无效线索恢复（lead:lead:reopen）仅授予 BOSS 与 SALES_MANAGER，普通业务员 SALES 无该权限
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套线索管理与恢复权限
    (162, 1, 68, 0, 0),
    (163, 1, 69, 0, 0),
    (164, 1, 70, 0, 0),
    (165, 1, 71, 0, 0),
    (166, 1, 72, 0, 0),
    (167, 1, 73, 0, 0),
    (168, 1, 74, 0, 0),
    (169, 1, 75, 0, 0),
    -- SALES_MANAGER（业务主管）：全套线索管理与恢复权限
    (170, 2, 68, 0, 0),
    (171, 2, 69, 0, 0),
    (172, 2, 70, 0, 0),
    (173, 2, 71, 0, 0),
    (174, 2, 72, 0, 0),
    (175, 2, 73, 0, 0),
    (176, 2, 74, 0, 0),
    (177, 2, 75, 0, 0),
    -- SALES（业务员）：线索增删改查、转客户、标记无效、转移本人线索（无 lead:lead:reopen）
    (178, 3, 68, 0, 0),
    (179, 3, 69, 0, 0),
    (180, 3, 70, 0, 0),
    (181, 3, 71, 0, 0),
    (182, 3, 72, 0, 0),
    (183, 3, 73, 0, 0),
    (184, 3, 75, 0, 0);
