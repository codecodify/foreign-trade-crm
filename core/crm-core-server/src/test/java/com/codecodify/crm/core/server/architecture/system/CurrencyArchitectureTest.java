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

/** 币种与汇率子域的 DDD 分层、Web 包结构与依赖边界约束。 */
class CurrencyArchitectureTest {
    private static final String CURRENCY = ROOT + ".modules.system.currency";
    private static final String CURRENCY_WEB = CURRENCY + ".adapter.web";
    private static final String CONTRACTS = ROOT + ".modules.system.api.currency";
    private static final String SYSTEM_ERRORS = ROOT + ".modules.system.SystemErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void currencyTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(CURRENCY + "..")
                .should().resideInAnyPackage(CURRENCY + ".adapter..", CURRENCY + ".application..",
                        CURRENCY + ".domain..", CURRENCY + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void currencyDomainRemainsPureAndIndependent() {
        DddPackageRules.checkDomainModel(PRODUCTION, CURRENCY, Set.of(SYSTEM_ERRORS));
        DddPackageRules.checkRepositories(PRODUCTION, CURRENCY, Set.of(SYSTEM_ERRORS));
        DddPackageRules.checkInnerLayout(PRODUCTION, CURRENCY, Set.of(CURRENCY + ".infrastructure.persistence"));
    }

    @Test
    void currencyApplicationDependsOnlyOnDomainAndSystemSupport() {
        classes().that().resideInAPackage(CURRENCY + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", CURRENCY + ".application", CURRENCY + ".domain",
                                ROOT + ".modules.system.support.audit", "org.springframework.stereotype",
                                "org.springframework.transaction.annotation", "lombok"),
                        Set.of(SYSTEM_ERRORS, ROOT + ".modules.system.support.transaction.SystemWriteTransactions")))
                .check(PRODUCTION);
        DddPackageRules.checkDtos(PRODUCTION, CURRENCY);
    }

    @Test
    void currencyAdaptersOnlyUseTheApplicationServiceAndDtos() {
        classes().that().resideInAPackage(CURRENCY + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", CONTRACTS, CURRENCY + ".adapter", CURRENCY + ".application.dto",
                                "org.springframework.stereotype", "org.springframework.web",
                                "org.springframework.security.access.prepost", "jakarta.validation", "lombok"),
                        Set.of(CURRENCY + ".application.CurrencyConfigService")))
                .check(PRODUCTION);
    }

    @Test
    void currencyInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(CURRENCY + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", CURRENCY + ".infrastructure", CURRENCY + ".domain",
                                "org.springframework.stereotype", "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void currencyPublicContractOnlyContainsPureCapabilityTypes() {
        classes().that().resideInAPackage(CONTRACTS + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", CONTRACTS), Set.of()))
                .check(PRODUCTION);
        classes().that().resideInAPackage(CONTRACTS + "..").and().areTopLevelClasses()
                .should().bePublic().andShould(new ArchCondition<JavaClass>("只定义接口或 record 数据") {
                    @Override
                    public void check(JavaClass type, ConditionEvents events) {
                        events.add(new SimpleConditionEvent(type,
                                type.isInterface() || type.isRecord(),
                                type.getName() + " 不得在公开接口包中承载实现"));
                    }
                }).check(PRODUCTION);
    }

    @Test
    void currencyEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(CURRENCY + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }

    @Test
    void currencyWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, CURRENCY_WEB);
        WebPackageRules.checkModels(PRODUCTION, CURRENCY_WEB, CURRENCY + ".application.dto", Set.of());
        WebPackageRules.checkBinding(PRODUCTION, CURRENCY_WEB, CURRENCY + ".application.dto");
    }
}
