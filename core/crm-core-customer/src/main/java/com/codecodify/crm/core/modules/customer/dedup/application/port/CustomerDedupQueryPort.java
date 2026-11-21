package com.codecodify.crm.core.modules.customer.dedup.application.port;

import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupMatchItem;

import java.util.Collection;
import java.util.List;

/**
 * 全公司客户与联系人跨权限查重只读端口（仅返回客户 ID、名称、负责人/部门 ID 与匹配维度的最小摘要）。
 */
public interface CustomerDedupQueryPort {

    /**
     * 查询精确匹配的客户与联系人摘要（多维度 OR：规范化公司名、企业域名、完整邮箱、规范化电话/WhatsApp）。
     *
     * @param normalizedCompanyName 规范化公司名，可为空
     * @param enterpriseDomains     企业域名集合（公司网址域名 + 非公共邮箱域名），可为空
     * @param normalizedEmail       小写完整邮箱，可为空
     * @param normalizedMobile      规范化电话，可为空
     * @param normalizedWhatsapp    规范化 WhatsApp，可为空
     * @param excludeCustomerId     需排除的客户 ID，可为空
     * @param excludeContactId      需排除的联系人 ID，可为空
     * @param forUpdate             写事务内查重时是否加锁读取最新已提交记录
     */
    List<DedupMatchItem> findExactMatches(
            String normalizedCompanyName,
            Collection<String> enterpriseDomains,
            String normalizedEmail,
            String normalizedMobile,
            String normalizedWhatsapp,
            Long excludeCustomerId,
            Long excludeContactId,
            boolean forUpdate);

    /**
     * 查询公司名核心词包含匹配的模糊相似客户摘要（排除已精确命中的客户 ID）。
     */
    List<DedupMatchItem> findFuzzyCompanyMatches(
            String normalizedCompanyName,
            Collection<Long> excludeCustomerIds);
}
