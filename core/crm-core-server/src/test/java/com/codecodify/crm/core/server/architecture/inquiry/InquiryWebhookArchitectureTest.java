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
 * 询盘公共 Webhook 接入渠道子域（webhook）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class InquiryWebhookArchitectureTest {

    private static final String WEBHOOK = ROOT + ".modules.inquiry.webhook";
    private static final String WEBHOOK_WEB = WEBHOOK + ".adapter.web";
    private static final String INQUIRY_ERRORS = ROOT + ".modules.inquiry.InquiryErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void webhookDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(WEBHOOK + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", WEBHOOK + ".domain"),
                        Set.of(INQUIRY_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void webhookApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(WEBHOOK + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", "javax.crypto", ROOT + ".common",
                                WEBHOOK + ".application",
                                WEBHOOK + ".domain",
                                ROOT + ".modules.product.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.inquiry.support.audit",
                                ROOT + ".modules.inquiry.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "tools.jackson",
                                "lombok"),
                        Set.of(INQUIRY_ERRORS,
                                ROOT + ".modules.inquiry.inbox.application.InquiryApplicationService",
                                ROOT + ".modules.inquiry.inbox.application.dto.InquiryCreateCommand")))
                .check(PRODUCTION);
    }

    @Test
    void webhookAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(WEBHOOK + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                WEBHOOK + ".adapter",
                                WEBHOOK + ".application.dto",
                                ROOT + ".modules.inquiry.support.web.binding",
                                ROOT + ".modules.inquiry.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.annotation.security",
                                "jakarta.servlet.http",
                                "jakarta.validation",
                                "tools.jackson",
                                "lombok"),
                        Set.of(INQUIRY_ERRORS,
                                WEBHOOK + ".application.InquiryWebhookChannelService",
                                WEBHOOK + ".application.InquiryWebhookIngestService")))
                .check(PRODUCTION);
    }

    @Test
    void webhookInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(WEBHOOK + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                WEBHOOK + ".infrastructure",
                                WEBHOOK + ".domain",
                                WEBHOOK + ".application.dto",
                                WEBHOOK + ".application.port",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void webhookApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, WEBHOOK);
    }

    @Test
    void webhookApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, WEBHOOK);
    }

    @Test
    void webhookInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, WEBHOOK, Set.of(WEBHOOK + ".infrastructure.persistence"));
    }

    @Test
    void webhookDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, WEBHOOK, Set.of(INQUIRY_ERRORS));
    }

    @Test
    void webhookRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, WEBHOOK, Set.of(INQUIRY_ERRORS));
    }

    @Test
    void webhookTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(WEBHOOK + "..")
                .should().resideInAnyPackage(WEBHOOK + ".adapter..", WEBHOOK + ".application..",
                        WEBHOOK + ".domain..", WEBHOOK + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void webhookWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, WEBHOOK_WEB);
    }

    @Test
    void webhookHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, WEBHOOK_WEB, WEBHOOK + ".application.dto", Set.of());
    }

    @Test
    void webhookHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, WEBHOOK_WEB, WEBHOOK + ".application.dto");
    }

    @Test
    void webhookEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(WEBHOOK + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
