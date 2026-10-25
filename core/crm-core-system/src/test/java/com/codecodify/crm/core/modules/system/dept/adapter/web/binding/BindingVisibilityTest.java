package com.codecodify.crm.core.modules.system.dept.adapter.web.binding;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.lang.reflect.Modifier;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** 将最小跨包入口作为持续回归契约，防止以后为移动文件扩大公开面。 */
class BindingVisibilityTest {
    private static final int ACCESS = Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE;

    @Test
    void onlyTextParsingAndFormattingArePublicIdEntrypoints() {
        assertThat(Modifier.isPublic(DeptHttpIds.class.getModifiers())).isTrue();
        assertThat(Modifier.isFinal(DeptHttpIds.class.getModifiers())).isTrue();
        assertThat(Arrays.stream(DeptHttpIds.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .map(java.lang.reflect.Method::getName))
                .containsExactlyInAnyOrder("parseText", "format");
    }

    @Test
    void jsonAndIntegerParsingRemainPackagePrivate() throws NoSuchMethodException {
        assertThat(DeptHttpIds.class.getDeclaredMethod("parse", JsonNode.class, String.class)
                .getModifiers() & ACCESS).isZero();
        assertThat(DeptHttpIntegers.class.getModifiers() & ACCESS).isZero();
        assertThat(DeptHttpIntegers.class.getDeclaredMethod("parse", JsonNode.class, String.class)
                .getModifiers() & ACCESS).isZero();
    }
}
