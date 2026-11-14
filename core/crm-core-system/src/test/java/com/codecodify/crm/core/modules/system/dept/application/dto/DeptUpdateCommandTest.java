package com.codecodify.crm.core.modules.system.dept.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeptUpdateCommandTest {

    @Test
    void everyFieldRequiresAnExplicitChangeObject() {
        Map<String, Supplier<DeptUpdateCommand>> invalid = Map.of(
                "name", () -> new DeptUpdateCommand(103L, null, FieldChange.absent(),
                        FieldChange.absent(), FieldChange.absent(), FieldChange.absent()),
                "parentId", () -> new DeptUpdateCommand(103L, FieldChange.absent(), null,
                        FieldChange.absent(), FieldChange.absent(), FieldChange.absent()),
                "leaderUserId", () -> new DeptUpdateCommand(103L, FieldChange.absent(), FieldChange.absent(),
                        null, FieldChange.absent(), FieldChange.absent()),
                "sort", () -> new DeptUpdateCommand(103L, FieldChange.absent(), FieldChange.absent(),
                        FieldChange.absent(), null, FieldChange.absent()),
                "status", () -> new DeptUpdateCommand(103L, FieldChange.absent(), FieldChange.absent(),
                        FieldChange.absent(), FieldChange.absent(), null));

        invalid.forEach((field, constructor) -> assertThatThrownBy(constructor::get)
                .as("%s 缺少 FieldChange", field)
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(field));
    }

    @Test
    void mandatoryFieldsCannotBeExplicitlyCleared() {
        Map<String, Supplier<DeptUpdateCommand>> invalid = Map.of(
                "name", () -> new DeptUpdateCommand(103L, FieldChange.of(null), FieldChange.absent(),
                        FieldChange.absent(), FieldChange.absent(), FieldChange.absent()),
                "parentId", () -> new DeptUpdateCommand(103L, FieldChange.absent(), FieldChange.of(null),
                        FieldChange.absent(), FieldChange.absent(), FieldChange.absent()),
                "sort", () -> new DeptUpdateCommand(103L, FieldChange.absent(), FieldChange.absent(),
                        FieldChange.absent(), FieldChange.of(null), FieldChange.absent()),
                "status", () -> new DeptUpdateCommand(103L, FieldChange.absent(), FieldChange.absent(),
                        FieldChange.absent(), FieldChange.absent(), FieldChange.of(null)));

        invalid.forEach((field, constructor) -> assertThatThrownBy(constructor::get)
                .as("%s 显式 null", field)
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(field));
    }

    @Test
    void omittedFieldsRemainAbsentAndLeaderCanBeCleared() {
        var command = new DeptUpdateCommand(103L, FieldChange.absent(), FieldChange.absent(),
                FieldChange.of(null), FieldChange.absent(), FieldChange.absent());

        assertThat(command.name().supplied()).isFalse();
        assertThat(command.parentId().supplied()).isFalse();
        assertThat(command.sort().supplied()).isFalse();
        assertThat(command.status().supplied()).isFalse();
        assertThat(command.leaderUserId().supplied()).isTrue();
        assertThat(command.leaderUserId().value()).isNull();
    }

    @Test
    void suppliedValuesArePreservedForBusinessValidation() {
        var command = new DeptUpdateCommand(103L, FieldChange.of("销售部"), FieldChange.of(100L),
                FieldChange.of(42L), FieldChange.of(Integer.MIN_VALUE), FieldChange.of(1));

        assertThat(command.id()).isEqualTo(103L);
        assertThat(command.name().value()).isEqualTo("销售部");
        assertThat(command.parentId().value()).isEqualTo(100L);
        assertThat(command.leaderUserId().value()).isEqualTo(42L);
        assertThat(command.sort().value()).isEqualTo(Integer.MIN_VALUE);
        assertThat(command.status().value()).isEqualTo(1);
    }
}
