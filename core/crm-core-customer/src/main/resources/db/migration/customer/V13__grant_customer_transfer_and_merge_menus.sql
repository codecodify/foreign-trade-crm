-- 04 转移、合并与协作：登记客户转移（customer:customer:transfer）与主管客户合并（customer:customer:merge）按钮权限种子。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V13种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 46 AND 47
    OR perms IN ('customer:customer:transfer', 'customer:customer:merge'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 91 AND 95
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (46, 25, '转移客户', 3, 'customer:customer:transfer', NULL, 6, 0, 0, 0),
    (47, 25, '合并客户', 3, 'customer:customer:merge',    NULL, 7, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES）
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：转移与合并
    (91, 1, 46, 0, 0),
    (92, 1, 47, 0, 0),
    -- SALES_MANAGER（业务主管）：本部门及以下客户转移与合并
    (93, 2, 46, 0, 0),
    (94, 2, 47, 0, 0),
    -- SALES（业务员）：本人名下客户转移（不含主管客户合并）
    (95, 3, 46, 0, 0);
