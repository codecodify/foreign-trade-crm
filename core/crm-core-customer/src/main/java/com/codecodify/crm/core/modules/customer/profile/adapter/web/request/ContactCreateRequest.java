package com.codecodify.crm.core.modules.customer.profile.adapter.web.request;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactCreateCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 新增客户联系人请求。
 */
public record ContactCreateRequest(
        @NotNull @JsonDeserialize(using = StrictCustomerIdDeserializer.class) Long customerId,
        @NotBlank @Size(max = 64) String name,
        @Size(max = 64) String title,
        @Size(max = 128) String email,
        @Size(max = 32) String mobile,
        @Size(max = 32) String whatsapp,
        Boolean primaryContact,
        @Size(max = 500) String remark) {

    public ContactCreateCommand toCommand() {
        if (customerId == null || customerId <= 0) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        return new ContactCreateCommand(
                customerId, name, title, email, mobile, whatsapp, primaryContact, remark);
    }
}
