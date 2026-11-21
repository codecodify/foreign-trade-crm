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

/** 数据权限子域的 DDD 四层结构、端口隔离与依赖边界约束。 */
class DataPermissionArchitectureTest {

    private static final String DATA_PERMISSION = ROOT + ".modules.system.datapermission";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void dataPermissionTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(DATA_PERMISSION + "..")
                .should().resideInAnyPackage(DATA_PERMISSION + ".adapter..", DATA_PERMISSION + ".application..",
                        DATA_PERMISSION + ".domain..", DATA_PERMISSION + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void dataPermissionApplicationDependsOnlyOnPortsAndApis() {
        classes().that().resideInAPackage(DATA_PERMISSION + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", DATA_PERMISSION + ".application",
                                ROOT + ".modules.system.api.auth", ROOT + ".modules.system.api.dept",
                                ROOT + ".modules.system.api.user", ROOT + ".modules.system.role.application",
                                ROOT + ".modules.system.support.audit", ROOT + ".modules.system.support.status",
                                "org.springframework.stereotype", "lombok"),
                        Set.of(ROOT + ".modules.system.support.transaction.SystemWriteTransactions")))
                .check(PRODUCTION);
    }

    @Test
    void dataPermissionApiAdapterOnlyUsesApplicationServicesAndAuthAccessor() {
        classes().that().resideInAPackage(DATA_PERMISSION + ".adapter.api..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", ROOT + ".modules.system.api.auth",
                                ROOT + ".modules.system.api.datapermission", DATA_PERMISSION + ".adapter.api",
                                "org.springframework.stereotype", "org.springframework.security.access", "lombok"),
                        Set.of(DATA_PERMISSION + ".application.BizMemberService",
                                DATA_PERMISSION + ".application.DataScopeResolver",
                                DATA_PERMISSION + ".application.SystemExecutionContext",
                                DATA_PERMISSION + ".application.dto.BizMemberItem",
                                DATA_PERMISSION + ".application.dto.ResolvedDataScope")))
                .check(PRODUCTION);
    }

    @Test
    void dataPermissionInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(DATA_PERMISSION + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", DATA_PERMISSION + ".infrastructure",
                                DATA_PERMISSION + ".application.dto", DATA_PERMISSION + ".application.port",
                                "org.springframework.stereotype", "org.springframework.dao",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of())).check(PRODUCTION);
    }

    @Test
    void dataPermissionApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, DATA_PERMISSION);
    }

    @Test
    void dataPermissionApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, DATA_PERMISSION);
    }

    @Test
    void dataPermissionInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, DATA_PERMISSION,
                Set.of(DATA_PERMISSION + ".infrastructure.persistence"));
    }

    @Test
    void dataPermissionEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(DATA_PERMISSION + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
