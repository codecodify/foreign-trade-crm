package com.codecodify.crm.core.modules.customer.dedup.application.port;

import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistPageQuery;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistPageView;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistView;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 客户建档黑名单只读查询端口。
 */
public interface CustomerBlacklistPort {

    /** 按主键查询单个未删除黑名单条目视图。 */
    Optional<BlacklistView> getBlacklist(long id);

    /** 分页查询建档黑名单列表。 */
    BlacklistPageView getBlacklistPage(BlacklistPageQuery query);

    /**
     * 查询启用中（status = 0）且命中任一给定邮箱、企业域名或规范化公司名的黑名单条目。
     */
    List<BlacklistView> findEnabledMatches(
            String normalizedEmail,
            Collection<String> enterpriseDomains,
            String normalizedCompanyName);
}
