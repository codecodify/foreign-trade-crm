package com.codecodify.crm.core.server;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.assertj.core.api.Assertions.assertThat;

class ModuleArchitectureTest {

    private static final String ROOT = "com.codecodify.crm.core";
    private static final JavaClasses PRODUCTION = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);
    private static final Map<String, Set<String>> ALLOWED_DEPENDENCIES = Map.of(
            "common", Set.of(),
            "system-api", Set.of("common"),
            "system", Set.of("system-api", "common"),
            "composition", Set.of("system", "system-api", "common"),
            "server", Set.of("composition"));

    @Test
    void productionDependenciesFollowModuleDirection() {
        assertThat(PRODUCTION).isNotEmpty();
        var violations = new ArrayList<String>();
        for (JavaClass origin : PRODUCTION) {
            String source = moduleOf(origin);
            for (var dependency : origin.getDirectDependenciesFromSelf()) {
                JavaClass target = dependency.getTargetClass();
                if (!isInPackage(target, ROOT)) {
                    continue;
                }
                String destination = moduleOf(target);
                if (!source.equals(destination) && !ALLOWED_DEPENDENCIES.get(source).contains(destination)) {
                    violations.add(dependency.getDescription());
                }
            }
        }
        assertThat(violations).as("模块不得反向依赖或绕过公开契约").isEmpty();
    }

    @Test
    void commonAndSystemApiRemainPureJava() {
        // 当前只有包说明；业务类型出现后自动受约束，不为让测试非空而造占位模型。
        classes().that().resideInAPackage(ROOT + ".common..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.system.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.system.api..")
                .allowEmptyShould(true).check(PRODUCTION);
    }

    private static String moduleOf(JavaClass type) {
        if (isInPackage(type, ROOT + ".common")) return "common";
        if (isInPackage(type, ROOT + ".modules.system.api")) return "system-api";
        if (isInPackage(type, ROOT + ".modules.system")) return "system";
        if (isInPackage(type, ROOT + ".composition")) return "composition";
        if (isInPackage(type, ROOT + ".server")) return "server";
        throw new AssertionError("生产类型缺少模块归属：" + type.getName());
    }

    private static boolean isInPackage(JavaClass type, String packageName) {
        return type.getPackageName().equals(packageName) || type.getPackageName().startsWith(packageName + ".");
    }
}
