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
 * 公海与私海流转子域（pool）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class PoolArchitectureTest {

    private static final String POOL = ROOT + ".modules.customer.pool";
    private static final String POOL_WEB = POOL + ".adapter.web";
    private static final String PROFILE = ROOT + ".modules.customer.profile";
    private static final String CUSTOMER_ERRORS = ROOT + ".modules.customer.CustomerErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void poolDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(POOL + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", POOL + ".domain"),
                        Set.of(CUSTOMER_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void poolApplicationDependsOnlyOnDomainPortsAndSystemApi() {
        classes().that().resideInAPackage(POOL + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", POOL + ".application", POOL + ".domain",
                                PROFILE + ".domain",
                                PROFILE + ".application.dto",
                                PROFILE + ".application.port",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.customer.support.audit",
                                ROOT + ".modules.customer.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.security.access",
                                "lombok"),
                        Set.of(CUSTOMER_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void poolAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(POOL + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.system.api.sensitive",
                                POOL + ".adapter",
                                POOL + ".application.dto",
                                PROFILE + ".application.dto",
                                PROFILE + ".adapter.web.response",
                                ROOT + ".modules.customer.support.web.binding",
                                ROOT + ".modules.customer.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(CUSTOMER_ERRORS,
                                POOL + ".application.CustomerPoolService",
                                POOL + ".application.CustomerPoolConfigService")))
                .check(PRODUCTION);
    }

    @Test
    void poolInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(POOL + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", POOL + ".infrastructure", POOL + ".domain",
                                POOL + ".application.dto",
                                POOL + ".application.port",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void poolApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, POOL);
    }

    @Test
    void poolApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, POOL);
    }

    @Test
    void poolInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, POOL, Set.of(POOL + ".infrastructure.persistence"));
    }

    @Test
    void poolDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, POOL, Set.of(CUSTOMER_ERRORS));
    }

    @Test
    void poolRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, POOL, Set.of(CUSTOMER_ERRORS));
    }

    @Test
    void poolTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(POOL + "..")
                .should().resideInAnyPackage(POOL + ".adapter..", POOL + ".application..",
                        POOL + ".domain..", POOL + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void poolWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, POOL_WEB);
    }

    @Test
    void poolHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, POOL_WEB, POOL + ".application.dto", Set.of());
    }

    @Test
    void poolEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(POOL + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
