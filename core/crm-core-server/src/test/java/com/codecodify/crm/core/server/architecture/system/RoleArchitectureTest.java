package com.codecodify.crm.core.server.architecture.system;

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

/** 角色与权限子域的 DDD 分层、Web 包结构与依赖边界；管理接口在 web 包，权限复核走应用服务。 */
class RoleArchitectureTest {
    private static final String ROLE = ROOT + ".modules.system.role";
    private static final String ROLE_WEB = ROLE + ".adapter.web";
    private static final String PERMISSION = ROOT + ".modules.system.permission";
    private static final String SYSTEM_ERRORS = ROOT + ".modules.system.SystemErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void roleTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(ROLE + "..")
                .should().resideInAnyPackage(ROLE + ".adapter..", ROLE + ".application..",
                        ROLE + ".domain..", ROLE + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void roleApplicationDependsOnlyOnPortsAndFramework() {
        classes().that().resideInAPackage(ROLE + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", ROLE + ".application",
                                ROOT + ".modules.system.user.application",
                                ROOT + ".modules.system.support.audit",
                                ROOT + ".modules.system.support.status",
                                "org.springframework.stereotype", "org.springframework.transaction.annotation",
                                "org.springframework.dao", "org.springframework.security.access", "lombok"),
                        Set.of(SYSTEM_ERRORS,
                                ROOT + ".modules.system.support.transaction.SystemWriteTransactions",
                                ROOT + ".modules.system.auth.application.port.InitialAdminGuard",
                                ROOT + ".modules.system.api.dept.DeptApi",
                                ROOT + ".modules.system.dept.application.port.DeptDeleteGuard"))).check(PRODUCTION);
    }

    @Test
    void roleApiAdapterOnlyUsesThePermissionService() {
        classes().that().resideInAPackage(ROLE + ".adapter.api..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".modules.system.api.role", ROLE + ".adapter.api",
                                "org.springframework.stereotype", "lombok"),
                        Set.of(ROLE + ".application.RolePermissionService"))).check(PRODUCTION);
    }

    @Test
    void roleWebUsesApplicationServicesAndHttpTypes() {
        classes().that().resideInAPackage(ROLE_WEB + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", ROLE_WEB, ROLE + ".application.dto",
                                ROOT + ".modules.system.support.web.binding",
                                ROOT + ".modules.system.support.web.response",
                                "org.springframework.stereotype", "org.springframework.web",
                                "org.springframework.security.access.prepost", "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(ROLE + ".application.RoleManagementService",
                                WebPackageRules.STRICT_INTEGER_DESERIALIZER))).check(PRODUCTION);
    }

    @Test
    void permissionApiAdapterOnlyReadsTheCurrentUserSnapshot() {
        classes().that().resideInAPackage(PERMISSION + ".adapter.api..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".modules.system.api.auth", ROOT + ".modules.system.api.role",
                                PERMISSION + ".adapter.api", "org.springframework.stereotype", "lombok"),
                        Set.of())).check(PRODUCTION);
    }

    @Test
    void permissionWebCallsUserRoleAssignment() {
        classes().that().resideInAPackage(PERMISSION + ".adapter.web..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", PERMISSION + ".adapter.web",
                                ROOT + ".modules.system.api.auth",
                                ROLE + ".application.dto",
                                ROOT + ".modules.system.support.web.binding",
                                ROOT + ".modules.system.support.web.response",
                                ROLE_WEB + ".response",
                                "org.springframework.stereotype", "org.springframework.web",
                                "org.springframework.security.access.prepost", "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(ROLE + ".application.UserRoleService"))).check(PRODUCTION);
    }

    @Test
    void roleWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, ROLE_WEB);
        WebPackageRules.checkModels(PRODUCTION, ROLE_WEB, ROLE + ".application.dto", Set.of());
        WebPackageRules.checkBinding(PRODUCTION, ROLE_WEB, ROLE + ".application.dto");
    }

    @Test
    void roleInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(ROLE + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", ROLE + ".infrastructure", ROLE + ".application.dto",
                                ROLE + ".application.port", ROOT + ".modules.system.support.persistence",
                                "org.springframework.stereotype",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of())).check(PRODUCTION);
    }

    @Test
    void roleApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, ROLE);
    }

    @Test
    void roleApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, ROLE);
    }

    @Test
    void roleInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, ROLE, Set.of(ROLE + ".infrastructure.persistence"));
    }

    @Test
    void roleEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(ROLE + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
