package com.codecodify.crm.core.modules.system.support.web.binding;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.lang.reflect.Modifier;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** 回归检查：保持参数绑定辅助类的最小可见范围，防止后续改动意外放大公开面。 */
class BindingVisibilityTest {
    private static final int ACCESS = Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE;

    @Test
    void onlyTextParsingAndFormattingArePublicIdEntrypoints() {
        assertThat(Modifier.isPublic(HttpIds.class.getModifiers())).isTrue();
        assertThat(Modifier.isFinal(HttpIds.class.getModifiers())).isTrue();
        assertThat(Arrays.stream(HttpIds.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .map(java.lang.reflect.Method::getName))
                .containsExactlyInAnyOrder("parseText", "parsePositive", "format");
    }

    @Test
    void jsonAndIntegerParsingRemainPackagePrivate() throws NoSuchMethodException {
        assertThat(HttpIds.class.getDeclaredMethod("parse", JsonNode.class, String.class)
                .getModifiers() & ACCESS).isZero();
        assertThat(HttpIntegers.class.getModifiers() & ACCESS).isZero();
        assertThat(HttpIntegers.class.getDeclaredMethod("parse", JsonNode.class, String.class)
                .getModifiers() & ACCESS).isZero();
    }
}
