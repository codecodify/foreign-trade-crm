package com.codecodify.crm.core.server.architecture.system;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.api.sensitive.Sensitive;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import com.codecodify.crm.core.server.architecture.DddPackageRules;
import com.codecodify.crm.core.server.architecture.WebPackageRules;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.apache.ibatis.annotations.Mapper;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.*;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** 用户子域的 DDD 分层、Web 包结构与依赖边界约束。 */
class UserArchitectureTest {
    private static final String USER = ROOT + ".modules.system.user";
    private static final String USER_WEB = USER + ".adapter.web";
    private static final String SYSTEM_ERRORS = ROOT + ".modules.system.SystemErrorCodes";
    /** 用户子域对 dept 的协作仅限于这两个 System 内部扩展接口，禁止反向依赖部门应用服务或持久化层。 */
    private static final String DEPT_LEADER_VALIDATOR = ROOT + ".modules.system.dept.application.port.DeptLeaderValidator";
    private static final String DEPT_DELETE_GUARD = ROOT + ".modules.system.dept.application.port.DeptDeleteGuard";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void userDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(USER + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", USER + ".domain"),
                        Set.of(SYSTEM_ERRORS))).check(PRODUCTION);
    }

    @Test
    void userApplicationDependsOnlyOnDomainAndPorts() {
        classes().that().resideInAPackage(USER + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", USER + ".application", USER + ".domain",
                                ROOT + ".modules.system.support.audit",
                                ROOT + ".modules.system.support.status",
                                "org.springframework.stereotype", "org.springframework.beans.factory",
                                "org.springframework.transaction.annotation", "org.springframework.boot.context",
                                "org.springframework.security.crypto", "org.springframework.dao",
                                "jakarta.validation", "lombok"),
                        Set.of(SYSTEM_ERRORS, DEPT_LEADER_VALIDATOR, DEPT_DELETE_GUARD,
                                ROOT + ".modules.system.support.password.BcryptPasswordInput",
                                ROOT + ".modules.system.support.transaction.SystemWriteTransactions",
                                ROOT + ".modules.system.auth.application.port.InitialAdminGuard",
                                ROOT + ".modules.system.role.application.port.RoleAssignmentPort"))).check(PRODUCTION);
    }

    @Test
    void userAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(USER + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", ROOT + ".modules.system.api", USER + ".adapter",
                                USER + ".application.dto",
                                ROOT + ".modules.system.support.web.binding",
                                ROOT + ".modules.system.support.web.response",
                                "org.springframework.stereotype", "org.springframework.web",
                                "org.springframework.security.access.prepost", "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(SYSTEM_ERRORS, USER + ".application.UserApplicationService",
                                USER + ".application.OnlineStatusService",
                                WebPackageRules.STRICT_INTEGER_DESERIALIZER))).check(PRODUCTION);
    }

    @Test
    void userApiAdapterDoesNotDependOnHttpOrInternalPorts() {
        classes().that().resideInAPackage(USER + ".adapter.api..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".modules.system.api.user", USER + ".adapter.api",
                                USER + ".application.dto", "org.springframework.stereotype", "lombok"),
                        Set.of(USER + ".application.UserApplicationService",
                                USER + ".application.OnlineStatusService")))
                .check(PRODUCTION);
    }

    @Test
    void userPublicContractOnlyContainsPureCapabilityTypes() {
        String contracts = ROOT + ".modules.system.api.user";
        classes().that().resideInAPackage(contracts + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", contracts), Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void userInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(USER + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", USER + ".infrastructure", USER + ".domain",
                                USER + ".application.dto",
                                ROOT + ".modules.system.support.persistence",
                                ROOT + ".modules.system.support.status",
                                "org.springframework.stereotype", "org.springframework.util",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of(USER + ".application.port.UserQueryPort"))).check(PRODUCTION);
    }

    @Test
    void userApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, USER);
    }

    @Test
    void userApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, USER);
    }

    @Test
    void userInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, USER, Set.of(USER + ".infrastructure.persistence"));
    }

    @Test
    void userDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, USER, Set.of(SYSTEM_ERRORS));
    }

    @Test
    void userRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, USER, Set.of(SYSTEM_ERRORS));
    }

    @Test
    void userTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(USER + "..")
                .should().resideInAnyPackage(USER + ".adapter..", USER + ".application..",
                        USER + ".domain..", USER + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void userWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, USER_WEB);
    }

    @Test
    void userHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, USER_WEB, USER + ".application.dto",
                Set.of(Sensitive.class.getName(), SensitiveType.class.getName()));
    }

    @Test
    void userHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, USER_WEB, USER + ".application.dto");
    }

    @Test
    void userEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(USER + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
