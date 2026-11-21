package com.codecodify.crm.core.modules.customer.profile.adapter.web.response;

import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.system.api.sensitive.Sensitive;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;

import java.time.Instant;

/**
 * 客户联系人响应 DTO。
 * email、mobile、whatsapp 标注 {@link Sensitive}，列表接口强制打码，详情接口按 customer:contact:plain 权限输出。
 */
public record ContactResponse(
        String id,
        String customerId,
        String name,
        String title,
        @Sensitive(type = SensitiveType.EMAIL, permission = "customer:contact:plain")
        String email,
        @Sensitive(type = SensitiveType.MOBILE, permission = "customer:contact:plain")
        String mobile,
        @Sensitive(type = SensitiveType.WHATSAPP, permission = "customer:contact:plain")
        String whatsapp,
        boolean primaryContact,
        String remark,
        Instant createTime) {

    public static ContactResponse from(ContactView view) {
        if (view == null) {
            return null;
        }
        return new ContactResponse(
                Long.toString(view.id()),
                Long.toString(view.customerId()),
                view.name(),
                view.title(),
                view.email(),
                view.mobile(),
                view.whatsapp(),
                view.primaryContact(),
                view.remark(),
                view.createTime());
    }
}
