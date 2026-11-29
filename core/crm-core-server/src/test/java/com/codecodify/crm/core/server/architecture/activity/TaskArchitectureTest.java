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
 * 待办任务子域（task）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class TaskArchitectureTest {

    private static final String TASK = ROOT + ".modules.activity.task";
    private static final String TASK_WEB = TASK + ".adapter.web";
    private static final String FOLLOWUP = ROOT + ".modules.activity.followup";
    private static final String ACTIVITY_ERRORS = ROOT + ".modules.activity.ActivityErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void taskDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(TASK + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", TASK + ".domain"),
                        Set.of(ACTIVITY_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void taskApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(TASK + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                TASK + ".application",
                                TASK + ".domain",
                                FOLLOWUP + ".domain",
                                FOLLOWUP + ".application.port",
                                ROOT + ".modules.activity.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.activity.support.audit",
                                ROOT + ".modules.activity.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.security.access",
                                "lombok"),
                        Set.of(ACTIVITY_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void taskAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(TASK + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.customer.api",
                                TASK + ".adapter",
                                TASK + ".application.dto",
                                ROOT + ".modules.activity.support.web.binding",
                                ROOT + ".modules.activity.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(ACTIVITY_ERRORS,
                                TASK + ".application.ActivityTaskApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void taskInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(TASK + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                TASK + ".infrastructure",
                                TASK + ".domain",
                                TASK + ".application.dto",
                                TASK + ".application.port",
                                ROOT + ".modules.activity.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void taskApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, TASK);
    }

    @Test
    void taskApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, TASK);
    }

    @Test
    void taskInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, TASK, Set.of(TASK + ".infrastructure.persistence"));
    }

    @Test
    void taskDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, TASK, Set.of(ACTIVITY_ERRORS));
    }

    @Test
    void taskRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, TASK, Set.of(ACTIVITY_ERRORS));
    }

    @Test
    void taskTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(TASK + "..")
                .should().resideInAnyPackage(TASK + ".adapter..", TASK + ".application..",
                        TASK + ".domain..", TASK + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void taskWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, TASK_WEB);
    }

    @Test
    void taskHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, TASK_WEB, TASK + ".application.dto", Set.of());
    }

    @Test
    void taskHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, TASK_WEB, TASK + ".application.dto");
    }

    @Test
    void taskEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(TASK + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
