package com.codecodify.crm.core.modules.system.dept.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeptStatusTest {

    @Test
    void keepsExistingStatusCodes() {
        assertThat(DeptStatus.fromCode(0)).isEqualTo(DeptStatus.ENABLED);
        assertThat(DeptStatus.fromCode(1)).isEqualTo(DeptStatus.DISABLED);
        assertThat(DeptStatus.ENABLED.code()).isZero();
        assertThat(DeptStatus.DISABLED.code()).isEqualTo(1);
    }

    @Test
    void rejectsNullAndUnknownCodes() {
        for (Integer value : new Integer[]{null, -1, 2, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertThatThrownBy(() -> DeptStatus.fromCode(value))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("status 只允许 0 或 1");
        }
    }
}
