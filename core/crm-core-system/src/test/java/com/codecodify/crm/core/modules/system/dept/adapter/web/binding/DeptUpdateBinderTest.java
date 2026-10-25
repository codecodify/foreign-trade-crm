package com.codecodify.crm.core.modules.system.dept.adapter.web.binding;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeptUpdateBinderTest {

    private static final JsonNodeFactory FACTORY = JsonNodeFactory.instance;

    @Test
    void missingFieldsAreNotSupplied() {
        ObjectNode body = FACTORY.objectNode();
        body.put("id", 105L);

        DeptUpdateCommand command = new DeptUpdateBinder().bind(body);

        assertThat(command.id()).isEqualTo(105L);
        assertThat(command.name().supplied()).isFalse();
        assertThat(command.parentId().supplied()).isFalse();
        assertThat(command.leaderUserId().supplied()).isFalse();
        assertThat(command.sort().supplied()).isFalse();
        assertThat(command.status().supplied()).isFalse();
    }

    @Test
    void explicitNullClearsNullableFieldOnly() {
        ObjectNode body = FACTORY.objectNode();
        body.put("id", 105L);
        body.putNull("leaderUserId");

        DeptUpdateCommand command = new DeptUpdateBinder().bind(body);

        assertThat(command.leaderUserId().supplied()).isTrue();
        assertThat(command.leaderUserId().value()).isNull();
    }

    @Test
    void explicitNullOnNonNullFieldsIsRejected() {
        for (String field : new String[]{"name", "parentId", "sort", "status"}) {
            ObjectNode body = FACTORY.objectNode();
            body.put("id", 105L);
            body.putNull(field);

            assertThatThrownBy(() -> new DeptUpdateBinder().bind(body))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(field);
        }
    }

    @Test
    void valuesAreBoundWithTypeChecking() {
        ObjectNode body = FACTORY.objectNode();
        body.put("id", 105L);
        body.put("name", "销售一部");
        body.put("parentId", 103L);
        body.put("leaderUserId", 42L);
        body.put("sort", 3);
        body.put("status", 1);

        DeptUpdateCommand command = new DeptUpdateBinder().bind(body);

        assertThat(command.name()).isEqualTo(new FieldChange<>(true, "销售一部"));
        assertThat(command.parentId()).isEqualTo(new FieldChange<>(true, 103L));
        assertThat(command.leaderUserId()).isEqualTo(new FieldChange<>(true, 42L));
        assertThat(command.sort()).isEqualTo(new FieldChange<>(true, 3));
        assertThat(command.status()).isEqualTo(new FieldChange<>(true, 1));
    }

    @Test
    void typeMismatchIsRejected() {
        ObjectNode body = FACTORY.objectNode();
        body.put("id", 105L);
        body.put("name", 123);

        assertThatThrownBy(() -> new DeptUpdateBinder().bind(body))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }

    @Test
    void missingOrNullIdIsRejected() {
        assertThatThrownBy(() -> new DeptUpdateBinder().bind(FACTORY.objectNode()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("id");

        ObjectNode nullId = FACTORY.objectNode();
        nullId.putNull("id");
        assertThatThrownBy(() -> new DeptUpdateBinder().bind(nullId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("id");
    }

    @Test
    void decimalStringIdsKeepAllLongDigits() {
        ObjectNode body = FACTORY.objectNode();
        body.put("id", "9007199254740993");
        body.put("parentId", "9223372036854775807");
        body.put("leaderUserId", "9007199254740995");

        DeptUpdateCommand command = new DeptUpdateBinder().bind(body);

        assertThat(command.id()).isEqualTo(9007199254740993L);
        assertThat(command.parentId().value()).isEqualTo(Long.MAX_VALUE);
        assertThat(command.leaderUserId().value()).isEqualTo(9007199254740995L);
    }

    @Test
    void unsupportedIdTokensAreRejectedWithoutTruncation() {
        var mapper = new JsonMapper();
        for (String field : new String[]{"id", "parentId", "leaderUserId"}) {
            for (String token : new String[]{"\"1.0\"", "\"1e3\"", "\"+1\"", "\" 105\"", "\"105 \"",
                    "\"00105\"", "\"\"", "\"9223372036854775808\"", "9223372036854775808",
                    "1.1", "1e3", "true", "{}", "[]", "-1"}) {
                ObjectNode body = FACTORY.objectNode().put("id", "105");
                body.set(field, mapper.readTree(token));
                assertThatThrownBy(() -> new DeptUpdateBinder().bind(body))
                        .as("%s=%s", field, token).isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining(field);
            }
        }
    }

    @Test
    void sortAndStatusRemainIntegerJsonValues() {
        var mapper = new JsonMapper();
        for (String field : new String[]{"sort", "status"}) {
            for (String token : new String[]{"1.0", "1.1", "\"1\"", "2147483648", "true", "{}"}) {
                ObjectNode body = FACTORY.objectNode().put("id", "105");
                body.set(field, mapper.readTree(token));
                assertThatThrownBy(() -> new DeptUpdateBinder().bind(body))
                        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(field);
            }
        }
    }
}
