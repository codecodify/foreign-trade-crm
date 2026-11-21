package com.codecodify.crm.core.modules.customer.profile.adapter.web.request;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 切换主联系人请求；兼容传入 contactId 或 id，以及可选的所属 customerId。
 */
public record ContactSetPrimaryRequest(
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class) Long id,
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class) Long contactId,
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class) Long customerId) {

    public long resolvedContactId() {
        Long resolved = contactId != null ? contactId : id;
        if (resolved == null || resolved <= 0) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
        return resolved;
    }
}
