package com.codecodify.crm.core.modules.activity.followup.domain.repository;

import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUp;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpBizType;

import java.time.Instant;
import java.util.Optional;

/**
 * 跟进记录聚合写仓储接口，仅面向领域模型与基础类型。
 */
public interface FollowUpRepository {

    /** 按主键加行锁读取未删除的跟进记录。 */
    Optional<FollowUp> lockById(long id);

    /** 插入新建跟进记录并返回雪花 ID。 */
    long create(FollowUp followUp, long operator, Instant now);

    /** 按变更字段集更新跟进记录，无有效行时返回 false。 */
    boolean update(FollowUp followUp, long operator, Instant now);

    /** 逻辑删除跟进记录并写入删除审计，无有效行时返回 false。 */
    boolean delete(long id, long operator, Instant now);

    /**
     * 将源业务对象（如线索或被合并客户）名下的全部未删除跟进记录批量迁移并绑定至目标业务对象与客户。
     *
     * @return 实际更新行数
     */
    int migrateByBiz(FollowUpBizType sourceBizType, long sourceBizId,
                     FollowUpBizType targetBizType, long targetBizId,
                     Long targetCustomerId, long operator, Instant now);

    /** 客户合并时将源客户名下所有关联跟进（含商机等挂载在源客户下的跟进）的 customer_id 归并至保留主客户。 */
    int rebindCustomerFollowUps(long sourceCustomerId, long targetCustomerId, long operator, Instant now);

    /** 加锁检查指定客户下是否存在未删除的跟进记录（供删除客户前置保护使用）。 */
    boolean existsActiveByCustomerIdForUpdate(long customerId);

    /** 加锁检查指定业务对象（bizType + bizId）下是否存在未删除的跟进记录（供删除业务单据前置保护使用）。 */
    boolean existsActiveByBizForUpdate(String bizType, long bizId);
}
