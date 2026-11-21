package com.codecodify.crm.core.server.architecture.system;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.server.architecture.DddPackageRules;
import com.codecodify.crm.core.server.architecture.WebPackageRules;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.apache.ibatis.annotations.Mapper;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.ROOT;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.allowedDependencies;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** 认证子域的 DDD 分层、Web 包结构、依赖边界以及 security 适配包约束。 */
class AuthArchitectureTest {
    private static final String AUTH = ROOT + ".modules.system.auth";
    private static final String AUTH_WEB = AUTH + ".adapter.web";
    private static final String SECURITY = ROOT + ".modules.system.security";
    private static final String SYSTEM_ERRORS = ROOT + ".modules.system.SystemErrorCodes";
    private static final JavaClasses PRODUCTION = com.codecodify.crm.core.server.architecture
            .ArchitectureTestSupport.productionClasses();

    @Test
    void authTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(AUTH + "..")
                .should().resideInAnyPackage(AUTH + ".adapter..", AUTH + ".application..",
                        AUTH + ".domain..", AUTH + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void authApplicationDependsOnlyOnDomainPortsAndFramework() {
        classes().that().resideInAPackage(AUTH + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", AUTH + ".application", ROOT + ".modules.system.api.auth",
                                ROOT + ".modules.system.role.application", ROOT + ".modules.system.user.application",
                                ROOT + ".modules.system.support.audit", ROOT + ".modules.system.support.status",
                                "org.springframework.stereotype", "org.springframework.transaction.annotation",
                                "org.springframework.beans.factory", "org.springframework.security.crypto",
                                "org.springframework.util", "org.springframework.boot.context.properties", "lombok"),
                        Set.of(SYSTEM_ERRORS,
                                ROOT + ".modules.system.support.password.BcryptPasswordInput",
                                ROOT + ".modules.system.support.transaction.SystemWriteTransactions"))).check(PRODUCTION);
    }

    @Test
    void authAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(AUTH + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", ROOT + ".modules.system.api.auth", AUTH + ".adapter",
                                AUTH + ".application.dto", "org.springframework.stereotype", "org.springframework.web",
                                "org.springframework.security.access.prepost", "org.springframework.http",
                                "jakarta.annotation.security", "jakarta.validation", "jakarta.servlet", "lombok"),
                        Set.of(SYSTEM_ERRORS, AUTH + ".application.AuthApplicationService",
                                "org.springframework.dao.DataAccessException",
                                "org.springframework.transaction.TransactionException"))).check(PRODUCTION);
    }

    @Test
    void authInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(AUTH + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", AUTH + ".infrastructure", AUTH + ".application.dto",
                                AUTH + ".application.port", ROOT + ".modules.system.user.application.port",
                                ROOT + ".modules.system.support.persistence",
                                "org.springframework.stereotype", "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of())).check(PRODUCTION);
    }

    @Test
    void authApplicationDtosRemainPureJava() {
        classes().that().resideInAPackage(AUTH + ".application.dto..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", AUTH + ".application.dto",
                                ROOT + ".modules.system.api.auth"), Set.of()))
                .allowEmptyShould(true).check(PRODUCTION);
    }

    @Test
    void authApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, AUTH);
    }

    @Test
    void authInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, AUTH, Set.of(AUTH + ".infrastructure.persistence"));
    }

    @Test
    void securityPackageAdaptsFrameworkWithoutReachingInfrastructure() {
        classes().that().resideInAPackage(SECURITY + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", SECURITY, ROOT + ".modules.system.api.auth",
                                ROOT + ".modules.system.api.role", AUTH + ".application", AUTH + ".application.dto",
                                "org.springframework.security", "org.springframework.web", "org.springframework.http",
                                "org.springframework.core", "org.springframework.dao", "org.springframework.stereotype",
                                "jakarta.servlet", "tools.jackson", "lombok"),
                        Set.of("org.springframework.transaction.TransactionException"))).check(PRODUCTION);
    }

    @Test
    void authWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, AUTH_WEB);
        WebPackageRules.checkModels(PRODUCTION, AUTH_WEB, AUTH + ".application.dto",
                Set.of(LoginUser.class.getName()));
    }

    @Test
    void authEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(AUTH + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
