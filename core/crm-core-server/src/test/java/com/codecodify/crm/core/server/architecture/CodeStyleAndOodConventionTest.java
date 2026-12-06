package com.codecodify.crm.core.server.architecture;

import com.baomidou.mybatisplus.annotation.TableName;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.ROOT;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.productionClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 全仓 Java 25 代码风格、面向对象设计（OOD）与可维护性自动化守护测试。
 * 随每次 Maven test / verify 自动执行，防止退化为过程式大泥球或引入过时/不可测调用。
 */
class CodeStyleAndOodConventionTest {

    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void productionCodeNeverCallsStaticNowOnTimeTypes() {
        // 生产代码统一通过注入的 java.time.Clock 获取当前时间，禁止直接调用 Xxx.now() 导致时间不可测。
        noClasses().that().resideInAPackage(ROOT + "..")
                .should().callMethod(Instant.class, "now")
                .orShould().callMethod(LocalDate.class, "now")
                .orShould().callMethod(LocalTime.class, "now")
                .orShould().callMethod(LocalDateTime.class, "now")
                .orShould().callMethod(ZonedDateTime.class, "now")
                .orShould().callMethod(OffsetDateTime.class, "now")
                .check(PRODUCTION);
    }

    @Test
    void productionCodeUsesJackson3AsStringInsteadOfDeprecatedAsText() {
        // Jackson 3 中 JsonNode#asText() 已过时，统一使用 JsonNode#asString()。
        noClasses().that().resideInAPackage(ROOT + "..")
                .should().callMethod(JsonNode.class, "asText")
                .orShould().callMethod(JsonNode.class, "asText", String.class)
                .check(PRODUCTION);
    }

    @Test
    void pureJavaAndProtocolModelsNeverDependOnLombok() {
        // Common、对外 API、领域层、应用 DTO/Port、Web Request/Response 保持纯 Java，严禁使用 Lombok。
        noClasses().that().resideInAnyPackage(
                        ROOT + ".common..",
                        ROOT + ".modules.*.api..",
                        ROOT + "..domain..",
                        ROOT + "..application.dto..",
                        ROOT + "..application.port..",
                        ROOT + "..adapter.web.request..",
                        ROOT + "..adapter.web.response..")
                .should().dependOnClassesThat().resideInAPackage("lombok..")
                .check(PRODUCTION);
    }

    @Test
    void applicationServicesInSameSubdomainDoNotDirectlyCoupledToEachOther() {
        // 同一子域下的多个 ApplicationService 之间禁止直接互相依赖；
        // 共享的权限守卫、校验或领域规则应提取为同包 package-private 组件或放入领域模型。
        var violations = new ArrayList<String>();
        for (JavaClass origin : PRODUCTION) {
            if (!origin.getSimpleName().endsWith("ApplicationService")
                    || !origin.getPackageName().endsWith(".application")) {
                continue;
            }
            for (var dependency : origin.getDirectDependenciesFromSelf()) {
                JavaClass target = dependency.getTargetClass();
                if (!origin.equals(target)
                        && target.getSimpleName().endsWith("ApplicationService")
                        && origin.getPackageName().equals(target.getPackageName())) {
                    violations.add(origin.getName() + " 直接依赖了同子域的 " + target.getName()
                            + "，请将共享职责拆分为同包 package-private 协作组件或领域对象");
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void persistenceObjectsHavePublicNoArgConstructorAndTableNameAnnotation() {
        // 数据库实体 *PO 必须标注 @TableName 并保留公开无参构造器供 MyBatis 实例化。
        classes().that().resideInAPackage(ROOT + "..infrastructure.persistence..")
                .and().haveSimpleNameEndingWith("PO")
                .should().beAnnotatedWith(TableName.class)
                .allowEmptyShould(true).check(PRODUCTION);

        var missingNoArg = new ArrayList<String>();
        for (JavaClass type : PRODUCTION) {
            if (type.getPackageName().contains(".infrastructure.persistence")
                    && type.getSimpleName().endsWith("PO")) {
                boolean hasPublicNoArg = type.getConstructors().stream()
                        .anyMatch(ctor -> ctor.getRawParameterTypes().isEmpty()
                                && ctor.getModifiers().contains(JavaModifier.PUBLIC));
                if (!hasPublicNoArg) {
                    missingNoArg.add(type.getName());
                }
            }
        }
        assertThat(missingNoArg).as("*PO 必须保留公开无参构造器").isEmpty();
    }
}
