package com.codecodify.crm.core.modules.system.user.adapter.web.binding;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.modules.system.user.application.dto.UserUpdateCommand;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 用户局部更新参数绑定测试（未传 / 显式 null / 新值与时刻格式解析）。 */
class UserUpdateBinderTest {

    private final UserUpdateBinder binder = new UserUpdateBinder();
    private final JsonMapper mapper = new JsonMapper();

    private UserUpdateCommand bind(String json) {
        return binder.bind((tools.jackson.databind.node.ObjectNode) mapper.readTree(json));
    }

    @Test
    void missingFieldsStayAbsent() {
        UserUpdateCommand command = bind("{\"id\":105}");
        assertThat(command.id()).isEqualTo(105L);
        assertThat(command.nickname().supplied()).isFalse();
        assertThat(command.deptId().supplied()).isFalse();
        assertThat(command.workStartTime().supplied()).isFalse();
        assertThat(command.remark().supplied()).isFalse();
    }

    @Test
    void explicitNullClearsNullableFields() {
        UserUpdateCommand command = bind("{\"id\":105,\"deptId\":null,\"email\":null,\"remark\":null}");
        assertThat(command.deptId()).isEqualTo(FieldChange.of(null));
        assertThat(command.email()).isEqualTo(FieldChange.of(null));
        assertThat(command.remark()).isEqualTo(FieldChange.of(null));
    }

    @Test
    void bindsValuesWithStrictIdAndTimeRules() {
        UserUpdateCommand command = bind("""
                {"id":"105","nickname":"新名字","deptId":"100","mobile":"13800001111",
                 "workStartTime":"08:30","workEndTime":"17:30:00"}
                """);
        assertThat(command.id()).isEqualTo(105L);
        assertThat(command.deptId()).isEqualTo(FieldChange.of(100L));
        assertThat(command.nickname().value()).isEqualTo("新名字");
        assertThat(command.workStartTime().value()).isEqualTo(LocalTime.of(8, 30));
        assertThat(command.workEndTime().value()).isEqualTo(LocalTime.of(17, 30));
    }

    @Test
    void rejectsInvalidIdsAndTimes() {
        assertThatThrownBy(() -> bind("{\"id\":-1}")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> bind("{\"id\":105,\"deptId\":\"01\"}"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> bind("{\"id\":105,\"workStartTime\":\"9点\"}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("workStartTime");
        assertThatThrownBy(() -> bind("{\"id\":null}")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> bind("{}")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void halfWorkTimePairIsRejectedByCommandContract() {
        assertThatThrownBy(() -> bind("{\"id\":105,\"workStartTime\":\"08:30\"}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("成对");
    }

    @Test
    void nonTextualEmailIsRejected() {
        assertThatThrownBy(() -> bind("{\"id\":105,\"email\":123}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("email");
    }
}
