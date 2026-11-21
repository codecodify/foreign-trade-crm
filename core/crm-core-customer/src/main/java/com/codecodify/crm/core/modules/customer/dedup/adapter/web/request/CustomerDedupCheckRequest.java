package com.codecodify.crm.core.modules.customer.dedup.adapter.web.request;

import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupCheckQuery;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 建档前主动查重请求；companyName 兼容 name 字段，mobile 兼容 phone 字段。
 */
public record CustomerDedupCheckRequest(
        @Size(max = 128) String companyName,
        @Size(max = 128) String name,
        @Size(max = 255) String website,
        @Size(max = 128) String email,
        @Size(max = 32) String mobile,
        @Size(max = 32) String phone,
        @Size(max = 32) String whatsapp,
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class) Long excludeCustomerId,
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class) Long excludeContactId) {

    public DedupCheckQuery toQuery() {
        String resolvedCompanyName = (companyName != null && !companyName.isBlank()) ? companyName : name;
        String resolvedMobile = (mobile != null && !mobile.isBlank()) ? mobile : phone;
        return new DedupCheckQuery(
                resolvedCompanyName,
                website,
                email,
                resolvedMobile,
                whatsapp,
                excludeCustomerId,
                excludeContactId);
    }
}
