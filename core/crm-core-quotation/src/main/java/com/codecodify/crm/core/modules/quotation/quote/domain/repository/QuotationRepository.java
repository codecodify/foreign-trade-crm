package com.codecodify.crm.core.modules.quotation.quote.domain.repository;

import com.codecodify.crm.core.modules.quotation.quote.domain.model.Quotation;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationItems;

import java.time.Instant;
import java.util.Optional;

/**
 * 外贸报价单与形式发票（{@link Quotation}）领域仓储接口。
 */
public interface QuotationRepository {

    /** 按主键加行锁（{@code SELECT ... FOR UPDATE}）加载未删除的报价单聚合。 */
    Optional<Quotation> lockById(long id);

    /** 插入新报价单并返回生成的雪花主键 ID。 */
    long create(Quotation quotation, long operator, Instant now);

    /** 按报价单聚合登记的变更集更新持久化行。 */
    boolean update(Quotation quotation, long operator, Instant now);

    /** 整组替换指定报价单名下的产品明细。 */
    void replaceItems(long quotationId, QuotationItems items, long operator, Instant now);

    /** 判断指定报价单编号在未删除记录中是否已存在。 */
    boolean existsByQuoteNo(String quoteNo, Long excludeId);

    /** 客户转移事务内级联移交该客户名下原负责人的报价单。 */
    int transferQuotationsByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now);

    /** 重复客户合并事务内将被合并源客户名下的报价单归并到保留主客户名下。 */
    int rebindCustomerQuotations(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now);

    /** 逻辑删除指定草稿报价单及其产品明细。 */
    boolean delete(long id, long operator, Instant now);
}
