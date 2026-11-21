package com.codecodify.crm.core.modules.system.datapermission.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 后台受限系统执行上下文测试：作用域限定、嵌套弹出与异常自动清理。 */
class SystemExecutionContextTest {

    @Test
    void supportsScopedBypassNestedNarrowingAndCleanup() {
        assertThat(SystemExecutionContext.isBypassAllowedFor("customer")).isFalse();

        String result = SystemExecutionContext.callWithBypass(Set.of("customer", "order"), () -> {
            assertThat(SystemExecutionContext.isBypassAllowedFor("customer")).isTrue();
            assertThat(SystemExecutionContext.isBypassAllowedFor("lead")).isFalse();

            SystemExecutionContext.runWithBypass(Set.of("order"), () -> {
                assertThat(SystemExecutionContext.isBypassAllowedFor("order")).isTrue();
                assertThat(SystemExecutionContext.isBypassAllowedFor("customer")).isFalse();
            });

            assertThat(SystemExecutionContext.isBypassAllowedFor("customer")).isTrue();
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(SystemExecutionContext.isBypassAllowedFor("customer")).isFalse();
        assertThat(SystemExecutionContext.isBypassAllowedFor("order")).isFalse();
    }

    @Test
    void cleansUpOnExceptionAndRejectsWildcard() {
        assertThatThrownBy(() -> SystemExecutionContext.runWithBypass(Set.of("*"), () -> {}))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> SystemExecutionContext.runWithBypass(Set.of(), () -> {}))
                .isInstanceOf(InvalidParameterException.class);

        assertThatThrownBy(() -> SystemExecutionContext.runWithBypass(Set.of("customer"), () -> {
            assertThat(SystemExecutionContext.isBypassAllowedFor("customer")).isTrue();
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(SystemExecutionContext.isBypassAllowedFor("customer")).isFalse();
    }
}
