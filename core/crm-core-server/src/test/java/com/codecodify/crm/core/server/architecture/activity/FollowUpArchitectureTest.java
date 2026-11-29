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
 * 跟进记录子域（followup）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class FollowUpArchitectureTest {

    private static final String FOLLOWUP = ROOT + ".modules.activity.followup";
    private static final String FOLLOWUP_WEB = FOLLOWUP + ".adapter.web";
    private static final String ACTIVITY_ERRORS = ROOT + ".modules.activity.ActivityErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void followUpDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(FOLLOWUP + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", FOLLOWUP + ".domain"),
                        Set.of(ACTIVITY_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void followUpApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(FOLLOWUP + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                FOLLOWUP + ".application",
                                FOLLOWUP + ".domain",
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
    void followUpAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(FOLLOWUP + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.activity.api",
                                FOLLOWUP + ".adapter",
                                FOLLOWUP + ".application.dto",
                                ROOT + ".modules.activity.support.web.binding",
                                ROOT + ".modules.activity.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(ACTIVITY_ERRORS,
                                FOLLOWUP + ".application.FollowUpApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void followUpInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(FOLLOWUP + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                FOLLOWUP + ".infrastructure",
                                FOLLOWUP + ".domain",
                                FOLLOWUP + ".application.dto",
                                FOLLOWUP + ".application.port",
                                ROOT + ".modules.activity.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void followUpApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, FOLLOWUP);
    }

    @Test
    void followUpApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, FOLLOWUP);
    }

    @Test
    void followUpInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, FOLLOWUP, Set.of(FOLLOWUP + ".infrastructure.persistence"));
    }

    @Test
    void followUpDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, FOLLOWUP, Set.of(ACTIVITY_ERRORS));
    }

    @Test
    void followUpRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, FOLLOWUP, Set.of(ACTIVITY_ERRORS));
    }

    @Test
    void followUpTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(FOLLOWUP + "..")
                .should().resideInAnyPackage(FOLLOWUP + ".adapter..", FOLLOWUP + ".application..",
                        FOLLOWUP + ".domain..", FOLLOWUP + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void followUpWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, FOLLOWUP_WEB);
    }

    @Test
    void followUpHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, FOLLOWUP_WEB, FOLLOWUP + ".application.dto", Set.of());
    }

    @Test
    void followUpHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, FOLLOWUP_WEB, FOLLOWUP + ".application.dto");
    }

    @Test
    void followUpEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(FOLLOWUP + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
