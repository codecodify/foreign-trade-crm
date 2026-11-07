package com.codecodify.crm.core.server.architecture.system;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.server.architecture.DddPackageRules;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.apache.ibatis.annotations.Mapper;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.ROOT;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.allowedDependencies;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.productionClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** 角色/权限的 DDD、协议职责与依赖边界；本阶段只读加载 + 公开 API 适配，无 CRUD。 */
class RoleArchitectureTest {
    private static final String ROLE = ROOT + ".modules.system.role";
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
                                "org.springframework.stereotype", "org.springframework.transaction.annotation"),
                        Set.of(SYSTEM_ERRORS))).check(PRODUCTION);
    }

    @Test
    void roleAdaptersOnlyUseApplicationEntrypointsAndContracts() {
        classes().that().resideInAPackage(ROLE + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".modules.system.api.role", ROLE + ".adapter",
                                "org.springframework.stereotype"),
                        Set.of(ROLE + ".application.RolePermissionService"))).check(PRODUCTION);
    }

    @Test
    void permissionApiAdapterOnlyReadsTheCurrentUserSnapshot() {
        classes().that().resideInAPackage(PERMISSION + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".modules.system.api.auth", ROOT + ".modules.system.api.role",
                                PERMISSION, "org.springframework.stereotype"),
                        Set.of())).check(PRODUCTION);
    }

    @Test
    void roleInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(ROLE + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", ROLE + ".infrastructure", ROLE + ".application.dto",
                                ROLE + ".application.port", "org.springframework.stereotype",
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
