package com.codecodify.crm.core.server.architecture.lead;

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
 * 线索管理与转化子域（lead）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class LeadArchitectureTest {

    private static final String LEAD = ROOT + ".modules.lead.lead";
    private static final String LEAD_WEB = LEAD + ".adapter.web";
    private static final String LEAD_ERRORS = ROOT + ".modules.lead.LeadErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void leadDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(LEAD + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", LEAD + ".domain"),
                        Set.of(LEAD_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void leadApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(LEAD + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                LEAD + ".application",
                                LEAD + ".domain",
                                ROOT + ".modules.lead.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.activity.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.lead.support.audit",
                                ROOT + ".modules.lead.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.security.access",
                                "lombok"),
                        Set.of(LEAD_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void leadAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(LEAD + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.lead.api",
                                LEAD + ".adapter",
                                LEAD + ".application.dto",
                                ROOT + ".modules.lead.support.web.binding",
                                ROOT + ".modules.lead.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.http",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(LEAD_ERRORS,
                                LEAD + ".application.LeadApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void leadInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(LEAD + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                LEAD + ".infrastructure",
                                LEAD + ".domain",
                                LEAD + ".application.dto",
                                LEAD + ".application.port",
                                ROOT + ".modules.lead.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void leadApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, LEAD);
    }

    @Test
    void leadApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, LEAD);
    }

    @Test
    void leadInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, LEAD, Set.of(LEAD + ".infrastructure.persistence"));
    }

    @Test
    void leadDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, LEAD, Set.of(LEAD_ERRORS));
    }

    @Test
    void leadRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, LEAD, Set.of(LEAD_ERRORS));
    }

    @Test
    void leadTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(LEAD + "..")
                .should().resideInAnyPackage(LEAD + ".adapter..", LEAD + ".application..",
                        LEAD + ".domain..", LEAD + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void leadWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, LEAD_WEB);
    }

    @Test
    void leadHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, LEAD_WEB, LEAD + ".application.dto", Set.of());
    }

    @Test
    void leadHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, LEAD_WEB, LEAD + ".application.dto");
    }

    @Test
    void leadEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(LEAD + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
