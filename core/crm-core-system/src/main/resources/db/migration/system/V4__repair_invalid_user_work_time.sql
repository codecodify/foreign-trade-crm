-- 保留旧版异常原值和原更新审计；只修复未逻辑删除用户，不修改 V1-V3。
CREATE TABLE IF NOT EXISTS sys_user_work_time_repair (
    user_id               BIGINT      NOT NULL,
    work_start_time       TIME            NULL,
    work_end_time         TIME            NULL,
    original_updater      BIGINT          NULL,
    original_update_time  DATETIME(3) NOT NULL,
    captured_at           DATETIME(3) NOT NULL,
    repaired_at           DATETIME(3)     NULL,
    PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='V4 用户异常作息修复留存；保留原值供核对，不作为当前班次';

INSERT INTO sys_user_work_time_repair
    (user_id, work_start_time, work_end_time, original_updater, original_update_time, captured_at)
SELECT u.id, u.work_start_time, u.work_end_time, u.updater, u.update_time, UTC_TIMESTAMP(3)
FROM sys_user u
WHERE u.deleted_millis = 0
  AND (
      (u.work_start_time IS NULL AND u.work_end_time IS NOT NULL)
      OR (u.work_start_time IS NOT NULL AND u.work_end_time IS NULL)
      OR u.work_start_time < '00:00:00' OR u.work_start_time >= '24:00:00'
      OR u.work_end_time < '00:00:00' OR u.work_end_time >= '24:00:00'
      OR u.work_start_time >= u.work_end_time
  )
  AND NOT EXISTS (SELECT 1 FROM sys_user_work_time_repair r WHERE r.user_id = u.id);

-- 两张表同语句完成修复标记与用户更新；部分执行后重跑也不覆盖已留存的原值。
-- 原值若已被其他写入修改则跳过，不覆盖更新后的作息。
UPDATE sys_user u
JOIN sys_user_work_time_repair r ON r.user_id = u.id
SET u.work_start_time = NULL, u.work_end_time = NULL,
    u.updater = 0, u.update_time = UTC_TIMESTAMP(3), r.repaired_at = UTC_TIMESTAMP(3)
WHERE u.deleted_millis = 0 AND r.repaired_at IS NULL
  AND (u.work_start_time <=> r.work_start_time)
  AND (u.work_end_time <=> r.work_end_time);
