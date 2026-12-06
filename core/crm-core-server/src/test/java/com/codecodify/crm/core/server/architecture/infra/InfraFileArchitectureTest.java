package com.codecodify.crm.core.server.architecture.infra;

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
 * Infra 文件存储与业务附件子域（file）的 DDD 四层结构、Web 包规范与依赖边界检查。
 */
class InfraFileArchitectureTest {

    private static final String INFRA_FILE = ROOT + ".modules.infra.file";
    private static final String INFRA_WEB = INFRA_FILE + ".adapter.web";
    private static final String INFRA_ERRORS = ROOT + ".modules.infra.InfraErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void fileDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(INFRA_FILE + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", INFRA_FILE + ".domain"),
                        Set.of(INFRA_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void fileApplicationDependsOnlyOnDomainPortsAndApis() {
        classes().that().resideInAPackage(INFRA_FILE + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                INFRA_FILE + ".application",
                                INFRA_FILE + ".domain",
                                ROOT + ".modules.infra.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.infra.support.audit",
                                ROOT + ".modules.infra.support.transaction",
                                "org.springframework.beans.factory.annotation",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "org.springframework.security.access",
                                "lombok"),
                        Set.of(INFRA_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void fileAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(INFRA_FILE + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.infra.api",
                                INFRA_FILE + ".adapter",
                                INFRA_FILE + ".application.dto",
                                ROOT + ".modules.infra.support.web.binding",
                                ROOT + ".modules.infra.support.web.response",
                                "org.springframework.core.io",
                                "org.springframework.http",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "jakarta.validation",
                                "lombok"),
                        Set.of(INFRA_ERRORS, INFRA_FILE + ".application.FileStorageService")))
                .check(PRODUCTION);
    }

    @Test
    void fileInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(INFRA_FILE + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                INFRA_FILE + ".infrastructure",
                                INFRA_FILE + ".domain",
                                INFRA_FILE + ".application.dto",
                                INFRA_FILE + ".application.port",
                                "org.springframework.beans.factory.annotation",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of(INFRA_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void fileApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, INFRA_FILE);
    }

    @Test
    void fileApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, INFRA_FILE);
    }

    @Test
    void fileInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, INFRA_FILE,
                Set.of(INFRA_FILE + ".infrastructure.persistence", INFRA_FILE + ".infrastructure.storage"));
    }

    @Test
    void fileDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, INFRA_FILE, Set.of(INFRA_ERRORS));
    }

    @Test
    void fileRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, INFRA_FILE, Set.of(INFRA_ERRORS));
    }

    @Test
    void fileTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(INFRA_FILE + "..")
                .should().resideInAnyPackage(INFRA_FILE + ".adapter..", INFRA_FILE + ".application..",
                        INFRA_FILE + ".domain..", INFRA_FILE + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void fileWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, INFRA_WEB);
    }

    @Test
    void fileHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, INFRA_WEB, INFRA_FILE + ".application.dto", Set.of());
    }

    @Test
    void fileHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, INFRA_WEB, INFRA_FILE + ".application.dto");
    }

    @Test
    void fileEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(INFRA_FILE + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
