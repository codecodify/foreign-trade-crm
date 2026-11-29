package com.codecodify.crm.core.server.architecture.receipt;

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
 * 回款与回款计划子域（payment）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class ReceiptArchitectureTest {

    private static final String PAYMENT = ROOT + ".modules.receipt.payment";
    private static final String PAYMENT_WEB = PAYMENT + ".adapter.web";
    private static final String RECEIPT_ERRORS = ROOT + ".modules.receipt.ReceiptErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void paymentDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(PAYMENT + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", PAYMENT + ".domain"),
                        Set.of(RECEIPT_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void paymentApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(PAYMENT + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                PAYMENT + ".application",
                                PAYMENT + ".domain",
                                ROOT + ".modules.receipt.api",
                                ROOT + ".modules.order.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.activity.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.receipt.support.audit",
                                ROOT + ".modules.receipt.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.security.access",
                                "org.springframework.dao",
                                "lombok"),
                        Set.of(RECEIPT_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void paymentAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(PAYMENT + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.receipt.api",
                                PAYMENT + ".adapter",
                                PAYMENT + ".application.dto",
                                ROOT + ".modules.receipt.support.web.binding",
                                ROOT + ".modules.receipt.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(RECEIPT_ERRORS,
                                PAYMENT + ".application.ReceiptApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void paymentInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(PAYMENT + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                PAYMENT + ".infrastructure",
                                PAYMENT + ".domain",
                                PAYMENT + ".application.dto",
                                PAYMENT + ".application.port",
                                ROOT + ".modules.receipt.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void paymentApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, PAYMENT);
    }

    @Test
    void paymentApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, PAYMENT);
    }

    @Test
    void paymentInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, PAYMENT, Set.of(PAYMENT + ".infrastructure.persistence"));
    }

    @Test
    void paymentDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, PAYMENT, Set.of(RECEIPT_ERRORS));
    }

    @Test
    void paymentRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, PAYMENT, Set.of(RECEIPT_ERRORS));
    }

    @Test
    void paymentTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(PAYMENT + "..")
                .should().resideInAnyPackage(PAYMENT + ".adapter..", PAYMENT + ".application..",
                        PAYMENT + ".domain..", PAYMENT + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void paymentWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, PAYMENT_WEB);
    }

    @Test
    void paymentHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, PAYMENT_WEB, PAYMENT + ".application.dto", Set.of());
    }

    @Test
    void paymentHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, PAYMENT_WEB, PAYMENT + ".application.dto");
    }

    @Test
    void paymentEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(PAYMENT + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
