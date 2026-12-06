package com.codecodify.crm.core.server.architecture.order;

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
 * 销售订单与合同子域（contract）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class OrderArchitectureTest {

    private static final String CONTRACT = ROOT + ".modules.order.contract";
    private static final String CONTRACT_WEB = CONTRACT + ".adapter.web";
    private static final String ORDER_ERRORS = ROOT + ".modules.order.OrderErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void contractDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(CONTRACT + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", CONTRACT + ".domain"),
                        Set.of(ORDER_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void contractApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(CONTRACT + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                CONTRACT + ".application",
                                CONTRACT + ".domain",
                                ROOT + ".modules.order.api",
                                ROOT + ".modules.quotation.api",
                                ROOT + ".modules.opportunity.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.product.api",
                                ROOT + ".modules.infra.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.order.support.audit",
                                ROOT + ".modules.order.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.security.access",
                                "org.springframework.dao",
                                "lombok"),
                        Set.of(ORDER_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void contractAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(CONTRACT + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.order.api",
                                CONTRACT + ".adapter",
                                CONTRACT + ".application.dto",
                                ROOT + ".modules.order.support.web.binding",
                                ROOT + ".modules.order.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(ORDER_ERRORS,
                                CONTRACT + ".application.OrderApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void contractInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(CONTRACT + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                CONTRACT + ".infrastructure",
                                CONTRACT + ".domain",
                                CONTRACT + ".application.dto",
                                CONTRACT + ".application.port",
                                ROOT + ".modules.order.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void contractApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, CONTRACT);
    }

    @Test
    void contractApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, CONTRACT);
    }

    @Test
    void contractInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, CONTRACT, Set.of(CONTRACT + ".infrastructure.persistence"));
    }

    @Test
    void contractDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, CONTRACT, Set.of(ORDER_ERRORS));
    }

    @Test
    void contractRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, CONTRACT, Set.of(ORDER_ERRORS));
    }

    @Test
    void contractTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(CONTRACT + "..")
                .should().resideInAnyPackage(CONTRACT + ".adapter..", CONTRACT + ".application..",
                        CONTRACT + ".domain..", CONTRACT + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void contractWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, CONTRACT_WEB);
    }

    @Test
    void contractHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, CONTRACT_WEB, CONTRACT + ".application.dto", Set.of());
    }

    @Test
    void contractHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, CONTRACT_WEB, CONTRACT + ".application.dto");
    }

    @Test
    void contractEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(CONTRACT + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
