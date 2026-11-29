package com.codecodify.crm.core.modules.activity.api;

import java.time.Instant;

/**
 * 销售跟进记录的跨模块挂载业务对象处理器扩展接口：
 * 下游业务模块（如线索 lead、商机 opportunity）按需实现并注册为 Spring Bean，
 * 当在跟进模块对对应 bizType 新增跟进记录时，同事务回调校验目标可写性并推进业务对象跟进状态与时间。
 */
public interface FollowUpBizTargetHandler {

    /** 标识本处理器负责的跟进挂载业务类型，如 "lead"。 */
    String bizType();

    /**
     * 在写跟进事务内校验目标业务记录存在、处于允许写跟进的状态且当前用户具备写权限，
     * 并推进目标业务对象的跟进状态（如线索从“未跟进”进入“跟进中”）与最近/下次联系时间。
     *
     * @param bizId           挂载业务记录 ID
     * @param followUpTime    本次跟进时刻
     * @param nextContactTime 下次联系时刻（可为 null）
     * @return 目标业务记录名称（用于自动生成下次跟进任务标题，可为 null）
     */
    String validateAndRecordFollowUp(long bizId, Instant followUpTime, Instant nextContactTime);

    /**
     * 在新建待办任务写事务内对挂载目标业务记录（如线索、商机）加排他锁，并校验其存在且当前用户具备写权限。
     *
     * @param bizId 挂载业务记录 ID
     */
    default void lockAndValidateTargetWritable(long bizId) {
        throw new UnsupportedOperationException("lockAndValidateTargetWritable 未实现");
    }
}
