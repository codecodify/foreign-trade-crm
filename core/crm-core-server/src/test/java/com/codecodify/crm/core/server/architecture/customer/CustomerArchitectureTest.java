package com.codecodify.crm.core.server.architecture.customer;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.api.sensitive.Sensitive;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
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
 * 客户与联系人子域（profile）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class CustomerArchitectureTest {

    private static final String PROFILE = ROOT + ".modules.customer.profile";
    private static final String PROFILE_WEB = PROFILE + ".adapter.web";
    private static final String CUSTOMER_ERRORS = ROOT + ".modules.customer.CustomerErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void customerProfileDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(PROFILE + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", PROFILE + ".domain"),
                        Set.of(CUSTOMER_ERRORS))).check(PRODUCTION);
    }

    @Test
    void customerProfileApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(PROFILE + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", PROFILE + ".application", PROFILE + ".domain",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.infra.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.customer.support.audit",
                                ROOT + ".modules.customer.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.security.access",
                                "jakarta.validation", "lombok"),
                        Set.of(CUSTOMER_ERRORS))).check(PRODUCTION);
    }

    @Test
    void customerProfileAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(PROFILE + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.system.api.sensitive",
                                PROFILE + ".adapter",
                                PROFILE + ".application.dto",
                                ROOT + ".modules.customer.dedup.application.dto",
                                ROOT + ".modules.customer.pool.application.dto",
                                ROOT + ".modules.customer.support.web.binding",
                                ROOT + ".modules.customer.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.http",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(CUSTOMER_ERRORS,
                                PROFILE + ".application.CustomerApplicationService",
                                PROFILE + ".application.ContactApplicationService",
                                ROOT + ".modules.customer.dedup.application.CustomerDedupService",
                                ROOT + ".modules.customer.pool.application.CustomerPoolService"))).check(PRODUCTION);
    }

    @Test
    void customerProfileApiAdapterDoesNotDependOnHttpOrInternalPorts() {
        // 客户公开 API 既汇总本子域的档案统计，也转出查重结果与公海周转，后两者分别调用查重、公海子域的应用服务。
        classes().that().resideInAPackage(PROFILE + ".adapter.api..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".modules.customer.api", PROFILE + ".adapter.api",
                                PROFILE + ".application.dto",
                                ROOT + ".modules.customer.dedup.application.dto",
                                ROOT + ".modules.customer.pool.application.dto",
                                "org.springframework.stereotype", "lombok"),
                        Set.of(PROFILE + ".application.CustomerApplicationService",
                                PROFILE + ".application.ContactApplicationService",
                                ROOT + ".modules.customer.dedup.application.CustomerDedupService",
                                ROOT + ".modules.customer.pool.application.CustomerPoolService")))
                .check(PRODUCTION);
    }

    @Test
    void customerPublicContractOnlyContainsPureCapabilityTypes() {
        String contracts = ROOT + ".modules.customer.api";
        classes().that().resideInAPackage(contracts + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", contracts), Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void customerProfileInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(PROFILE + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", PROFILE + ".infrastructure", PROFILE + ".domain",
                                PROFILE + ".application.dto",
                                PROFILE + ".application.port",
                                ROOT + ".modules.customer.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of())).check(PRODUCTION);
    }

    @Test
    void customerProfileApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, PROFILE);
    }

    @Test
    void customerProfileApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, PROFILE);
    }

    @Test
    void customerProfileInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, PROFILE, Set.of(PROFILE + ".infrastructure.persistence"));
    }

    @Test
    void customerProfileDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, PROFILE, Set.of(CUSTOMER_ERRORS));
    }

    @Test
    void customerProfileRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, PROFILE, Set.of(CUSTOMER_ERRORS));
    }

    @Test
    void customerProfileTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(PROFILE + "..")
                .should().resideInAnyPackage(PROFILE + ".adapter..", PROFILE + ".application..",
                        PROFILE + ".domain..", PROFILE + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void customerProfileWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, PROFILE_WEB);
    }

    @Test
    void customerProfileHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, PROFILE_WEB, PROFILE + ".application.dto",
                Set.of(Sensitive.class.getName(), SensitiveType.class.getName()));
    }

    @Test
    void customerProfileHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, PROFILE_WEB, PROFILE + ".application.dto");
    }

    @Test
    void customerProfileEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(PROFILE + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
