-- Statistics 模块菜单与权限种子（接续 V29 的 sys_menu ID 124、sys_role_menu ID 337..341）。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V30种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id = 124 OR perms IN ('statistics:dashboard:query'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 337 AND 341
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (124, 0, '基础看板', 2, 'statistics:dashboard:query', 'statistics', 12, 0, 0, 0);

-- 默认授予全部预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES / 4 MERCHANDISER / 5 FINANCE）：
-- 看板入口对全员开放，每张卡片是否可见、能看到多大范围，由各业务域的查询权限与数据范围决定。
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (337, 1, 124, 0, 0),
    (338, 2, 124, 0, 0),
    (339, 3, 124, 0, 0),
    (340, 4, 124, 0, 0),
    (341, 5, 124, 0, 0);
