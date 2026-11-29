-- 01 Order 模块菜单与按钮权限种子（接续 V25 的 sys_menu ID 104..113、sys_role_menu ID 264..297）。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V27种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 104 AND 113
    OR perms IN ('order:order:query', 'order:order:create',
                 'order:order:update', 'order:order:delete',
                 'order:order:submit', 'order:order:approve',
                 'order:order:confirm', 'order:order:advance-status',
                 'order:order:cancel', 'order:order:transfer'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 264 AND 297
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (104,   0, '销售订单与合同',     2, 'order:order:query',          'order', 9, 0, 0, 0),
    (105, 104, '新建销售订单',       3, 'order:order:create',         NULL,    1, 0, 0, 0),
    (106, 104, '修改草稿订单',       3, 'order:order:update',         NULL,    2, 0, 0, 0),
    (107, 104, '删除草稿订单',       3, 'order:order:delete',         NULL,    3, 0, 0, 0),
    (108, 104, '提交与撤回订单',     3, 'order:order:submit',         NULL,    4, 0, 0, 0),
    (109, 104, '主管审批销售订单',   3, 'order:order:approve',        NULL,    5, 0, 0, 0),
    (110, 104, '确认并锁定订单',     3, 'order:order:confirm',        NULL,    6, 0, 0, 0),
    (111, 104, '推进订单履约状态',   3, 'order:order:advance-status', NULL,    7, 0, 0, 0),
    (112, 104, '取消销售订单',       3, 'order:order:cancel',         NULL,    8, 0, 0, 0),
    (113, 104, '转移销售订单',       3, 'order:order:transfer',       NULL,    9, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES / 4 MERCHANDISER / 5 FINANCE）
-- 对齐业务规则手册 §3.7 与 §4：订单审批（order:order:approve）与取消（order:order:cancel）仅授予 BOSS 与 SALES_MANAGER
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套销售订单与审批权限
    (264, 1, 104, 0, 0),
    (265, 1, 105, 0, 0),
    (266, 1, 106, 0, 0),
    (267, 1, 107, 0, 0),
    (268, 1, 108, 0, 0),
    (269, 1, 109, 0, 0),
    (270, 1, 110, 0, 0),
    (271, 1, 111, 0, 0),
    (272, 1, 112, 0, 0),
    (273, 1, 113, 0, 0),
    -- SALES_MANAGER（业务主管）：全套销售订单与审批权限
    (274, 2, 104, 0, 0),
    (275, 2, 105, 0, 0),
    (276, 2, 106, 0, 0),
    (277, 2, 107, 0, 0),
    (278, 2, 108, 0, 0),
    (279, 2, 109, 0, 0),
    (280, 2, 110, 0, 0),
    (281, 2, 111, 0, 0),
    (282, 2, 112, 0, 0),
    (283, 2, 113, 0, 0),
    -- SALES（业务员）：新建、修改/删除草稿、提交/撤回、确认锁定、推进履约状态、转移（无 order:order:approve 与 order:order:cancel）
    (284, 3, 104, 0, 0),
    (285, 3, 105, 0, 0),
    (286, 3, 106, 0, 0),
    (287, 3, 107, 0, 0),
    (288, 3, 108, 0, 0),
    (289, 3, 110, 0, 0),
    (290, 3, 111, 0, 0),
    (291, 3, 113, 0, 0),
    -- MERCHANDISER（跟单）：查看、协助录单/修改草稿、确认与推进生产/出运节点
    (292, 4, 104, 0, 0),
    (293, 4, 105, 0, 0),
    (294, 4, 106, 0, 0),
    (295, 4, 110, 0, 0),
    (296, 4, 111, 0, 0),
    -- FINANCE（财务）：查看销售订单
    (297, 5, 104, 0, 0);
