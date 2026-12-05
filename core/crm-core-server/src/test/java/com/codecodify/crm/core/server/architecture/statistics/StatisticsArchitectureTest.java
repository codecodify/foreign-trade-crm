package com.codecodify.crm.core.server.architecture.statistics;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.server.architecture.DddPackageRules;
import com.codecodify.crm.core.server.architecture.WebPackageRules;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.ROOT;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.allowedDependencies;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.productionClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

/**
 * 基础看板子域（dashboard）的分层结构、Web 包规范与依赖边界检查。
 * 看板没有自己的业务表与 Mapper，这里额外守住它不触碰任何业务域的持久化类型或 SQL 注解。
 */
class StatisticsArchitectureTest {

    private static final String STATISTICS = ROOT + ".modules.statistics";
    private static final String DASHBOARD = STATISTICS + ".dashboard";
    private static final String DASHBOARD_WEB = DASHBOARD + ".adapter.web";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void dashboardApplicationDependsOnlyOnDtosAndBusinessApis() {
        classes().that().resideInAPackage(DASHBOARD + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                DASHBOARD + ".application",
                                ROOT + ".modules.inquiry.api",
                                ROOT + ".modules.opportunity.api",
                                ROOT + ".modules.order.api",
                                ROOT + ".modules.receipt.api",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.activity.api",
                                ROOT + ".modules.system.api",
                                "org.springframework.stereotype",
                                "org.springframework.security.access",
                                "lombok"),
                        Set.of()))
                .check(PRODUCTION);
    }

    @Test
    void dashboardAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(DASHBOARD + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                DASHBOARD + ".adapter",
                                DASHBOARD + ".application.dto",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(DASHBOARD + ".application.DashboardApplicationService")))
                .check(PRODUCTION);
    }

    @Test
    void dashboardApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, DASHBOARD);
    }

    @Test
    void statisticsTypesBelongToAdapterOrApplicationLayers() {
        classes().that().resideInAPackage(STATISTICS + "..")
                .should().resideInAnyPackage(STATISTICS, DASHBOARD + ".adapter..", DASHBOARD + ".application..")
                .check(PRODUCTION);
    }

    @Test
    void dashboardWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, DASHBOARD_WEB);
    }

    @Test
    void dashboardHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, DASHBOARD_WEB, DASHBOARD + ".application.dto", Set.of());
    }

    @Test
    void dashboardEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(DASHBOARD + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }

    @Test
    void statisticsNeverTouchesPersistenceOrSqlAnnotations() {
        // 看板只能通过各业务域的只读 API 取数，不得直接访问业务表或持久化类型。
        noClasses().that().resideInAPackage(STATISTICS + "..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        ROOT + "..infrastructure.persistence..", ROOT + "..domain.repository..",
                        "com.baomidou..", "org.apache.ibatis..")
                .check(PRODUCTION);
        noMethods().that().areDeclaredInClassesThat().resideInAPackage(STATISTICS + "..")
                .should().beAnnotatedWith(Select.class)
                .orShould().beAnnotatedWith(Update.class)
                .orShould().beAnnotatedWith(Insert.class)
                .orShould().beAnnotatedWith(Delete.class)
                .check(PRODUCTION);
    }
}
