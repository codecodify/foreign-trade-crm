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
 * 产品档案与阶梯定价子域（catalog）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class ProductCatalogArchitectureTest {

    private static final String CATALOG = ROOT + ".modules.product.catalog";
    private static final String CATALOG_WEB = CATALOG + ".adapter.web";
    private static final String CATEGORY = ROOT + ".modules.product.category";
    private static final String PRODUCT_ERRORS = ROOT + ".modules.product.ProductErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void catalogDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(CATALOG + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", CATALOG + ".domain"),
                        Set.of(PRODUCT_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void catalogApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(CATALOG + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                CATALOG + ".application",
                                CATALOG + ".domain",
                                CATEGORY + ".domain",
                                CATEGORY + ".application.dto",
                                CATEGORY + ".application.port",
                                ROOT + ".modules.product.api",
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
    void catalogAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(CATALOG + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.product.api",
                                CATALOG + ".adapter",
                                CATALOG + ".application.dto",
                                CATEGORY + ".application.dto",
                                ROOT + ".modules.product.support.web.binding",
                                ROOT + ".modules.product.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.http",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(PRODUCT_ERRORS,
                                CATALOG + ".application.ProductApplicationService",
                                CATEGORY + ".application.ProductCategoryApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void catalogInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(CATALOG + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                CATALOG + ".infrastructure",
                                CATALOG + ".domain",
                                CATALOG + ".application.dto",
                                CATALOG + ".application.port",
                                CATEGORY + ".application.port",
                                ROOT + ".modules.product.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void catalogApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, CATALOG);
    }

    @Test
    void catalogApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, CATALOG);
    }

    @Test
    void catalogInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, CATALOG, Set.of(CATALOG + ".infrastructure.persistence"));
    }

    @Test
    void catalogDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, CATALOG, Set.of(PRODUCT_ERRORS));
    }

    @Test
    void catalogRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, CATALOG, Set.of(PRODUCT_ERRORS));
    }

    @Test
    void catalogTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(CATALOG + "..")
                .should().resideInAnyPackage(CATALOG + ".adapter..", CATALOG + ".application..",
                        CATALOG + ".domain..", CATALOG + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void catalogWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, CATALOG_WEB);
    }

    @Test
    void catalogHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, CATALOG_WEB, CATALOG + ".application.dto", Set.of());
    }

    @Test
    void catalogHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, CATALOG_WEB, CATALOG + ".application.dto");
    }

    @Test
    void catalogEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(CATALOG + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
