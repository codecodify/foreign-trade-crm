package com.codecodify.crm.core.modules.system.user.adapter.web.binding;

import com.codecodify.crm.core.modules.system.user.adapter.web.request.UserCreateRequest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserHttpTimesTest {
    private final JsonMapper mapper = new JsonMapper();

    @Test
    void createAndUpdateAcceptTheSameWholeSecondFormats() {
        for (String value : new String[]{"09:00", "09:00:01"}) {
            var command = createRequest(value).toCommand();
            var updated = new UserUpdateBinder().bind((ObjectNode) mapper.readTree(
                    "{\"id\":1,\"workStartTime\":\"" + value + "\",\"workEndTime\":\"18:00\"}"));
            assertThat(command.workStartTime()).isEqualTo(LocalTime.parse(value));
            assertThat(updated.workStartTime().value()).isEqualTo(command.workStartTime());
        }
    }

    @Test
    void createAndUpdateRejectFractionsWhitespaceAndNonCanonicalTimes() {
        for (String value : new String[]{"09:00:00.100", "09:00:00.000", "09:00:00.000000001",
                "", " ", " 09:00", "09:00 ", "9:00", "24:00", "09:00Z"}) {
            assertThatThrownBy(() -> createRequest(value).toCommand())
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("workStartTime");
            assertThatThrownBy(() -> new UserUpdateBinder().bind((ObjectNode) mapper.readTree(
                    "{\"id\":1,\"workStartTime\":\"" + value + "\",\"workEndTime\":\"18:00\"}")))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("workStartTime");
        }
    }

    @Test
    void missingAndExplicitNullStillSupportFollowingGlobalWorkTime() {
        assertThat(createRequest(null).toCommand().workStartTime()).isNull();
        var binder = new UserUpdateBinder();
        assertThat(binder.bind((ObjectNode) mapper.readTree("{\"id\":1}")).workStartTime().supplied()).isFalse();
        var cleared = binder.bind((ObjectNode) mapper.readTree(
                "{\"id\":1,\"workStartTime\":null,\"workEndTime\":null}"));
        assertThat(cleared.workStartTime().supplied()).isTrue();
        assertThat(cleared.workStartTime().value()).isNull();
    }

    private static UserCreateRequest createRequest(String start) {
        return new UserCreateRequest("review", null, "员工", null, null, null,
                start, start == null ? null : "18:00", null, null);
    }
}
