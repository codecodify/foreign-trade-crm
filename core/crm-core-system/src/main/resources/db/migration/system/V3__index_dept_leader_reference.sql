-- 用户删除的负责人引用检查按 leader_user_id 定位，避免未命中时扫描并锁住全部部门。
-- 保持 V1/V2 内容；等值前缀同时覆盖有效标记及按 id 的有界当前读。
CREATE INDEX idx_sys_dept_leader_active ON sys_dept (leader_user_id, deleted_millis, id);
