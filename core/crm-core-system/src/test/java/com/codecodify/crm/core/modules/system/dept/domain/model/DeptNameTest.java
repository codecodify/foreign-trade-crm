package com.codecodify.crm.core.modules.system.dept.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeptNameTest {

    @Test
    void rejectsNullBlankAndOverlongNames() {
        for (String name : new String[]{null, "", " \t\n", "x".repeat(65)}) {
            assertThatThrownBy(() -> new DeptName(name)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void acceptsTheFullExistingNameLength() {
        assertThat(new DeptName("部".repeat(64)).value()).hasSize(64);
    }

    @Test
    void preservesValidInputWithoutImplicitTrimming() {
        assertThat(new DeptName(" 销售部 ").value()).isEqualTo(" 销售部 ");
    }
}
