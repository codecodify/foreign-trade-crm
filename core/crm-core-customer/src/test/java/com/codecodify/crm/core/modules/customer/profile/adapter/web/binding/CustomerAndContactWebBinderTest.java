package com.codecodify.crm.core.modules.customer.profile.adapter.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactUpdateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerUpdateCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerJsonObjectPatchReader;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 客户与联系人局部更新 JSON 绑定器测试，验证未传、显式 null 与设值区分。
 */
class CustomerAndContactWebBinderTest {

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final CustomerUpdateBinder customerBinder = new CustomerUpdateBinder();
    private final ContactUpdateBinder contactBinder = new ContactUpdateBinder();

    @Test
    void customerUpdateBinderDistinguishesAbsentNullAndSuppliedFields() throws Exception {
        String json = """
                {
                  "id": "9007199254740993",
                  "name": "Acme Tools",
                  "website": null,
                  "level": "A",
                  "contactNextTime": "2026-12-01T10:00:00Z"
                }
                """;
        CustomerUpdateCommand cmd = customerBinder.bind(
                CustomerJsonObjectPatchReader.requireObjectBody(mapper.readTree(json)));

        assertThat(cmd.id()).isEqualTo(9007199254740993L);
        assertThat(cmd.name().supplied()).isTrue();
        assertThat(cmd.name().value()).isEqualTo("Acme Tools");
        assertThat(cmd.website().supplied()).isTrue();
        assertThat(cmd.website().value()).isNull();
        assertThat(cmd.countryCode().supplied()).isFalse();
        assertThat(cmd.level().value()).isEqualTo("A");
        assertThat(cmd.contactNextTime().value()).isEqualTo(Instant.parse("2026-12-01T10:00:00Z"));
    }

    @Test
    void customerUpdateBinderRejectsNullRequiredNameOrLevel() {
        assertThatThrownBy(() -> customerBinder.bind(
                CustomerJsonObjectPatchReader.requireObjectBody(mapper.readTree("{\"id\":1,\"name\":null}"))))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> customerBinder.bind(
                CustomerJsonObjectPatchReader.requireObjectBody(mapper.readTree("{\"id\":1,\"level\":null}"))))
                .isInstanceOf(InvalidParameterException.class);
    }

    @Test
    void contactUpdateBinderDistinguishesAbsentNullAndSuppliedFields() throws Exception {
        String json = """
                {
                  "id": 2001,
                  "title": null,
                  "email": "new@acme.de"
                }
                """;
        ContactUpdateCommand cmd = contactBinder.bind(
                CustomerJsonObjectPatchReader.requireObjectBody(mapper.readTree(json)));

        assertThat(cmd.id()).isEqualTo(2001L);
        assertThat(cmd.name().supplied()).isFalse();
        assertThat(cmd.title().supplied()).isTrue();
        assertThat(cmd.title().value()).isNull();
        assertThat(cmd.email().value()).isEqualTo("new@acme.de");
        assertThat(cmd.mobile().supplied()).isFalse();
    }
}
