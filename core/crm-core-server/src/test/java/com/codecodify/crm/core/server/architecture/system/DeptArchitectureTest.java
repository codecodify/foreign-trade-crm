package com.codecodify.crm.core.server.architecture.system;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.server.architecture.DddPackageRules;
import com.codecodify.crm.core.server.architecture.WebPackageRules;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.apache.ibatis.annotations.Mapper;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.*;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** 部门子域的 DDD 分层、Web 包结构与依赖边界约束。 */
class DeptArchitectureTest {
    private static final String DEPT = ROOT + ".modules.system.dept";
    private static final String DEPT_WEB = DEPT + ".adapter.web";
    private static final String SYSTEM_ERRORS = ROOT + ".modules.system.SystemErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void departmentDomainRemainsPureAndIndependent() {
        classes().that().resideInAPackage(DEPT + ".domain..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", DEPT + ".domain"),
                        Set.of(SYSTEM_ERRORS))).check(PRODUCTION);
    }

    @Test
    void departmentApplicationDependsOnlyOnDomainAndPorts() {
        classes().that().resideInAPackage(DEPT + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", DEPT + ".application", DEPT + ".domain",
                                ROOT + ".modules.system.support.audit", "org.springframework.stereotype",
                                "org.springframework.beans.factory", "org.springframework.transaction.annotation", "lombok"),
                        Set.of(SYSTEM_ERRORS, ROOT + ".modules.system.support.transaction.SystemWriteTransactions"))).check(PRODUCTION);
    }

    @Test
    void departmentAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(DEPT + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", ROOT + ".modules.system.api", DEPT + ".adapter",
                                DEPT + ".application.dto",
                                ROOT + ".modules.system.support.web.binding",
                                ROOT + ".modules.system.support.web.response",
                                "org.springframework.stereotype", "org.springframework.web",
                                "org.springframework.security.access.prepost", "jakarta.validation", "tools.jackson", "lombok"),
                        Set.of(SYSTEM_ERRORS, DEPT + ".application.DeptApplicationService"))).check(PRODUCTION);
    }

    @Test
    void departmentApiAdapterDoesNotDependOnHttpOrInternalPorts() {
        classes().that().resideInAPackage(DEPT + ".adapter.api..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".modules.system.api.dept", DEPT + ".adapter.api",
                                DEPT + ".application.dto", "org.springframework.stereotype", "lombok"),
                        Set.of(DEPT + ".application.DeptApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void departmentPublicContractOnlyContainsPureCapabilityTypes() {
        String contracts = ROOT + ".modules.system.api.dept";
        classes().that().resideInAPackage(contracts + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", contracts), Set.of()))
                .check(PRODUCTION);
        classes().that().resideInAPackage(contracts + "..").and().areTopLevelClasses()
                .should().bePublic().andShould(new ArchCondition<JavaClass>("只定义接口、record 数据或协议枚举") {
                    @Override
                    public void check(JavaClass type, ConditionEvents events) {
                        events.add(new SimpleConditionEvent(type,
                                type.isInterface() || type.isRecord() || type.isEnum(),
                                type.getName() + " 不得在公开 API 包中放实现类"));
                    }
                }).check(PRODUCTION);
    }

    @Test
    void departmentInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(DEPT + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", DEPT + ".infrastructure", DEPT + ".domain",
                                DEPT + ".application.dto", ROOT + ".modules.system.support.persistence",
                                "org.springframework.stereotype", "org.springframework.util",
                                "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of(DEPT + ".application.port.DeptQueryPort",
                                ROOT + ".modules.system.user.application.dto.DeptFact",
                                ROOT + ".modules.system.user.application.port.UserDeptPort"))).check(PRODUCTION);
    }

    @Test
    void departmentApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, DEPT);
    }

    @Test
    void departmentApplicationPortsDoNotDependOnImplementations() {
        DddPackageRules.checkPorts(PRODUCTION, DEPT);
    }

    @Test
    void departmentInnerPackagesFollowTheirResponsibilities() {
        DddPackageRules.checkInnerLayout(PRODUCTION, DEPT, Set.of(DEPT + ".infrastructure.persistence"));
    }

    @Test
    void departmentDomainModelDoesNotDependOnRepositories() {
        DddPackageRules.checkDomainModel(PRODUCTION, DEPT, Set.of(SYSTEM_ERRORS));
    }

    @Test
    void departmentRepositoriesAreModelFacingContracts() {
        DddPackageRules.checkRepositories(PRODUCTION, DEPT, Set.of(SYSTEM_ERRORS));
    }

    @Test
    void departmentTreeBuilderOnlyAssemblesQueryViews() {
        classes().that().haveFullyQualifiedName(DEPT + ".application.DeptTreeBuilder")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", DEPT + ".application.dto"), Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void departmentEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(DEPT + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }

    @Test
    void departmentTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(DEPT + "..")
                .should().resideInAnyPackage(DEPT + ".adapter..", DEPT + ".application..",
                        DEPT + ".domain..", DEPT + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void departmentWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, DEPT_WEB);
    }

    @Test
    void departmentHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, DEPT_WEB, DEPT + ".application.dto", Set.of());
    }

    @Test
    void departmentHttpBindingDoesNotDependOnControllersOrHttpModels() {
        WebPackageRules.checkBinding(PRODUCTION, DEPT_WEB, DEPT + ".application.dto");
    }
}
