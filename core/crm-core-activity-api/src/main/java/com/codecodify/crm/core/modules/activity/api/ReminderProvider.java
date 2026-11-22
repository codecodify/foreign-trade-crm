package com.codecodify.crm.core.modules.activity.api;

import com.codecodify.crm.core.modules.activity.api.dto.ReminderPageDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderType;

/**
 * 跨模块提醒中心提供者扩展接口：
 * 各业务模块（如 Activity、Inquiry、Opportunity、Quotation、Receipt）按需注册实现，
 * 由 Activity 提醒中心统一汇总角标数量与分页明细。
 */
public interface ReminderProvider {

    /** 本提供者负责的提醒类型（每种 ReminderType 在运行期最多注册一个提供者）。 */
    ReminderType reminderType();

    /** 统计当前登录用户在该提醒类型下的待处理条数。 */
    long countReminders(long currentUserId);

    /** 分页查询当前登录用户在该提醒类型下的提醒明细条目。 */
    ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize);
}
