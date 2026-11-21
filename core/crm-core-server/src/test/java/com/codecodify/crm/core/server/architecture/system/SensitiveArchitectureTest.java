package com.codecodify.crm.core.server.architecture.system;

import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.ROOT;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.allowedDependencies;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.productionClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/** 敏感字段脱敏子域的包职责与依赖边界约束（无独立持久化层）。 */
class SensitiveArchitectureTest {

    private static final String SENSITIVE = ROOT + ".modules.system.sensitive";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void sensitiveTypesResideOnlyInApplicationAndAdapterPackages() {
        classes().that().resideInAPackage(SENSITIVE + "..")
                .should().resideInAnyPackage(SENSITIVE + ".application..", SENSITIVE + ".adapter..")
                .check(PRODUCTION);
    }

    @Test
    void sensitiveApplicationDependsOnlyOnPureApiTypes() {
        classes().that().resideInAPackage(SENSITIVE + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".modules.system.api.sensitive", SENSITIVE + ".application"),
                        Set.of())).check(PRODUCTION);
    }

    @Test
    void sensitiveApiAdapterUsesPermissionCheckerAndMasker() {
        classes().that().resideInAPackage(SENSITIVE + ".adapter.api..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", ROOT + ".modules.system.api.role",
                                ROOT + ".modules.system.api.sensitive", SENSITIVE + ".adapter.api",
                                "org.springframework.stereotype", "lombok"),
                        Set.of(SENSITIVE + ".application.SensitiveMasker")))
                .check(PRODUCTION);
    }

    @Test
    void sensitiveJacksonAdapterUsesJackson3AndFormatterOnly() {
        classes().that().resideInAPackage(SENSITIVE + ".adapter.jackson..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".modules.system.api.sensitive", SENSITIVE + ".adapter.jackson",
                                "org.springframework.stereotype", "tools.jackson"),
                        Set.of(SENSITIVE + ".application.MaskingContextHolder")))
                .check(PRODUCTION);
    }
}
