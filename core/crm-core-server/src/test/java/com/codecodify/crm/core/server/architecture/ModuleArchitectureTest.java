package com.codecodify.crm.core.server.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.*;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.assertj.core.api.Assertions.assertThat;

/** 全局模块方向与公开契约；业务子域规则由各自架构测试维护。 */
class ModuleArchitectureTest {
    private static final JavaClasses PRODUCTION = productionClasses();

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
        // 公开契约及错误码保持纯 Java，不让框架类型进入消费者类路径。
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

}
