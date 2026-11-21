package com.codecodify.crm.core.server.architecture.customer;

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

/**
 * 转移、合并与协作子域（transfer）的 DDD 结构、Web 包规范与依赖边界检查。
 */
class TransferArchitectureTest {

    private static final String TRANSFER = ROOT + ".modules.customer.transfer";
    private static final String TRANSFER_WEB = TRANSFER + ".adapter.web";
    private static final String PROFILE = ROOT + ".modules.customer.profile";
    private static final String POOL = ROOT + ".modules.customer.pool";
    private static final String CUSTOMER_ERRORS = ROOT + ".modules.customer.CustomerErrorCodes";
    private static final JavaClasses PRODUCTION = productionClasses();

    @Test
    void transferApplicationDependsOnlyOnDomainPortsAndCustomerSystemApis() {
        classes().that().resideInAPackage(TRANSFER + ".application..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                TRANSFER + ".application",
                                PROFILE + ".domain",
                                PROFILE + ".application.dto",
                                PROFILE + ".application.port",
                                POOL + ".domain",
                                POOL + ".application.port",
                                ROOT + ".modules.customer.api",
                                ROOT + ".modules.system.api",
                                ROOT + ".modules.customer.support.audit",
                                ROOT + ".modules.customer.support.transaction",
                                "org.springframework.stereotype",
                                "org.springframework.security.access",
                                "lombok"),
                        Set.of(CUSTOMER_ERRORS)))
                .check(PRODUCTION);
    }

    @Test
    void transferAdaptersOnlyUseApplicationEntrypointsAndDtos() {
        classes().that().resideInAPackage(TRANSFER + ".adapter..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common",
                                TRANSFER + ".adapter",
                                TRANSFER + ".application.dto",
                                ROOT + ".modules.customer.support.web.binding",
                                ROOT + ".modules.customer.support.web.response",
                                "org.springframework.stereotype",
                                "org.springframework.web",
                                "org.springframework.security.access.prepost",
                                "jakarta.validation",
                                "tools.jackson", "lombok"),
                        Set.of(CUSTOMER_ERRORS,
                                TRANSFER + ".application.CustomerTeamService",
                                TRANSFER + ".application.CustomerTransferService",
                                TRANSFER + ".application.CustomerMergeService")))
                .check(PRODUCTION);
    }

    @Test
    void transferApplicationDtosRemainPureJava() {
        DddPackageRules.checkDtos(PRODUCTION, TRANSFER);
    }

    @Test
    void transferTypesBelongToAdapterOrApplicationLayers() {
        classes().that().resideInAPackage(TRANSFER + "..")
                .should().resideInAnyPackage(TRANSFER + ".adapter..", TRANSFER + ".application..")
                .check(PRODUCTION);
    }

    @Test
    void transferWebTypesFollowTheirProtocolResponsibilities() {
        WebPackageRules.checkLayout(PRODUCTION, TRANSFER_WEB);
    }

    @Test
    void transferHttpModelsOnlyUseDtosAndProtocolSupport() {
        WebPackageRules.checkModels(PRODUCTION, TRANSFER_WEB, TRANSFER + ".application.dto", Set.of());
    }

    @Test
    void transferEntrypointsDoNotDependOnMappers() {
        var entrypoints = noClasses().that().resideInAPackage(TRANSFER + ".adapter..");
        entrypoints.should().dependOnClassesThat().areAssignableTo(BaseMapper.class).check(PRODUCTION);
        entrypoints.should().dependOnClassesThat().areAnnotatedWith(Mapper.class).check(PRODUCTION);
    }
}
