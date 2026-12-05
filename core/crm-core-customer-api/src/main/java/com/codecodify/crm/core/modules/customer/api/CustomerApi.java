package com.codecodify.crm.core.modules.customer.api;

import com.codecodify.crm.core.modules.customer.api.dto.CustomerCreateFromLeadDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupCheckQuery;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupMatchDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerPoolStatisticsDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerStatisticsDto;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 跨模块客户查询与状态回写接口。
 * 查询方法仅返回未删除的客户档案；返回列表统一为不可变集合。
 */
public interface CustomerApi {

    /** 查询单个未删除客户；不存在或已删除时返回空。 */
    Optional<CustomerDto> getCustomer(long id);

    /**
     * 批量查询未删除客户；入参为 null 或空集合时返回空列表，不存在或已删除的记录会被跳过。
     */
    List<CustomerDto> getCustomers(Collection<Long> ids);

    /**
     * 校验指定客户存在且未删除。
     *
     * @throws com.codecodify.crm.core.common.error.BusinessException 客户不存在或已删除
     */
    void validateCustomerExists(long id);

    /**
     * 将客户标记为已成交（首次订单审批通过或首笔回款确认时调用）；
     * 若客户当前等级低于 B（即 C、D、E），同事务自动升级为 B。
     *
     * @throws com.codecodify.crm.core.common.error.BusinessException 客户不存在或已删除
     */
    void markCustomerDealt(long customerId);

    /**
     * 记录客户跟进时刻与下次联系时刻（供跟进或邮件模块回写）。
     *
     * @param customerId      客户 ID
     * @param followUpTime    本次跟进时刻（必填）
     * @param nextContactTime 下次联系时刻（可为 null，为 null 时不覆盖原下次联系时刻）
     */
    void recordCustomerFollowUp(long customerId, Instant followUpTime, Instant nextContactTime);

    /**
     * 记录客户跟进时刻，保持原下次联系时刻不变。
     */
    default void recordCustomerFollowUp(long customerId, Instant followUpTime) {
        recordCustomerFollowUp(customerId, followUpTime, null);
    }

    /**
     * 批量自动回收超期未跟进或未成交的私海客户进入公海。
     *
     * @param batchSize 单批最大处理条数（须大于 0）
     * @return 本批实际回收进入公海的客户数量
     */
    int recycleExpiredCustomers(int batchSize);

    /**
     * 执行多字段查重（公司名、域名、邮箱、企业邮箱域名、电话、WhatsApp），返回精确与模糊命中摘要列表。
     *
     * @param query 查重条件
     * @return 命中的脱敏客户摘要列表（不可变集合）
     */
    default List<CustomerDupMatchDto> checkDuplicates(CustomerDupCheckQuery query) {
        return List.of();
    }

    /**
     * 查询指定负责人名下全部未删除的私海客户（供提醒中心计算今日待联系与分配后从未跟进客户）。
     */
    default List<CustomerDto> listOwnedCustomersForReminder(long ownerUserId) {
        return List.of();
    }

    /**
     * 查询当前登录用户数据权限范围内即将自动回收进公海的预警私海客户列表（供提醒中心汇总展示）。
     */
    default List<CustomerDto> listExpiringPoolCustomersForReminder() {
        return List.of();
    }

    /**
     * 由线索转化创建私海客户及可选主联系人（同事务校验黑名单、精确查重、私海库容上限，并登记归属流水与团队负责人）。
     *
     * @param command 客户与主联系人创建参数
     * @return 新建客户 ID
     */
    default long createCustomerFromLead(CustomerCreateFromLeadDto command) {
        throw new UnsupportedOperationException("createCustomerFromLead 未实现");
    }

    /**
     * 在当前写事务内对客户行加排他锁并返回未删除的客户；不存在或已删除时返回空。
     * <p>下游模块写入关联该客户的记录（跟进、待办、商机、报价单等）之前调用：先锁客户行、再写子记录，
     * 使其与客户删除、合并、转移串行执行，避免客户刚被删除又写入一条指向它的记录。
     * 返回的是加锁读到的那一行的数据，调用方自行判断是否在私海等业务条件。
     * 必须在调用方的写事务内调用，事务结束前锁一直持有；加锁顺序约定为客户在前、商机次之、产品最后。
     */
    default Optional<CustomerDto> lockCustomer(long id) {
        throw new UnsupportedOperationException("lockCustomer 未实现");
    }

    /**
     * 供看板统计：汇总指定时间区间 [startTime, endTime) 内新建的客户数、期末客户等级分布，以及按负责人的新增客户数排行。
     * 结果只包含当前登录用户在 {@code customer:customer:query} 数据范围内的客户；
     * 当前用户不具备该功能权限时，查询会被数据权限拦截器拒绝。
     *
     * @param startTime    区间开始（含）
     * @param endTime      区间结束（不含），必须晚于 startTime；等级分布统计到该时刻
     * @param rankingLimit 排行最大条数（1..100）
     */
    default CustomerStatisticsDto getStatistics(Instant startTime, Instant endTime, int rankingLimit) {
        throw new UnsupportedOperationException("getStatistics 未实现");
    }

    /**
     * 供看板统计：指定时间区间 [startTime, endTime) 内的公海周转——回收数（手动退回 + 超时自动回收）、领取数，
     * 以及期内被领取且当前已成交的客户数。回收按流水的变更前负责人、领取按领取人，
     * 只统计当前登录用户在 {@code customer:customer:query} 数据范围内用户的数据；
     * 当前用户不具备该功能权限时抛出访问拒绝。
     *
     * @param startTime 区间开始（含）
     * @param endTime   区间结束（不含），必须晚于 startTime
     */
    default CustomerPoolStatisticsDto getPoolStatistics(Instant startTime, Instant endTime) {
        throw new UnsupportedOperationException("getPoolStatistics 未实现");
    }
}
