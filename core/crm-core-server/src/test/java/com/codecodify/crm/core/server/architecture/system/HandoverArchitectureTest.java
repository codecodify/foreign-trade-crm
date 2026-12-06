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

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.ROOT;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.allowedDependencies;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.productionClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** 员工离职一键交接子域的 DDD 分层、Web 包结构与依赖边界约束。 */
class HandoverArchitectureTest {

    private static final String HANDOVER = ROOT + ".modules.system.handover";
    private static final String HANDOVER_WEB = HANDOVER + ".adapter.web";
    private static final String CONTRACTS = ROOT + ".modules.system.api.handover";
    private static final String SYSTEM_ERRORS = ROOT + ".modules.system.SystemErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void handoverTypesBelongToAdapterOrApplicationLayers() {
        classes().that().resideInAPackage(HANDOVER + "..")
                .should().resideInAnyPackage(HANDOVER + ".adapter..", HANDOVER + ".application..")
                .check(PRODUCTION);
    }

    @Test
    void handoverApplicationDependsOnlyOnSystemApiAndTransactionSupport() {
        classes().that().resideInAPackage(HANDOVER + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                HANDOVER + ".application",
                                ROOT + ".modules.system.api",
                                "org.springframework.stereotype",
                                "org.springframework.transaction.annotation",
                                "lombok"),
                        Set.of(SYSTEM_ERRORS,
                                ROOT + ".modules.system.support.transaction.SystemWriteTransactions")))
                .check(PRODUCTION);
        DddPackageRules.checkDtos(PRODUCTION, HANDOVER);
    }

    @Test
    void handoverAdaptersOnlyUseTheApplicationServiceAndDtos() {
        classes().that().resideInAPackage(HANDOVER + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                ROOT + ".modules.system.api",
                                HANDOVER + ".adapter",
                                HANDOVER + ".application.dto",
                                WebPackageRules.SUPPORT_BINDING,
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson",
                                "lombok"),
                        Set.of(HANDOVER + ".application.UserHandoverService")))
                .check(PRODUCTION);
    }

    @Test
    void handoverPublicContractOnlyContainsPureCapabilityTypes() {
        classes().that().resideInAPackage(CONTRACTS + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", CONTRACTS), Set.of()))
                .check(PRODUCTION);
        classes().that().resideInAPackage(CONTRACTS + "..").and().areTopLevelClasses()
                .should().bePublic().andShould(new ArchCondition<JavaClass>("只定义接口、record 数据或枚举") {
                    @Override
                    public void check(JavaClass type, ConditionEvents events) {
                        events.add(new SimpleConditionEvent(type,
                                type.isInterface() || type.isRecord() || type.isEnum(),
                                type.getName() + " 不得在公开接口包中承载实现"));
                    }
                }).check(PRODUCTION);
    }

    @Test
    void handoverEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(HANDOVER + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }

    @Test
    void handoverWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, HANDOVER_WEB);
        WebPackageRules.checkModels(PRODUCTION, HANDOVER_WEB, HANDOVER + ".application.dto", Set.of());
    }
}
