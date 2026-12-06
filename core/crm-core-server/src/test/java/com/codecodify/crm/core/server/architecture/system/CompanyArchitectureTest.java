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

/** 企业抬头与收款银行账户子域的 DDD 分层、Web 包结构与依赖边界约束。 */
class CompanyArchitectureTest {
    private static final String COMPANY = ROOT + ".modules.system.company";
    private static final String COMPANY_WEB = COMPANY + ".adapter.web";
    private static final String CONTRACTS = ROOT + ".modules.system.api.company";
    private static final String SYSTEM_ERRORS = ROOT + ".modules.system.SystemErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void companyTypesBelongToTheFourDddLayers() {
        classes().that().resideInAPackage(COMPANY + "..")
                .should().resideInAnyPackage(COMPANY + ".adapter..", COMPANY + ".application..",
                        COMPANY + ".domain..", COMPANY + ".infrastructure..")
                .check(PRODUCTION);
    }

    @Test
    void companyDomainRemainsPureAndIndependent() {
        DddPackageRules.checkDomainModel(PRODUCTION, COMPANY, Set.of(SYSTEM_ERRORS));
        DddPackageRules.checkRepositories(PRODUCTION, COMPANY, Set.of(SYSTEM_ERRORS));
        DddPackageRules.checkInnerLayout(PRODUCTION, COMPANY, Set.of(COMPANY + ".infrastructure.persistence"));
    }

    @Test
    void companyApplicationDependsOnlyOnDomainAndSystemSupport() {
        classes().that().resideInAPackage(COMPANY + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", COMPANY + ".application", COMPANY + ".domain",
                                ROOT + ".modules.system.support.audit", "org.springframework.stereotype",
                                "org.springframework.transaction.annotation", "lombok"),
                        Set.of(SYSTEM_ERRORS, ROOT + ".modules.system.support.transaction.SystemWriteTransactions")))
                .check(PRODUCTION);
        DddPackageRules.checkDtos(PRODUCTION, COMPANY);
    }

    @Test
    void companyAdaptersOnlyUseTheApplicationServiceAndDtos() {
        classes().that().resideInAPackage(COMPANY + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", CONTRACTS, COMPANY + ".adapter", COMPANY + ".application.dto",
                                WebPackageRules.SUPPORT_BINDING,
                                "org.springframework.stereotype", "org.springframework.web",
                                "org.springframework.security.access.prepost", "jakarta.validation", "lombok"),
                        Set.of(COMPANY + ".application.CompanyProfileService")))
                .check(PRODUCTION);
    }

    @Test
    void companyInfrastructureCannotCallApplicationServicesOrAdapters() {
        classes().that().resideInAPackage(COMPANY + ".infrastructure..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", COMPANY + ".infrastructure", COMPANY + ".domain",
                                "org.springframework.stereotype", "com.baomidou", "org.apache.ibatis", "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void companyPublicContractOnlyContainsPureCapabilityTypes() {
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
    void companyEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(COMPANY + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }

    @Test
    void companyWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, COMPANY_WEB);
        WebPackageRules.checkModels(PRODUCTION, COMPANY_WEB, COMPANY + ".application.dto", Set.of());
        WebPackageRules.checkBinding(PRODUCTION, COMPANY_WEB, COMPANY + ".application.dto");
    }
}
