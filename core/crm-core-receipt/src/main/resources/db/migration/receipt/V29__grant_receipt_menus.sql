-- 01 Receipt 模块菜单与按钮权限种子（接续 V27 的 sys_menu ID 114..123、sys_role_menu ID 298..336）。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V29种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 114 AND 123
    OR perms IN ('receipt:plan:query', 'receipt:plan:create',
                 'receipt:plan:update', 'receipt:plan:delete',
                 'receipt:receipt:query', 'receipt:receipt:create',
                 'receipt:receipt:update', 'receipt:receipt:delete',
                 'receipt:receipt:submit', 'receipt:receipt:approve'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 298 AND 336
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (114,   0, '回款计划管理',       2, 'receipt:plan:query',      'receipt-plan', 10, 0, 0, 0),
    (115, 114, '新建回款计划',       3, 'receipt:plan:create',     NULL,            1, 0, 0, 0),
    (116, 114, '修改回款计划',       3, 'receipt:plan:update',     NULL,            2, 0, 0, 0),
    (117, 114, '删除回款计划',       3, 'receipt:plan:delete',     NULL,            3, 0, 0, 0),
    (118,   0, '回款单管理',         2, 'receipt:receipt:query',   'receipt',      11, 0, 0, 0),
    (119, 118, '新建回款单',         3, 'receipt:receipt:create',  NULL,            1, 0, 0, 0),
    (120, 118, '修改草稿回款单',     3, 'receipt:receipt:update',  NULL,            2, 0, 0, 0),
    (121, 118, '删除草稿回款单',     3, 'receipt:receipt:delete',  NULL,            3, 0, 0, 0),
    (122, 118, '提交与撤回回款单',   3, 'receipt:receipt:submit',  NULL,            4, 0, 0, 0),
    (123, 118, '审批回款单',         3, 'receipt:receipt:approve', NULL,            5, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES / 5 FINANCE）
-- 对齐业务规则手册 §2.7 与 §4：回款审批（receipt:receipt:approve）授予 BOSS、SALES_MANAGER 与 FINANCE，普通业务员 SALES 无回款审批权限
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套回款计划与回款单权限
    (298, 1, 114, 0, 0),
    (299, 1, 115, 0, 0),
    (300, 1, 116, 0, 0),
    (301, 1, 117, 0, 0),
    (302, 1, 118, 0, 0),
    (303, 1, 119, 0, 0),
    (304, 1, 120, 0, 0),
    (305, 1, 121, 0, 0),
    (306, 1, 122, 0, 0),
    (307, 1, 123, 0, 0),
    -- SALES_MANAGER（业务主管）：全套回款计划与回款单权限
    (308, 2, 114, 0, 0),
    (309, 2, 115, 0, 0),
    (310, 2, 116, 0, 0),
    (311, 2, 117, 0, 0),
    (312, 2, 118, 0, 0),
    (313, 2, 119, 0, 0),
    (314, 2, 120, 0, 0),
    (315, 2, 121, 0, 0),
    (316, 2, 122, 0, 0),
    (317, 2, 123, 0, 0),
    -- SALES（业务员）：回款计划维护与回款单登记/提交/撤回（无 123 receipt:receipt:approve）
    (318, 3, 114, 0, 0),
    (319, 3, 115, 0, 0),
    (320, 3, 116, 0, 0),
    (321, 3, 117, 0, 0),
    (322, 3, 118, 0, 0),
    (323, 3, 119, 0, 0),
    (324, 3, 120, 0, 0),
    (325, 3, 121, 0, 0),
    (326, 3, 122, 0, 0),
    -- FINANCE（财务）：全套回款计划、回款登记与回款审批权限
    (327, 5, 114, 0, 0),
    (328, 5, 115, 0, 0),
    (329, 5, 116, 0, 0),
    (330, 5, 117, 0, 0),
    (331, 5, 118, 0, 0),
    (332, 5, 119, 0, 0),
    (333, 5, 120, 0, 0),
    (334, 5, 121, 0, 0),
    (335, 5, 122, 0, 0),
    (336, 5, 123, 0, 0);
