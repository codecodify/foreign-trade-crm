package com.codecodify.crm.core.server.architecture.mail;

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
 * 企业邮箱子域（mailbox）的 DDD 四层结构、Web 包规范与协议库隔离规则检查。
 */
class MailArchitectureTest {

    private static final String MAIL_BOX = ROOT + ".modules.mail.mailbox";
    private static final String MAIL_WEB = MAIL_BOX + ".adapter.web";
    private static final String MAIL_ERRORS = ROOT + ".modules.mail.MailErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void mailboxDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(MAIL_BOX + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", MAIL_BOX + ".domain"),
                        Set.of(MAIL_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void mailboxApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(MAIL_BOX + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                MAIL_BOX + ".application",
                                MAIL_BOX + ".domain",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.inquiry.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.mail.support.audit",
                                ROOT + ".modules.mail.support.transaction",
                                "org.springframework.beans.factory.annotation",
                                "org.springframework.dao",
                                "org.springframework.security.access",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "lombok"),
                        Set.of(MAIL_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void mailboxAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(MAIL_BOX + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                MAIL_BOX + ".adapter",
                                MAIL_BOX + ".application.dto",
                                ROOT + ".modules.mail.support.web.binding",
                                ROOT + ".modules.mail.support.web.response",
                                "org.springframework.security.access",
                                "org.springframework.web",
                                "jakarta.validation",
                                "tools.jackson",
                                "lombok"),
                        Set.of(MAIL_ERRORS,
                                MAIL_BOX + ".application.MailAccountApplicationService",
                                MAIL_BOX + ".application.MailMessageApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void mailboxInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(MAIL_BOX + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", "javax.crypto", ROOT + ".common",
                                MAIL_BOX + ".infrastructure",
                                MAIL_BOX + ".domain",
                                MAIL_BOX + ".application.dto",
                                MAIL_BOX + ".application.port",
                                ROOT + ".modules.mail.support.persistence",
                                "org.springframework.beans.factory.annotation",
                                "org.springframework.stereotype",
                                "jakarta.mail",
                                "org.jsoup",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of(MAIL_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void mailProtocolLibrariesStayIsolatedInsideInfrastructure() {
        noClasses().that().resideInAPackage(MAIL_BOX + "..")
                .and().resideOutsideOfPackage(MAIL_BOX + ".infrastructure..")
                .should().dependOnClassesThat().resideInAnyPackage("jakarta.mail..", "org.jsoup..", "javax.crypto..")
                .check(PRODUCTION);
    }

    @Test
    void mailboxApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, MAIL_BOX);
    }

    @Test
    void mailboxApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, MAIL_BOX);
    }

    @Test
    void mailboxInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, MAIL_BOX,
                Set.of(MAIL_BOX + ".infrastructure.persistence",
                        MAIL_BOX + ".infrastructure.crypto",
                        MAIL_BOX + ".infrastructure.sanitizer",
                        MAIL_BOX + ".infrastructure.transport"));
    }

    @Test
    void mailboxDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, MAIL_BOX, Set.of(MAIL_ERRORS));
    }

    @Test
    void mailboxRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, MAIL_BOX, Set.of(MAIL_ERRORS));
    }

    @Test
    void mailboxTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(MAIL_BOX + "..")
                .should().resideInAnyPackage(MAIL_BOX + ".adapter..", MAIL_BOX + ".application..",
                        MAIL_BOX + ".domain..", MAIL_BOX + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void mailboxWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, MAIL_WEB);
    }

    @Test
    void mailboxHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, MAIL_WEB, MAIL_BOX + ".application.dto", Set.of());
    }

    @Test
    void mailboxHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, MAIL_WEB, MAIL_BOX + ".application.dto");
    }

    @Test
    void mailboxEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(MAIL_BOX + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
