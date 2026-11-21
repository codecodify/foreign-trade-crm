package com.codecodify.crm.core.modules.customer.api;

import com.codecodify.crm.core.modules.customer.api.dto.ContactDto;

import java.util.List;
import java.util.Optional;

/**
 * 跨模块客户联系人查询与归属校验接口。
 * 查询方法仅返回未删除的联系人；返回列表统一为不可变集合。
 */
public interface ContactApi {

    /** 查询单个未删除联系人；不存在或已删除时返回空。 */
    Optional<ContactDto> getContact(long id);

    /**
     * 查询指定客户名下的全部未删除联系人（主联系人优先，按 ID 升序）；
     * 客户不存在或名下无联系人时返回空列表。
     */
    List<ContactDto> getContactsByCustomerId(long customerId);

    /**
     * 校验指定联系人存在、未删除且归属于指定客户。
     *
     * @throws com.codecodify.crm.core.common.error.BusinessException 联系人不存在或不属于指定客户
     */
    void validateContactBelongsToCustomer(long contactId, long customerId);
}
