package com.codecodify.crm.core.modules.customer.profile.application.port;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 客户只读查询端口。
 */
public interface CustomerQueryPort {

    /** 按主键查询单个未删除客户原始视图（供应用层执行读写权限判断与跨模块查询）。 */
    Optional<CustomerView> getCustomer(long id);

    /** 批量按主键查询未删除客户视图。 */
    List<CustomerView> getCustomers(Collection<Long> ids);

    /** 分页查询私海客户（受数据权限拦截器与场景条件过滤）。 */
    CustomerPageView getCustomerPage(CustomerPageQuery query, Long currentUserId);

    /** 查询用于导出的私海客户列表（受数据权限拦截器与场景条件过滤，限制最大导出条数）。 */
    List<CustomerView> listCustomersForExport(CustomerPageQuery query, Long currentUserId, int maxRows);
}
