package com.codecodify.crm.core.modules.system.user.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 用户状态枚举的编码解析。 */
class UserStatusTest {

    @Test
    void resolvesKnownCodes() {
        assertThat(UserStatus.fromCode(0)).isEqualTo(UserStatus.ENABLED);
        assertThat(UserStatus.fromCode(1)).isEqualTo(UserStatus.DISABLED);
        assertThat(UserStatus.ENABLED.code()).isZero();
        assertThat(UserStatus.DISABLED.code()).isEqualTo(1);
    }

    @Test
    void rejectsUnknownOrMissingCodes() {
        assertThatThrownBy(() -> UserStatus.fromCode(2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> UserStatus.fromCode(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
