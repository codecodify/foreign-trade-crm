package com.codecodify.crm.core.server.architecture.product;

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
 * 产品分类子域（category）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class ProductCategoryArchitectureTest {

    private static final String CATEGORY = ROOT + ".modules.product.category";
    private static final String CATEGORY_WEB = CATEGORY + ".adapter.web";
    private static final String PRODUCT_ERRORS = ROOT + ".modules.product.ProductErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void categoryDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(CATEGORY + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", CATEGORY + ".domain"),
                        Set.of(PRODUCT_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void categoryApplicationDependsOnlyOnDomainPortsAndSystemApi() {
        classes().that().resideInAPackage(CATEGORY + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                CATEGORY + ".application",
                                CATEGORY + ".domain",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.product.support.audit",
                                ROOT + ".modules.product.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.dao",
                                "lombok"),
                        Set.of(PRODUCT_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void categoryAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(CATEGORY + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                CATEGORY + ".adapter",
                                CATEGORY + ".application.dto",
                                ROOT + ".modules.product.support.web.binding",
                                ROOT + ".modules.product.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(PRODUCT_ERRORS,
                                CATEGORY + ".application.ProductCategoryApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void categoryInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(CATEGORY + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                CATEGORY + ".infrastructure",
                                CATEGORY + ".domain",
                                CATEGORY + ".application.dto",
                                CATEGORY + ".application.port",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void categoryApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, CATEGORY);
    }

    @Test
    void categoryApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, CATEGORY);
    }

    @Test
    void categoryInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, CATEGORY, Set.of(CATEGORY + ".infrastructure.persistence"));
    }

    @Test
    void categoryDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, CATEGORY, Set.of(PRODUCT_ERRORS));
    }

    @Test
    void categoryRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, CATEGORY, Set.of(PRODUCT_ERRORS));
    }

    @Test
    void categoryTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(CATEGORY + "..")
                .should().resideInAnyPackage(CATEGORY + ".adapter..", CATEGORY + ".application..",
                        CATEGORY + ".domain..", CATEGORY + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void categoryWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, CATEGORY_WEB);
    }

    @Test
    void categoryHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, CATEGORY_WEB, CATEGORY + ".application.dto", Set.of());
    }

    @Test
    void categoryHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, CATEGORY_WEB, CATEGORY + ".application.dto");
    }

    @Test
    void categoryEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(CATEGORY + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
