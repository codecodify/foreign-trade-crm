package com.codecodify.crm.core.server.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DddPackageRulesTest {
    private static final String FEATURE = "com.codecodify.crm.architecture.fixtures.ddd";
    // 仅当前规则单测显式加载示例类；实际生产架构检查排除所有 src/test 类型。
    private static final JavaClasses FIXTURES = new ClassFileImporter().importPackages(FEATURE);

    @Test
    void acceptsCoherentUsecaseAndRecursiveRolePackages() {
        assertThat(FIXTURES.stream().map(type -> type.getPackageName())).contains(
                FEATURE + ".application.usecase.registration", FEATURE + ".application.dto.command",
                FEATURE + ".application.dto.query", FEATURE + ".application.dto.view",
                FEATURE + ".application.port.query", FEATURE + ".domain.model.identity",
                FEATURE + ".domain.repository.store", FEATURE + ".infrastructure.persistence.jdbc");
        DddPackageRules.checkInnerLayout(FIXTURES, FEATURE, Set.of(FEATURE + ".infrastructure.persistence"));
    }

    @Test
    void acceptsPureContractsAndAdaptersImplementingBothSides() {
        DddPackageRules.checkDtos(FIXTURES, FEATURE);
        DddPackageRules.checkPorts(FIXTURES, FEATURE);
        DddPackageRules.checkDomainModel(FIXTURES, FEATURE, Set.of());
        DddPackageRules.checkRepositories(FIXTURES, FEATURE, Set.of());
    }

    @Test
    void missingFeatureRootFailsInsteadOfSkippingAllInnerLayers() {
        assertThatThrownBy(() -> DddPackageRules.checkInnerLayout(FIXTURES, FEATURE + ".missing",
                Set.of(FEATURE + ".missing.infrastructure.persistence")))
                .isInstanceOf(AssertionError.class).hasMessageContaining("missing");
    }
}
