-- 04 角色与权限管理第一阶段：登记角色管理、菜单查询与用户角色分配的管理权限种子，并授予 BOSS。
-- 只增版本，不改 V1–V6；不新增表，不建物理外键。种子 ID 接续 V5（菜单 1–10、角色 1–5、角色菜单 1–10），
-- 显式主键插入。冲突检查只读已有行，命中后用重复主键使本语句失败，不会写入新行。
-- 后续插入与检查在同一事务内，失败则全部回滚，不留下部分授权。
-- 新环境与从 V6 升级的环境都得到相同的管理权限种子；admin 用户与其 BOSS 绑定仍由运行时初始化建立。

-- 活跃菜单已占用种子 ID 或权限串时，重复插入该 ID 使迁移失败。无冲突时本语句不写行。
INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V7种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id IN (11, 12, 13, 14, 15, 16, 17)
    OR perms IN ('system:role:query', 'system:role:create', 'system:role:update', 'system:role:delete',
                 'system:role:assign-menu', 'system:menu:query', 'system:permission:assign-user-role'))
LIMIT 1;

-- 活跃角色菜单已占用种子 ID 时同样失败。无冲突时不写行。
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id IN (11, 12, 13, 14, 15, 16, 17)
LIMIT 1;

-- 角色管理页面与写操作按钮、菜单查询入口、用户角色分配按钮。
INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (11, 1, '角色管理',      2, 'system:role:query',                 'role',   1, 0, 0, 0),
    (12, 11, '新增角色',     3, 'system:role:create',                NULL,     1, 0, 0, 0),
    (13, 11, '编辑角色',     3, 'system:role:update',                NULL,     2, 0, 0, 0),
    (14, 11, '删除角色',     3, 'system:role:delete',                NULL,     3, 0, 0, 0),
    (15, 11, '角色配菜单',   3, 'system:role:assign-menu',           NULL,     4, 0, 0, 0),
    (16, 1, '菜单管理',      2, 'system:menu:query',                 'menu',   2, 0, 0, 0),
    (17, 2, '分配用户角色',  3, 'system:permission:assign-user-role', NULL,    5, 0, 0, 0);

-- BOSS 追加本阶段管理权限，保留 V5 已有的全部 System 菜单授权；BOSS 必须保留最低管理权限集。
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    (11, 1, 11, 0, 0),
    (12, 1, 12, 0, 0),
    (13, 1, 13, 0, 0),
    (14, 1, 14, 0, 0),
    (15, 1, 15, 0, 0),
    (16, 1, 16, 0, 0),
    (17, 1, 17, 0, 0);
