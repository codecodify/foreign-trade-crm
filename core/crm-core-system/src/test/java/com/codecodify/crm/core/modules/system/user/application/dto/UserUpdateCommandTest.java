package com.codecodify.crm.core.modules.system.user.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 用户更新命令校验测试：字段可空性与工作时间成对规则。 */
class UserUpdateCommandTest {

    @Test
    void rejectsNullChangeHolders() {
        assertThatThrownBy(() -> new UserUpdateCommand(1L, null, FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("nickname");
    }

    @Test
    void rejectsExplicitNullOnRequiredFields() {
        assertThatThrownBy(() -> new UserUpdateCommand(1L, FieldChange.of(null), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("nickname");
    }

    @Test
    void allowsExplicitNullOnNullableFields() {
        var command = new UserUpdateCommand(1L, FieldChange.absent(), FieldChange.of(null),
                FieldChange.of(null), FieldChange.of(null), FieldChange.absent(),
                FieldChange.absent(), FieldChange.of(null));
        assertThat(command.deptId().supplied()).isTrue();
        assertThat(command.deptId().value()).isNull();
        assertThat(command.workStartTime().supplied()).isFalse();
    }

    @Test
    void workTimeMustBeSuppliedAsAPairOrSkipped() {
        assertThatThrownBy(() -> new UserUpdateCommand(1L, FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.of(LocalTime.of(9, 0)),
                FieldChange.absent(), FieldChange.absent()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("成对");
        assertThatThrownBy(() -> new UserUpdateCommand(1L, FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.of(null), FieldChange.absent()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("成对");
        assertThatThrownBy(() -> new UserUpdateCommand(1L, FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.of(LocalTime.of(9, 0)),
                FieldChange.of(null), FieldChange.absent()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("成对");
    }

    @Test
    void workTimePairCanBeClearedOrReplacedTogether() {
        var cleared = new UserUpdateCommand(1L, FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.of(null),
                FieldChange.of(null), FieldChange.absent());
        assertThat(cleared.workStartTime().value()).isNull();
        assertThat(cleared.workEndTime().value()).isNull();
        var replaced = new UserUpdateCommand(1L, FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.of(LocalTime.of(8, 30)),
                FieldChange.of(LocalTime.of(17, 30)), FieldChange.absent());
        assertThat(replaced.workStartTime().value()).isEqualTo(LocalTime.of(8, 30));
    }

    @Test
    void fieldChangeHelpersReuseAbsentSingletonAndApplySuppliedValues() {
        assertThat(FieldChange.absent()).isSameAs(FieldChange.absent());
        assertThat(FieldChange.<String>absent().orElseNull()).isNull();
        assertThat(FieldChange.of("alice").orElseNull()).isEqualTo("alice");
        assertThat(FieldChange.<String>of(null).orElseNull()).isNull();

        var seen = new java.util.ArrayList<String>();
        FieldChange.<String>absent().ifSupplied(seen::add);
        FieldChange.of((String) null).ifSupplied(seen::add);
        FieldChange.of("alice").ifSupplied(seen::add);
        assertThat(seen).containsExactly(null, "alice");
    }
}
