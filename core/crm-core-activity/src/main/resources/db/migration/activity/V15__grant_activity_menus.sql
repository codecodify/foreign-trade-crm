-- 01..03 Activity 模块菜单与按钮权限种子（接续 V13 的 sys_menu ID 48..58、sys_role_menu ID 96..131）。

INSERT INTO sys_menu (id, parent_id, name, type, sort, status, creator, updater)
SELECT id, 0, 'V15种子冲突', 1, 0, 0, 0, 0
FROM sys_menu
WHERE deleted_millis = 0
  AND (id BETWEEN 48 AND 58
    OR perms IN ('activity:follow-up:query', 'activity:follow-up:create', 'activity:follow-up:update',
                 'activity:follow-up:delete', 'activity:task:query', 'activity:task:create',
                 'activity:task:update', 'activity:task:delete', 'activity:reminder:query'))
LIMIT 1;

INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater)
SELECT id, role_id, menu_id, 0, 0
FROM sys_role_menu
WHERE deleted_millis = 0 AND id BETWEEN 96 AND 131
LIMIT 1;

INSERT INTO sys_menu (id, parent_id, name, type, perms, path, sort, status, creator, updater) VALUES
    (48,  0, '跟进与待办',   1, NULL,                        'activity',  3, 0, 0, 0),
    (49, 48, '跟进记录',     2, 'activity:follow-up:query',  'follow-up', 1, 0, 0, 0),
    (50, 49, '新增跟进',     3, 'activity:follow-up:create', NULL,        1, 0, 0, 0),
    (51, 49, '修改跟进',     3, 'activity:follow-up:update', NULL,        2, 0, 0, 0),
    (52, 49, '删除跟进',     3, 'activity:follow-up:delete', NULL,        3, 0, 0, 0),
    (53, 48, '待办任务',     2, 'activity:task:query',       'task',      2, 0, 0, 0),
    (54, 53, '新建待办',     3, 'activity:task:create',      NULL,        1, 0, 0, 0),
    (55, 53, '更新待办',     3, 'activity:task:update',      NULL,        2, 0, 0, 0),
    (56, 53, '删除待办',     3, 'activity:task:delete',      NULL,        3, 0, 0, 0),
    (57, 48, '提醒中心',     2, 'activity:reminder:query',   'reminder',  3, 0, 0, 0);

-- 默认授权给预置角色（1 BOSS / 2 SALES_MANAGER / 3 SALES / 4 MERCHANDISER / 5 FINANCE）
INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES
    -- BOSS（老板）：全套跟进、待办与提醒权限
    (96,  1, 48, 0, 0),
    (97,  1, 49, 0, 0),
    (98,  1, 50, 0, 0),
    (99,  1, 51, 0, 0),
    (100, 1, 52, 0, 0),
    (101, 1, 53, 0, 0),
    (102, 1, 54, 0, 0),
    (103, 1, 55, 0, 0),
    (104, 1, 56, 0, 0),
    (105, 1, 57, 0, 0),
    -- SALES_MANAGER（业务主管）：全套跟进、待办与提醒权限
    (106, 2, 48, 0, 0),
    (107, 2, 49, 0, 0),
    (108, 2, 50, 0, 0),
    (109, 2, 51, 0, 0),
    (110, 2, 52, 0, 0),
    (111, 2, 53, 0, 0),
    (112, 2, 54, 0, 0),
    (113, 2, 55, 0, 0),
    (114, 2, 56, 0, 0),
    (115, 2, 57, 0, 0),
    -- SALES（业务员）：全套跟进、待办与提醒权限
    (116, 3, 48, 0, 0),
    (117, 3, 49, 0, 0),
    (118, 3, 50, 0, 0),
    (119, 3, 51, 0, 0),
    (120, 3, 52, 0, 0),
    (121, 3, 53, 0, 0),
    (122, 3, 54, 0, 0),
    (123, 3, 55, 0, 0),
    (124, 3, 56, 0, 0),
    (125, 3, 57, 0, 0),
    -- MERCHANDISER（跟单）：查看跟进、本人待办维护与提醒查看
    (126, 4, 48, 0, 0),
    (127, 4, 49, 0, 0),
    (128, 4, 53, 0, 0),
    (129, 4, 54, 0, 0),
    (130, 4, 55, 0, 0),
    (131, 4, 57, 0, 0);
