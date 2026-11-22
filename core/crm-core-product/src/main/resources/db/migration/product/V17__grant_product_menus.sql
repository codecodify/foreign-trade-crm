-- 01..02 Product 模块菜单与按钮权限种子（接续 V15 的 sys_menu ID 58..68、sys_role_menu ID 132..165）。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V17种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 58 AND 68
    OR perms IN ('product:category:query', 'product:category:create', 'product:category:update',
                 'product:category:delete', 'product:product:query', 'product:product:create',
                 'product:product:update', 'product:product:delete', 'product:price:view-cost'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 132 AND 165
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (58,  0, '产品管理',         1, NULL,                      'product',  4, 0, 0, 0),
    (59, 58, '产品分类',         2, 'product:category:query',  'category', 1, 0, 0, 0),
    (60, 59, '新建分类',         3, 'product:category:create', NULL,       1, 0, 0, 0),
    (61, 59, '修改分类',         3, 'product:category:update', NULL,       2, 0, 0, 0),
    (62, 59, '删除分类',         3, 'product:category:delete', NULL,       3, 0, 0, 0),
    (63, 58, '产品档案',         2, 'product:product:query',   'catalog',  2, 0, 0, 0),
    (64, 63, '新建产品',         3, 'product:product:create',  NULL,       1, 0, 0, 0),
    (65, 63, '修改产品',         3, 'product:product:update',  NULL,       2, 0, 0, 0),
    (66, 63, '删除产品',         3, 'product:product:delete',  NULL,       3, 0, 0, 0),
    (67, 63, '查看与维护底价成本', 3, 'product:price:view-cost', NULL,       4, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES / 4 MERCHANDISER / 5 FINANCE）
-- 对齐业务规则手册 §4 权限矩阵：查看底价/成本价仅授予 BOSS、SALES_MANAGER、FINANCE
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套产品分类、产品档案及底价/成本价权限
    (132, 1, 58, 0, 0),
    (133, 1, 59, 0, 0),
    (134, 1, 60, 0, 0),
    (135, 1, 61, 0, 0),
    (136, 1, 62, 0, 0),
    (137, 1, 63, 0, 0),
    (138, 1, 64, 0, 0),
    (139, 1, 65, 0, 0),
    (140, 1, 66, 0, 0),
    (141, 1, 67, 0, 0),
    -- SALES_MANAGER（业务主管）：全套产品分类、产品档案及底价/成本价查看与维护
    (142, 2, 58, 0, 0),
    (143, 2, 59, 0, 0),
    (144, 2, 60, 0, 0),
    (145, 2, 61, 0, 0),
    (146, 2, 62, 0, 0),
    (147, 2, 63, 0, 0),
    (148, 2, 64, 0, 0),
    (149, 2, 65, 0, 0),
    (150, 2, 66, 0, 0),
    (151, 2, 67, 0, 0),
    -- SALES（业务员）：仅查看产品分类与产品档案（无 product:price:view-cost，只看销售价与阶梯价）
    (152, 3, 58, 0, 0),
    (153, 3, 59, 0, 0),
    (154, 3, 63, 0, 0),
    -- MERCHANDISER（跟单）：仅查看产品分类与产品档案（无 product:price:view-cost）
    (155, 4, 58, 0, 0),
    (156, 4, 59, 0, 0),
    (157, 4, 63, 0, 0),
    -- FINANCE（财务）：查看产品分类、产品档案及底价/成本价（拥有 product:price:view-cost）
    (158, 5, 58, 0, 0),
    (159, 5, 59, 0, 0),
    (160, 5, 63, 0, 0),
    (161, 5, 67, 0, 0);
