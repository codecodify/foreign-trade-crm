package com.codecodify.crm.core.server.architecture.inquiry;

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
 * 询盘收件箱与分级分配子域（inbox）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class InquiryArchitectureTest {

    private static final String INBOX = ROOT + ".modules.inquiry.inbox";
    private static final String INBOX_WEB = INBOX + ".adapter.web";
    private static final String INQUIRY_ERRORS = ROOT + ".modules.inquiry.InquiryErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void inboxDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(INBOX + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", INBOX + ".domain",
                                ROOT + ".modules.inquiry.api.dto"),
                        Set.of(INQUIRY_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void inboxApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(INBOX + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                INBOX + ".application",
                                INBOX + ".domain",
                                ROOT + ".modules.inquiry.api",
                                ROOT + ".modules.lead.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.product.api",
                                ROOT + ".modules.activity.api",
                                ROOT + ".modules.infra.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.inquiry.support.audit",
                                ROOT + ".modules.inquiry.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.security.access",
                                "lombok"),
                        Set.of(INQUIRY_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void inboxAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(INBOX + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.inquiry.api",
                                INBOX + ".adapter",
                                INBOX + ".application.dto",
                                ROOT + ".modules.inquiry.support.web.binding",
                                ROOT + ".modules.inquiry.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(INQUIRY_ERRORS,
                                INBOX + ".application.InquiryApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void inboxInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(INBOX + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                INBOX + ".infrastructure",
                                INBOX + ".domain",
                                INBOX + ".application.dto",
                                INBOX + ".application.port",
                                ROOT + ".modules.inquiry.api.dto",
                                ROOT + ".modules.inquiry.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void inboxApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, INBOX);
    }

    @Test
    void inboxApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, INBOX);
    }

    @Test
    void inboxInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, INBOX, Set.of(INBOX + ".infrastructure.persistence"));
    }

    @Test
    void inboxDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, INBOX,
                Set.of(INQUIRY_ERRORS, ROOT + ".modules.inquiry.api.dto.InquiryGrade"));
    }

    @Test
    void inboxRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, INBOX,
                Set.of(INQUIRY_ERRORS, ROOT + ".modules.inquiry.api.dto.InquiryGrade"));
    }

    @Test
    void inboxTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(INBOX + "..")
                .should().resideInAnyPackage(INBOX + ".adapter..", INBOX + ".application..",
                        INBOX + ".domain..", INBOX + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void inboxWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, INBOX_WEB);
    }

    @Test
    void inboxHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, INBOX_WEB, INBOX + ".application.dto", Set.of());
    }

    @Test
    void inboxHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, INBOX_WEB, INBOX + ".application.dto");
    }

    @Test
    void inboxEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(INBOX + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
