package com.codecodify.crm.core.server.architecture.opportunity;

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
 * 商机与销售漏斗子域（pipeline）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class OpportunityArchitectureTest {

    private static final String PIPELINE = ROOT + ".modules.opportunity.pipeline";
    private static final String PIPELINE_WEB = PIPELINE + ".adapter.web";
    private static final String OPPORTUNITY_ERRORS = ROOT + ".modules.opportunity.OpportunityErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void pipelineDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(PIPELINE + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", PIPELINE + ".domain"),
                        Set.of(OPPORTUNITY_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void pipelineApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(PIPELINE + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                PIPELINE + ".application",
                                PIPELINE + ".domain",
                                ROOT + ".modules.opportunity.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.product.api",
                                ROOT + ".modules.activity.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.opportunity.support.audit",
                                ROOT + ".modules.opportunity.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.security.access",
                                "lombok"),
                        Set.of(OPPORTUNITY_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void pipelineAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(PIPELINE + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.opportunity.api",
                                PIPELINE + ".adapter",
                                PIPELINE + ".application.dto",
                                ROOT + ".modules.opportunity.support.web.binding",
                                ROOT + ".modules.opportunity.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(OPPORTUNITY_ERRORS,
                                PIPELINE + ".application.OpportunityApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void pipelineInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(PIPELINE + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                PIPELINE + ".infrastructure",
                                PIPELINE + ".domain",
                                PIPELINE + ".application.dto",
                                PIPELINE + ".application.port",
                                ROOT + ".modules.opportunity.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void pipelineApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, PIPELINE);
    }

    @Test
    void pipelineApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, PIPELINE);
    }

    @Test
    void pipelineInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, PIPELINE, Set.of(PIPELINE + ".infrastructure.persistence"));
    }

    @Test
    void pipelineDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, PIPELINE, Set.of(OPPORTUNITY_ERRORS));
    }

    @Test
    void pipelineRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, PIPELINE, Set.of(OPPORTUNITY_ERRORS));
    }

    @Test
    void pipelineTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(PIPELINE + "..")
                .should().resideInAnyPackage(PIPELINE + ".adapter..", PIPELINE + ".application..",
                        PIPELINE + ".domain..", PIPELINE + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void pipelineWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, PIPELINE_WEB);
    }

    @Test
    void pipelineHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, PIPELINE_WEB, PIPELINE + ".application.dto", Set.of());
    }

    @Test
    void pipelineHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, PIPELINE_WEB, PIPELINE + ".application.dto");
    }

    @Test
    void pipelineEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(PIPELINE + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
