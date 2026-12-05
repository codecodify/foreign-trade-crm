package com.codecodify.crm.core.modules.inquiry.inbox.application.port;

import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryPageQuery;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryPageView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryFirstReplyView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryStatisticsView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryView;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 外贸询盘只读查询端口。
 */
public interface InquiryQueryPort {

    /** 按主键查询单条未删除询盘视图。 */
    Optional<InquiryView> getInquiry(long id);

    /** 分页查询已归属询盘列表（受部门数据权限拦截器约束）。 */
    InquiryPageView getInquiryPage(InquiryPageQuery query);

    /** 分页查询公共待领抢单池（{@code status = 2 AND owner_user_id IS NULL}）询盘列表。 */
    InquiryPageView getPendingPoolPage(InquiryPageQuery query);

    /** 统计指定负责人名下距离首次回复 SLA 截止时间已超时或处于预警窗口内的未回复询盘数量。 */
    long countSlaWarningInquiries(long ownerUserId, Instant warningThresholdTime);

    /** 分页查询指定负责人名下距离首次回复 SLA 截止时间已超时或处于预警窗口内的未回复询盘列表。 */
    InquiryPageView getSlaWarningInquiryPage(long ownerUserId, Instant warningThresholdTime, int pageNo, int pageSize);

    /** 加锁查询指定客户名下是否仍存在未删除的询盘（供删除客户前的关联检查使用）。 */
    boolean existsActiveByCustomerIdForUpdate(long customerId);

    /** 加锁查询指定产品是否仍被未删除的询盘引用（供删除产品前的关联检查使用）。 */
    boolean existsActiveByProductIdForUpdate(long productId);

    /** 加锁查询指定线索是否仍被未删除的询盘引用（供删除线索前的关联检查使用）。 */
    boolean existsActiveByLeadIdForUpdate(long leadId);

    /** 汇总指定时间区间 [startTime, endTime) 内新建的询盘（供看板统计，受数据权限拦截器按当前用户范围过滤）。 */
    InquiryStatisticsView getStatistics(Instant startTime, Instant endTime);

    /**
     * 查询指定时间区间内已登记首次回复的询盘的负责人、创建时刻与首次回复时刻，
     * 供按各负责人的工作作息计算工作时间内的首响时长（受数据权限拦截器按当前用户范围过滤）。
     */
    List<InquiryFirstReplyView> listFirstReplies(Instant startTime, Instant endTime);
}
