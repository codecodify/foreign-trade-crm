-- 01 Inquiry 模块菜单与按钮权限种子（接续 V19 的 sys_menu ID 76..86、sys_role_menu ID 185..216）。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V21种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 76 AND 86
    OR perms IN ('inquiry:inquiry:query', 'inquiry:inquiry:create', 'inquiry:inquiry:classify',
                 'inquiry:inquiry:assign', 'inquiry:inquiry:claim', 'inquiry:inquiry:reply',
                 'inquiry:inquiry:convert', 'inquiry:inquiry:unlink', 'inquiry:inquiry:ignore',
                 'inquiry:inquiry:restore', 'inquiry:inquiry:delete'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 185 AND 216
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (76,  0, '询盘收件箱',     2, 'inquiry:inquiry:query',    'inquiry', 6, 0, 0, 0),
    (77, 76, '录入询盘',       3, 'inquiry:inquiry:create',   NULL,      1, 0, 0, 0),
    (78, 76, '调整询盘分级',   3, 'inquiry:inquiry:classify', NULL,      2, 0, 0, 0),
    (79, 76, '主管分配询盘',   3, 'inquiry:inquiry:assign',   NULL,      3, 0, 0, 0),
    (80, 76, '待领询盘抢单',   3, 'inquiry:inquiry:claim',    NULL,      4, 0, 0, 0),
    (81, 76, '登记首次回复',   3, 'inquiry:inquiry:reply',    NULL,      5, 0, 0, 0),
    (82, 76, '转线索或关联客户', 3, 'inquiry:inquiry:convert', NULL,      6, 0, 0, 0),
    (83, 76, '主管解除转化关联', 3, 'inquiry:inquiry:unlink',  NULL,      7, 0, 0, 0),
    (84, 76, '忽略垃圾询盘',   3, 'inquiry:inquiry:ignore',   NULL,      8, 0, 0, 0),
    (85, 76, '恢复已忽略询盘', 3, 'inquiry:inquiry:restore',  NULL,      9, 0, 0, 0),
    (86, 76, '删除询盘',       3, 'inquiry:inquiry:delete',   NULL,     10, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES）
-- 对齐业务规则手册 §2.1：主管分配（inquiry:inquiry:assign）与解除转化关联（inquiry:inquiry:unlink）仅授予 BOSS 与 SALES_MANAGER
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套询盘权限
    (185, 1, 76, 0, 0),
    (186, 1, 77, 0, 0),
    (187, 1, 78, 0, 0),
    (188, 1, 79, 0, 0),
    (189, 1, 80, 0, 0),
    (190, 1, 81, 0, 0),
    (191, 1, 82, 0, 0),
    (192, 1, 83, 0, 0),
    (193, 1, 84, 0, 0),
    (194, 1, 85, 0, 0),
    (195, 1, 86, 0, 0),
    -- SALES_MANAGER（业务主管）：全套询盘权限（含分配与解除误转关联）
    (196, 2, 76, 0, 0),
    (197, 2, 77, 0, 0),
    (198, 2, 78, 0, 0),
    (199, 2, 79, 0, 0),
    (200, 2, 80, 0, 0),
    (201, 2, 81, 0, 0),
    (202, 2, 82, 0, 0),
    (203, 2, 83, 0, 0),
    (204, 2, 84, 0, 0),
    (205, 2, 85, 0, 0),
    (206, 2, 86, 0, 0),
    -- SALES（业务员）：查看、录入、改分级、抢单、首次回复、转线索/关联客户、忽略与恢复（无 assign 与 unlink）
    (207, 3, 76, 0, 0),
    (208, 3, 77, 0, 0),
    (209, 3, 78, 0, 0),
    (210, 3, 80, 0, 0),
    (211, 3, 81, 0, 0),
    (212, 3, 82, 0, 0),
    (213, 3, 84, 0, 0),
    (214, 3, 85, 0, 0);
