-- 09 第一批快捷能力授权：离职员工一键交接、客户 / 线索 / 产品 CSV 批量导入按钮权限种子。
-- 只增版本，不改 V1–V32。菜单 ID 接续 V32（128），角色菜单 ID 接续 V32（345）。

-- 活跃菜单冲突检查
INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V33种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 129 AND 132
    OR perms IN ('system:user:handover', 'customer:customer:import', 'lead:lead:import', 'product:product:import'))
LIMIT 1;

-- 活跃角色菜单冲突检查
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 346 AND 352
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (129, 2,  '离职一键交接', 3, 'system:user:handover',     NULL, 5, 0, 0, 0),
    (130, 25, '批量导入客户', 3, 'customer:customer:import', NULL, 5, 0, 0, 0),
    (131, 68, '批量导入线索', 3, 'lead:lead:import',         NULL, 8, 0, 0, 0),
    (132, 63, '批量导入产品', 3, 'product:product:import',   NULL, 5, 0, 0, 0);

-- 角色授权：离职交接仅默认授予 BOSS（role_id=1）；批量导入默认授予 BOSS（1）与业务主管 SALES_MANAGER（2）
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (346, 1, 129, 0, 0),
    (347, 1, 130, 0, 0),
    (348, 2, 130, 0, 0),
    (349, 1, 131, 0, 0),
    (350, 2, 131, 0, 0),
    (351, 1, 132, 0, 0),
    (352, 2, 132, 0, 0);
