package com.codecodify.crm.core.server.architecture.quotation;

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
 * 报价单与形式发票子域（quote）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class QuotationArchitectureTest {

    private static final String QUOTE = ROOT + ".modules.quotation.quote";
    private static final String QUOTE_WEB = QUOTE + ".adapter.web";
    private static final String QUOTATION_ERRORS = ROOT + ".modules.quotation.QuotationErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void quoteDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(QUOTE + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", QUOTE + ".domain"),
                        Set.of(QUOTATION_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void quoteApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(QUOTE + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                QUOTE + ".application",
                                QUOTE + ".domain",
                                ROOT + ".modules.quotation.api",
                                ROOT + ".modules.opportunity.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.product.api",
                                ROOT + ".modules.activity.api",
                                ROOT + ".modules.infra.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.quotation.support.audit",
                                ROOT + ".modules.quotation.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.security.access",
                                "org.springframework.dao",
                                "lombok"),
                        Set.of(QUOTATION_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void quoteAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(QUOTE + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.quotation.api",
                                QUOTE + ".adapter",
                                QUOTE + ".application.dto",
                                ROOT + ".modules.quotation.support.web.binding",
                                ROOT + ".modules.quotation.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(QUOTATION_ERRORS,
                                QUOTE + ".application.QuotationApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void quoteInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(QUOTE + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                QUOTE + ".infrastructure",
                                QUOTE + ".domain",
                                QUOTE + ".application.dto",
                                QUOTE + ".application.port",
                                ROOT + ".modules.quotation.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void quoteApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, QUOTE);
    }

    @Test
    void quoteApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, QUOTE);
    }

    @Test
    void quoteInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, QUOTE, Set.of(QUOTE + ".infrastructure.persistence"));
    }

    @Test
    void quoteDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, QUOTE, Set.of(QUOTATION_ERRORS));
    }

    @Test
    void quoteRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, QUOTE, Set.of(QUOTATION_ERRORS));
    }

    @Test
    void quoteTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(QUOTE + "..")
                .should().resideInAnyPackage(QUOTE + ".adapter..", QUOTE + ".application..",
                        QUOTE + ".domain..", QUOTE + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void quoteWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, QUOTE_WEB);
    }

    @Test
    void quoteHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, QUOTE_WEB, QUOTE + ".application.dto", Set.of());
    }

    @Test
    void quoteHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, QUOTE_WEB, QUOTE + ".application.dto");
    }

    @Test
    void quoteEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(QUOTE + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
