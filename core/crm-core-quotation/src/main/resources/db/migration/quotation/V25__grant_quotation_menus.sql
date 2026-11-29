-- 01 Quotation 模块菜单与按钮权限种子（接续 V23 的 sys_menu ID 94..103、sys_role_menu ID 235..263）。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V25种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 94 AND 103
    OR perms IN ('quotation:quotation:query', 'quotation:quotation:create',
                 'quotation:quotation:update', 'quotation:quotation:delete',
                 'quotation:quotation:submit', 'quotation:quotation:approve',
                 'quotation:quotation:send', 'quotation:quotation:confirm',
                 'quotation:quotation:convert-pi'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 235 AND 263
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (94,  0, '报价与形式发票',   2, 'quotation:quotation:query',      'quotation', 8, 0, 0, 0),
    (95, 94, '新建报价单',       3, 'quotation:quotation:create',     NULL,        1, 0, 0, 0),
    (96, 94, '修改草稿报价单',   3, 'quotation:quotation:update',     NULL,        2, 0, 0, 0),
    (97, 94, '删除草稿报价单',   3, 'quotation:quotation:delete',     NULL,        3, 0, 0, 0),
    (98, 94, '提交与撤回报价单', 3, 'quotation:quotation:submit',     NULL,        4, 0, 0, 0),
    (99, 94, '主管审批底价报价', 3, 'quotation:quotation:approve',    NULL,        5, 0, 0, 0),
    (100, 94, '发送报价单',      3, 'quotation:quotation:send',       NULL,        6, 0, 0, 0),
    (101, 94, '登记客户确认',    3, 'quotation:quotation:confirm',    NULL,        7, 0, 0, 0),
    (102, 94, '一键转形式发票PI', 3, 'quotation:quotation:convert-pi', NULL,        8, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES / 5 FINANCE）
-- 对齐业务规则手册 §3.6 与 §4：底价与超限折扣审批（quotation:quotation:approve）仅授予 BOSS 与 SALES_MANAGER
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套报价单与审批权限
    (235, 1, 94, 0, 0),
    (236, 1, 95, 0, 0),
    (237, 1, 96, 0, 0),
    (238, 1, 97, 0, 0),
    (239, 1, 98, 0, 0),
    (240, 1, 99, 0, 0),
    (241, 1, 100, 0, 0),
    (242, 1, 101, 0, 0),
    (243, 1, 102, 0, 0),
    -- SALES_MANAGER（业务主管）：全套报价单与底价审批权限
    (244, 2, 94, 0, 0),
    (245, 2, 95, 0, 0),
    (246, 2, 96, 0, 0),
    (247, 2, 97, 0, 0),
    (248, 2, 98, 0, 0),
    (249, 2, 99, 0, 0),
    (250, 2, 100, 0, 0),
    (251, 2, 101, 0, 0),
    (252, 2, 102, 0, 0),
    -- SALES（业务员）：新建、修改/删除草稿、提交/撤回、发送、客户确认、转 PI（无 quotation:quotation:approve）
    (253, 3, 94, 0, 0),
    (254, 3, 95, 0, 0),
    (255, 3, 96, 0, 0),
    (256, 3, 97, 0, 0),
    (257, 3, 98, 0, 0),
    (258, 3, 100, 0, 0),
    (259, 3, 101, 0, 0),
    (260, 3, 102, 0, 0),
    -- FINANCE（财务）：查看报价单与 PI
    (261, 5, 94, 0, 0);
