package com.codecodify.crm.core.modules.customer.profile.application.port;

import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 客户联系人只读查询端口。
 */
public interface ContactQueryPort {

    /** 按主键查询单个未删除联系人视图。 */
    Optional<ContactView> getContact(long id);

    /** 查询指定客户名下的全部未删除联系人（主联系人优先，按 ID 升序）。 */
    List<ContactView> listByCustomerId(long customerId);

    /** 查询指定客户的主联系人。 */
    Optional<ContactView> findPrimaryByCustomerId(long customerId);

    /** 批量查询多个客户的主联系人映射（key = customerId）。 */
    Map<Long, ContactView> findPrimariesByCustomerIds(Collection<Long> customerIds);
}
