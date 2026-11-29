-- 01 Opportunity 模块菜单与按钮权限种子（接续 V21 的 sys_menu ID 87..94、sys_role_menu ID 215..238）。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V23种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 87 AND 94
    OR perms IN ('opportunity:opportunity:query', 'opportunity:opportunity:create',
                 'opportunity:opportunity:update', 'opportunity:opportunity:delete',
                 'opportunity:opportunity:advance-stage', 'opportunity:opportunity:reopen',
                 'opportunity:opportunity:transfer'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 215 AND 238
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (87,  0, '商机管理',       2, 'opportunity:opportunity:query',         'opportunity', 7, 0, 0, 0),
    (88, 87, '新建商机',       3, 'opportunity:opportunity:create',        NULL,          1, 0, 0, 0),
    (89, 87, '修改商机',       3, 'opportunity:opportunity:update',        NULL,          2, 0, 0, 0),
    (90, 87, '删除商机',       3, 'opportunity:opportunity:delete',        NULL,          3, 0, 0, 0),
    (91, 87, '推进商机阶段',   3, 'opportunity:opportunity:advance-stage', NULL,          4, 0, 0, 0),
    (92, 87, '主管重开商机',   3, 'opportunity:opportunity:reopen',        NULL,          5, 0, 0, 0),
    (93, 87, '转移商机负责人', 3, 'opportunity:opportunity:transfer',      NULL,          6, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES）
-- 对齐业务规则手册 §2.4：输单或无效商机的重新打开（opportunity:opportunity:reopen）仅授予 BOSS 与 SALES_MANAGER
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套商机权限
    (215, 1, 87, 0, 0),
    (216, 1, 88, 0, 0),
    (217, 1, 89, 0, 0),
    (218, 1, 90, 0, 0),
    (219, 1, 91, 0, 0),
    (220, 1, 92, 0, 0),
    (221, 1, 93, 0, 0),
    -- SALES_MANAGER（业务主管）：全套商机权限（含重开输单/无效商机）
    (222, 2, 87, 0, 0),
    (223, 2, 88, 0, 0),
    (224, 2, 89, 0, 0),
    (225, 2, 90, 0, 0),
    (226, 2, 91, 0, 0),
    (227, 2, 92, 0, 0),
    (228, 2, 93, 0, 0),
    -- SALES（业务员）：商机增删改查、推进阶段、转移本人商机（无 opportunity:opportunity:reopen）
    (229, 3, 87, 0, 0),
    (230, 3, 88, 0, 0),
    (231, 3, 89, 0, 0),
    (232, 3, 90, 0, 0),
    (233, 3, 91, 0, 0),
    (234, 3, 93, 0, 0);
