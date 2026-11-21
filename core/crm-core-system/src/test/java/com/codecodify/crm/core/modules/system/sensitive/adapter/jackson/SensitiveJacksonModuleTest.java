package com.codecodify.crm.core.modules.system.sensitive.adapter.jackson;

import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.api.sensitive.Sensitive;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import com.codecodify.crm.core.modules.system.sensitive.adapter.api.SensitiveFormatterImpl;
import com.codecodify.crm.core.modules.system.sensitive.application.MaskingContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Jackson 3 脱敏模块测试：验证 record 组件、普通字段、Getter 及嵌套集合序列化。 */
class SensitiveJacksonModuleTest {

    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final JsonMapper mapper = JsonMapper.builder()
            .addModule(new SensitiveJacksonModule(new SensitiveFormatterImpl(permissionChecker)))
            .build();

    @AfterEach
    void tearDown() {
        MaskingContextHolder.clear();
    }

    @Test
    void masksRecordPojoGetterAndNestedListAccordingToContextAndPermission() {
        when(permissionChecker.hasPermission("crm:contact:plain-mobile")).thenReturn(true);
        when(permissionChecker.hasPermission("crm:contact:plain")).thenReturn(false);

        var payload = new NestedWrapper(
                new RecordDto("13812345678", "contact@abc.com"),
                List.of(new FieldPojo("13900001111"), new FieldPojo(null)),
                new GetterBean("+86 13699998888"));

        // 未设置输出模式时默认 ALWAYS_MASKED
        JsonNode defaultTree = mapper.readTree(mapper.writeValueAsString(payload));
        assertThat(defaultTree.get("primary").get("mobile").asString()).isEqualTo("138****5678");
        assertThat(defaultTree.get("primary").get("email").asString()).isEqualTo("c***@abc.com");
        assertThat(defaultTree.get("items").get(0).get("mobile").asString()).isEqualTo("139****1111");
        assertThat(defaultTree.get("items").get(1).get("mobile").isNull()).isTrue();
        assertThat(defaultTree.get("getterBean").get("whatsapp").asString()).isEqualTo("+86 136****8888");

        // 详情模式仅对拥有对应字段权限的字段放行明文
        MaskingContextHolder.setMode(MaskingMode.BY_PERMISSION);
        JsonNode detailTree = mapper.readTree(mapper.writeValueAsString(payload));
        assertThat(detailTree.get("primary").get("mobile").asString()).isEqualTo("13812345678");
        assertThat(detailTree.get("primary").get("email").asString()).isEqualTo("c***@abc.com");
        assertThat(detailTree.get("items").get(0).get("mobile").asString()).isEqualTo("13900001111");
        assertThat(detailTree.get("getterBean").get("whatsapp").asString()).isEqualTo("+86 136****8888");
    }

    record RecordDto(
            @Sensitive(type = SensitiveType.MOBILE, permission = "crm:contact:plain-mobile") String mobile,
            @Sensitive(type = SensitiveType.EMAIL, permission = "crm:contact:plain") String email) {
    }

    static final class FieldPojo {
        @Sensitive(type = SensitiveType.MOBILE, permission = "crm:contact:plain-mobile")
        private final String mobile;

        FieldPojo(String mobile) {
            this.mobile = mobile;
        }

        public String getMobile() {
            return mobile;
        }
    }

    static final class GetterBean {
        private final String whatsapp;

        GetterBean(String whatsapp) {
            this.whatsapp = whatsapp;
        }

        @Sensitive(type = SensitiveType.WHATSAPP, permission = "crm:contact:plain")
        public String getWhatsapp() {
            return whatsapp;
        }
    }

    record NestedWrapper(RecordDto primary, List<FieldPojo> items, GetterBean getterBean) {
    }
}
