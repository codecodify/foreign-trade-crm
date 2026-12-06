package com.codecodify.crm.core.server.architecture.customer;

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
 * 查重与黑名单子域（dedup）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class DedupArchitectureTest {

    private static final String DEDUP = ROOT + ".modules.customer.dedup";
    private static final String DEDUP_WEB = DEDUP + ".adapter.web";
    private static final String CUSTOMER_ERRORS = ROOT + ".modules.customer.CustomerErrorCodes";
    private static final String CUSTOMER_NORMALIZER = ROOT + ".modules.customer.profile.domain.model.CustomerNormalizer";
    private static final String PUBLIC_EMAIL_DOMAINS = ROOT + ".modules.customer.profile.domain.model.PublicEmailDomains";
    private static final String CUSTOMER_DEDUP_GUARD = ROOT + ".modules.customer.profile.application.port.CustomerDedupGuard";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void dedupDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(DEDUP + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", DEDUP + ".domain"),
                        Set.of(CUSTOMER_ERRORS, CUSTOMER_NORMALIZER, PUBLIC_EMAIL_DOMAINS)))
                .check(PRODUCTION);
    }

    @Test
    void dedupApplicationDependsOnlyOnDomainPortsAndSystemApi() {
        classes().that().resideInAPackage(DEDUP + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", DEDUP + ".application", DEDUP + ".domain",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.customer.support.audit",
                                ROOT + ".modules.customer.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction",
                                "org.springframework.dao",
                                "lombok"),
                        Set.of(CUSTOMER_ERRORS,
                                CUSTOMER_DEDUP_GUARD,
                                CUSTOMER_DEDUP_GUARD + "$PreviewDuplicateOutcome")))
                .check(PRODUCTION);
    }

    @Test
    void dedupAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(DEDUP + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.system.api.sensitive",
                                DEDUP + ".adapter",
                                DEDUP + ".application.dto",
                                ROOT + ".modules.customer.support.web.binding",
                                ROOT + ".modules.customer.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(CUSTOMER_ERRORS,
                                DEDUP + ".application.CustomerDedupService",
                                DEDUP + ".application.CustomerBlacklistService")))
                .check(PRODUCTION);
    }

    @Test
    void dedupInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(DEDUP + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", DEDUP + ".infrastructure", DEDUP + ".domain",
                                DEDUP + ".application.dto",
                                DEDUP + ".application.port",
                                ROOT + ".modules.customer.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void dedupApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, DEDUP);
    }

    @Test
    void dedupApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, DEDUP);
    }

    @Test
    void dedupInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, DEDUP, Set.of(DEDUP + ".infrastructure.persistence"));
    }

    @Test
    void dedupDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, DEDUP,
                Set.of(CUSTOMER_ERRORS, CUSTOMER_NORMALIZER, PUBLIC_EMAIL_DOMAINS));
    }

    @Test
    void dedupRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, DEDUP, Set.of(CUSTOMER_ERRORS));
    }

    @Test
    void dedupTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(DEDUP + "..")
                .should().resideInAnyPackage(DEDUP + ".adapter..", DEDUP + ".application..",
                        DEDUP + ".domain..", DEDUP + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void dedupWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, DEDUP_WEB);
    }

    @Test
    void dedupHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, DEDUP_WEB, DEDUP + ".application.dto", Set.of());
    }

    @Test
    void dedupEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(DEDUP + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
