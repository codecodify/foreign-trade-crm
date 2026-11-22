package com.codecodify.crm.core.server.architecture.activity;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.server.architecture.DddPackageRules;
import com.codecodify.crm.core.server.architecture.WebPackageRules;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.apache.ibatis.annotations.Mapper;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.ROOT;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.allowedDependencies;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.productionClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 提醒中心子域（reminder）的 DDD 结构、Web 包规范与依赖边界检查。
 */
class ReminderArchitectureTest {

    private static final String REMINDER = ROOT + ".modules.activity.reminder";
    private static final String REMINDER_WEB = REMINDER + ".adapter.web";
    private static final String TASK = ROOT + ".modules.activity.task";
    private static final String ACTIVITY_ERRORS = ROOT + ".modules.activity.ActivityErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void reminderApplicationDependsOnlyOnPortsAndApis() {
        classes().that().resideInAPackage(REMINDER + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                REMINDER + ".application",
                                TASK + ".application.dto",
                                TASK + ".application.port",
                                ROOT + ".modules.activity.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.system.api",
                                "org.springframework.stereotype",
                                "org.springframework.security.access",
                                "lombok"),
                        Set.of(ACTIVITY_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void reminderAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(REMINDER + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                REMINDER + ".adapter",
                                REMINDER + ".application.dto",
                                ROOT + ".modules.activity.support.web.binding",
                                ROOT + ".modules.activity.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(ACTIVITY_ERRORS,
                                REMINDER + ".application.ReminderApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void reminderApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, REMINDER);
    }

    @Test
    void reminderTypesBelongToAdapterOrApplicationLayers() {
        classes().that().resideInAPackage(REMINDER + "..")
                .should().resideInAnyPackage(REMINDER + ".adapter..", REMINDER + ".application..")
                .check(PRODUCTION);
    }

    @Test
    void reminderWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, REMINDER_WEB);
    }

    @Test
    void reminderHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, REMINDER_WEB, REMINDER + ".application.dto", Set.of());
    }

    @Test
    void reminderEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(REMINDER + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
