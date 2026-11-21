package com.codecodify.crm.core.modules.customer.profile.adapter.web.request;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCreateCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.time.Instant;

/**
 * 新建私海客户请求（可同时附带首位主联系人）。
 */
public record CustomerCreateRequest(
        @NotBlank @Size(max = 128) String name,
        @Size(max = 255) String website,
        @Size(max = 16) String countryCode,
        String level,
        String stage,
        @Size(max = 64) String source,
        @Size(max = 500) String tags,
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class) Long ownerUserId,
        Instant contactNextTime,
        @Size(max = 1000) String remark,
        @Valid PrimaryContact primaryContact,
        @Valid PrimaryContact initialContact) {

    public CustomerCreateCommand toCommand() {
        PrimaryContact contact = primaryContact != null ? primaryContact : initialContact;
        CustomerCreateCommand.InitialContact initial = contact == null
                ? null
                : new CustomerCreateCommand.InitialContact(
                        contact.name(),
                        contact.title(),
                        contact.email(),
                        contact.mobile(),
                        contact.whatsapp(),
                        contact.remark());
        return new CustomerCreateCommand(
                name, website, countryCode, level, stage, source, tags,
                ownerUserId, contactNextTime, remark, initial);
    }

    /** 建档随附的首位主联系人请求参数。 */
    public record PrimaryContact(
            @NotBlank @Size(max = 64) String name,
            @Size(max = 64) String title,
            @Size(max = 128) String email,
            @Size(max = 32) String mobile,
            @Size(max = 32) String whatsapp,
            @Size(max = 500) String remark) {
    }
}
