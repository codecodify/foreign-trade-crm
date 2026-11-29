package com.codecodify.crm.core.modules.lead.lead.application.port;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadPageQuery;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadPageView;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadView;

import java.util.Optional;

/**
 * 外贸线索只读查询端口。
 */
public interface LeadQueryPort {

    /** 按主键查询单条未删除线索视图。 */
    Optional<LeadView> getLead(long id);

    /** 分页查询线索列表（由 MyBatis-Plus 部门数据权限拦截器自动附加行级过滤条件）。 */
    LeadPageView getLeadPage(LeadPageQuery query);

    /** 加锁查询指定客户名下是否仍存在未删除的线索（供删除客户前的关联检查使用）。 */
    boolean existsActiveByCustomerIdForUpdate(long customerId);
}
