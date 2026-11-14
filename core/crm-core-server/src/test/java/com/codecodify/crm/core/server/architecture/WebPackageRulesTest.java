package com.codecodify.crm.core.server.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebPackageRulesTest {
    private static final String WEB = "com.codecodify.crm.architecture.fixtures.web";
    // 此处特意导入测试示例类；生产架构检查仍使用排除测试代码的类集合。
    private static final JavaClasses FIXTURES = new ClassFileImporter().importPackages(WEB);

    @Test
    void acceptsMultipleControllersNestedRolePackagesAndNestedModels() {
        assertThat(FIXTURES.stream().map(type -> type.getPackageName())).contains(
                WEB, WEB + ".controller.admin", WEB + ".request.importing",
                WEB + ".response.exporting", WEB + ".binding.json");
        WebPackageRules.checkLayout(FIXTURES, WEB);
        WebPackageRules.checkModels(FIXTURES, WEB, "fixture.application.dto", Set.of());
        WebPackageRules.checkBinding(FIXTURES, WEB, "fixture.application.dto");
    }

    @Test
    void missingWebRootFailsInsteadOfSilentlySkippingThePolicy() {
        assertThatThrownBy(() -> WebPackageRules.checkLayout(FIXTURES, WEB + ".missing"))
                .isInstanceOf(AssertionError.class).hasMessageContaining("missing");
    }
}
