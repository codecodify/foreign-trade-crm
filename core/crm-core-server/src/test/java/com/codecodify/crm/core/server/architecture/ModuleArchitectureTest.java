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

/** 全局模块依赖方向与公开 API 包规则；各业务子域的内部规则由对应子域架构测试负责。 */
class ModuleArchitectureTest {
    private static final JavaClasses PRODUCTION = productionClasses();

    private static final Map<String, Set<String>> ALLOWED_DEPENDENCIES = Map.ofEntries(
            Map.entry("common", Set.of()),
            Map.entry("system-api", Set.of("common")),
            Map.entry("system", Set.of("system-api", "common")),
            Map.entry("infra-api", Set.of("common")),
            Map.entry("infra", Set.of("infra-api", "system-api", "common")),
            Map.entry("customer-api", Set.of("common")),
            Map.entry("customer", Set.of("customer-api", "infra-api", "system-api", "common")),
            Map.entry("activity-api", Set.of("common")),
            Map.entry("activity", Set.of("activity-api", "customer-api", "system-api", "common")),
            Map.entry("product-api", Set.of("common")),
            Map.entry("product", Set.of("product-api", "system-api", "common")),
            Map.entry("lead-api", Set.of("common")),
            Map.entry("lead", Set.of("lead-api", "customer-api", "activity-api", "system-api", "common")),
            Map.entry("inquiry-api", Set.of("common")),
            Map.entry("inquiry", Set.of("inquiry-api", "lead-api", "customer-api", "product-api",
                    "activity-api", "infra-api", "system-api", "common")),
            Map.entry("opportunity-api", Set.of("common")),
            Map.entry("opportunity", Set.of("opportunity-api", "customer-api", "product-api",
                    "activity-api", "system-api", "common")),
            Map.entry("quotation-api", Set.of("common")),
            Map.entry("quotation", Set.of("quotation-api", "opportunity-api", "customer-api",
                    "product-api", "activity-api", "infra-api", "system-api", "common")),
            Map.entry("order-api", Set.of("common")),
            Map.entry("order", Set.of("order-api", "quotation-api", "opportunity-api",
                    "customer-api", "product-api", "infra-api", "system-api", "common")),
            Map.entry("receipt-api", Set.of("common")),
            Map.entry("receipt", Set.of("receipt-api", "order-api", "customer-api",
                    "activity-api", "system-api", "common")),
            Map.entry("statistics", Set.of("inquiry-api", "opportunity-api", "order-api", "receipt-api",
                    "customer-api", "activity-api", "system-api", "common")),
            Map.entry("mail", Set.of("customer-api", "inquiry-api", "system-api", "common")),
            Map.entry("composition", Set.of("system", "system-api", "infra", "infra-api", "customer", "customer-api",
                    "activity", "activity-api", "product", "product-api", "lead", "lead-api",
                    "inquiry", "inquiry-api", "opportunity", "opportunity-api",
                    "quotation", "quotation-api", "order", "order-api",
                    "receipt", "receipt-api", "statistics", "mail", "common")),
            Map.entry("server", Set.of("composition")));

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
        assertThat(violations).as("模块不得反向依赖或绕过公开 API").isEmpty();
    }

    @Test
    void commonAndSystemApiRemainPureJava() {
        // 公共与对外 API 包保持纯 Java，防止框架类型泄漏到调用方类路径。
        classes().that().resideInAPackage(ROOT + ".common..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.system.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.system.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.infra.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.infra.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.customer.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.customer.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.activity.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.activity.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.product.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.product.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.lead.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.lead.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.inquiry.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.inquiry.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.opportunity.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.opportunity.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.quotation.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.quotation.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.order.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.order.api..")
                .allowEmptyShould(true).check(PRODUCTION);
        classes().that().resideInAPackage(ROOT + ".modules.receipt.api..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".common..", ROOT + ".modules.receipt.api..")
                .allowEmptyShould(true).check(PRODUCTION);
    }

    private static String moduleOf(JavaClass type) {
        if (isInPackage(type, ROOT + ".common")) return "common";
        if (isInPackage(type, ROOT + ".modules.system.api")) return "system-api";
        if (isInPackage(type, ROOT + ".modules.system")) return "system";
        if (isInPackage(type, ROOT + ".modules.infra.api")) return "infra-api";
        if (isInPackage(type, ROOT + ".modules.infra")) return "infra";
        if (isInPackage(type, ROOT + ".modules.customer.api")) return "customer-api";
        if (isInPackage(type, ROOT + ".modules.customer")) return "customer";
        if (isInPackage(type, ROOT + ".modules.activity.api")) return "activity-api";
        if (isInPackage(type, ROOT + ".modules.activity")) return "activity";
        if (isInPackage(type, ROOT + ".modules.product.api")) return "product-api";
        if (isInPackage(type, ROOT + ".modules.product")) return "product";
        if (isInPackage(type, ROOT + ".modules.lead.api")) return "lead-api";
        if (isInPackage(type, ROOT + ".modules.lead")) return "lead";
        if (isInPackage(type, ROOT + ".modules.inquiry.api")) return "inquiry-api";
        if (isInPackage(type, ROOT + ".modules.inquiry")) return "inquiry";
        if (isInPackage(type, ROOT + ".modules.opportunity.api")) return "opportunity-api";
        if (isInPackage(type, ROOT + ".modules.opportunity")) return "opportunity";
        if (isInPackage(type, ROOT + ".modules.quotation.api")) return "quotation-api";
        if (isInPackage(type, ROOT + ".modules.quotation")) return "quotation";
        if (isInPackage(type, ROOT + ".modules.order.api")) return "order-api";
        if (isInPackage(type, ROOT + ".modules.order")) return "order";
        if (isInPackage(type, ROOT + ".modules.receipt.api")) return "receipt-api";
        if (isInPackage(type, ROOT + ".modules.receipt")) return "receipt";
        if (isInPackage(type, ROOT + ".modules.statistics")) return "statistics";
        if (isInPackage(type, ROOT + ".modules.mail")) return "mail";
        if (isInPackage(type, ROOT + ".composition")) return "composition";
        if (isInPackage(type, ROOT + ".server")) return "server";
        throw new AssertionError("生产类型缺少模块归属：" + type.getName());
    }

}
