package com.codecodify.crm.core.modules.customer.pool.domain.repository;

import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;

import java.time.Instant;

/**
 * 公海与额度规则配置写仓储接口。
 */
public interface CustomerPoolConfigRepository {

    /** 加行锁读取单行公海规则策略（若库内尚未初始化则回退默认策略）。 */
    CustomerPoolPolicy lockPolicy();

    /** 更新单行公海规则策略。 */
    boolean savePolicy(CustomerPoolPolicy policy, long operator, Instant now);
}
