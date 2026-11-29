package com.codecodify.crm.core.modules.quotation.quote.application.port;

import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemView;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationPageQuery;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationPageView;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationView;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 外贸报价单与形式发票（PI）只读查询端口。
 */
public interface QuotationQueryPort {

    /** 按主键查询单条未删除报价单视图。 */
    Optional<QuotationView> getQuotation(long id);

    /** 在当前写事务内对报价单行加排他锁并返回未删除报价单视图（视图直接取自加锁读到的那一行）。 */
    Optional<QuotationView> lockQuotation(long id);

    /** 分页查询报价单列表（受部门数据权限拦截器约束）。 */
    QuotationPageView getQuotationPage(QuotationPageQuery query);

    /** 查询指定报价单名下的全部未删除产品明细。 */
    List<QuotationItemView> listItemsByQuotationId(long quotationId);

    /** 批量查询多个报价单名下的产品明细。 */
    Map<Long, List<QuotationItemView>> findItemsByQuotationIds(Collection<Long> quotationIds);

    /** 统计指定负责人名下处于已批准或已发送且有效期在预警截止日期之前（即将到期或已过期）的报价单数量。 */
    long countExpiringQuotations(long ownerUserId, LocalDate warningThresholdDate);

    /** 分页查询指定负责人名下处于已批准或已发送且有效期在预警截止日期之前的报价单列表。 */
    QuotationPageView getExpiringQuotationPage(
            long ownerUserId,
            LocalDate warningThresholdDate,
            int pageNo,
            int pageSize);

    /** 加锁查询指定客户名下是否仍存在未删除的报价单（供删除客户前的关联检查使用）。 */
    boolean existsActiveByCustomerIdForUpdate(long customerId);

    /** 加锁查询指定商机是否仍被未删除的报价单引用（供删除商机前的关联检查使用）。 */
    boolean existsActiveByOpportunityIdForUpdate(long opportunityId);

    /** 加锁查询指定产品是否仍被未删除的报价单产品明细引用（供删除产品前的关联检查使用）。 */
    boolean existsActiveItemByProductIdForUpdate(long productId);
}
