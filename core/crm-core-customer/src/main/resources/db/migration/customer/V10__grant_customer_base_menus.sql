-- 01 客户与联系人：登记客户档案与联系人管理菜单及按钮权限种子，并按业务规则角色矩阵默认授予预置角色。
-- 种子 ID 接续 V8（菜单 1–23、角色菜单 1–23），显式主键插入；冲突检查命中时通过重复主键使迁移失败并整体回滚。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V10种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 24 AND 34
    OR perms IN ('customer:customer:query', 'customer:customer:create', 'customer:customer:update',
                 'customer:customer:delete', 'customer:customer:export',
                 'customer:contact:query', 'customer:contact:create', 'customer:contact:update',
                 'customer:contact:delete', 'customer:contact:plain'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 24 AND 61
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (24,  0, '客户管理',       1, NULL,                       'customer', 2, 0, 0, 0),
    (25, 24, '客户档案',       2, 'customer:customer:query',  'profile',  1, 0, 0, 0),
    (26, 25, '新建客户',       3, 'customer:customer:create', NULL,       1, 0, 0, 0),
    (27, 25, '编辑客户',       3, 'customer:customer:update', NULL,       2, 0, 0, 0),
    (28, 25, '删除客户',       3, 'customer:customer:delete', NULL,       3, 0, 0, 0),
    (29, 25, '导出客户',       3, 'customer:customer:export', NULL,       4, 0, 0, 0),
    (30, 24, '联系人管理',     2, 'customer:contact:query',   'contact',  2, 0, 0, 0),
    (31, 30, '新建联系人',     3, 'customer:contact:create',  NULL,       1, 0, 0, 0),
    (32, 30, '编辑联系人',     3, 'customer:contact:update',  NULL,       2, 0, 0, 0),
    (33, 30, '删除联系人',     3, 'customer:contact:delete',  NULL,       3, 0, 0, 0),
    (34, 30, '查看联系人明文', 3, 'customer:contact:plain',   NULL,       4, 0, 0, 0);

-- 按预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES / 4 MERCHANDISER / 5 FINANCE）授予默认权限
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套客户与联系人权限
    (24, 1, 24, 0, 0),
    (25, 1, 25, 0, 0),
    (26, 1, 26, 0, 0),
    (27, 1, 27, 0, 0),
    (28, 1, 28, 0, 0),
    (29, 1, 29, 0, 0),
    (30, 1, 30, 0, 0),
    (31, 1, 31, 0, 0),
    (32, 1, 32, 0, 0),
    (33, 1, 33, 0, 0),
    (34, 1, 34, 0, 0),
    -- SALES_MANAGER（业务主管）：本部门及以下全套客户与联系人权限（含导出）
    (35, 2, 24, 0, 0),
    (36, 2, 25, 0, 0),
    (37, 2, 26, 0, 0),
    (38, 2, 27, 0, 0),
    (39, 2, 28, 0, 0),
    (40, 2, 29, 0, 0),
    (41, 2, 30, 0, 0),
    (42, 2, 31, 0, 0),
    (43, 2, 32, 0, 0),
    (44, 2, 33, 0, 0),
    (45, 2, 34, 0, 0),
    -- SALES（业务员）：本人及协作范围内的客户与联系人读写及明文查看（不含导出）
    (46, 3, 24, 0, 0),
    (47, 3, 25, 0, 0),
    (48, 3, 26, 0, 0),
    (49, 3, 27, 0, 0),
    (50, 3, 28, 0, 0),
    (51, 3, 30, 0, 0),
    (52, 3, 31, 0, 0),
    (53, 3, 32, 0, 0),
    (54, 3, 33, 0, 0),
    (55, 3, 34, 0, 0),
    -- MERCHANDISER（跟单）：客户与联系人只读
    (56, 4, 24, 0, 0),
    (57, 4, 25, 0, 0),
    (58, 4, 30, 0, 0),
    -- FINANCE（财务）：客户与联系人只读
    (59, 5, 24, 0, 0),
    (60, 5, 25, 0, 0),
    (61, 5, 30, 0, 0);
