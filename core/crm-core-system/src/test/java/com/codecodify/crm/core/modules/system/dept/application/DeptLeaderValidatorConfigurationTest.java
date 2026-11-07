package com.codecodify.crm.core.modules.system.dept.application;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptCreateCommand;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptLeaderValidator;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptQueryPort;
import com.codecodify.crm.core.modules.system.dept.domain.model.Dept;
import com.codecodify.crm.core.modules.system.dept.domain.repository.DeptRepository;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.Clock;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** 使用真实 Spring 构造注入验证候选选择，不连接数据库或实现用户校验。 */
@ExtendWith(MockitoExtension.class)
class DeptLeaderValidatorConfigurationTest {

    @Mock DeptRepository repository;
    @Mock DeptQueryPort queries;
    @Mock DeptLeaderValidator first;
    @Mock DeptLeaderValidator second;

    @Test
    void missingValidatorRemainsOptionalAtStartupAndDuringCreation() {
        try (var context = context()) {
            context.refresh();
            createWithLeader(context);
        }
    }

    @Test
    void soleValidatorIsSelectedAndInvoked() {
        try (var context = context()) {
            register(context, "leader", first, false);
            context.refresh();
            verifyNoInteractions(first);
            createWithLeader(context);
            verify(first).validate(42L);
        }
    }

    @Test
    void uniquePrimaryIsSelectedWithoutInvokingTheOtherCandidate() {
        try (var context = context()) {
            register(context, "defaultLeader", first, false);
            register(context, "preferredLeader", second, true);
            context.refresh();
            createWithLeader(context);
            verify(second).validate(42L);
            verifyNoInteractions(first);
        }
    }

    @Test
    void ambiguousCandidatesFailBeforeTheContextStartsOrBusinessIoOccurs() {
        try (var context = context()) {
            register(context, "firstLeader", first, false);
            register(context, "secondLeader", second, false);
            assertThatThrownBy(context::refresh)
                    .hasRootCauseInstanceOf(NoUniqueBeanDefinitionException.class);
            assertThat(context.isActive()).isFalse();
            verifyNoInteractions(repository, queries, first, second);
        }
    }

    @Test
    void multiplePrimariesFailBeforeTheContextStartsOrBusinessIoOccurs() {
        try (var context = context()) {
            register(context, "firstLeader", first, true);
            register(context, "secondLeader", second, true);
            assertThatThrownBy(context::refresh)
                    .hasRootCauseInstanceOf(NoUniqueBeanDefinitionException.class);
            assertThat(context.isActive()).isFalse();
            verifyNoInteractions(repository, queries, first, second);
        }
    }

    private AnnotationConfigApplicationContext context() {
        var context = new AnnotationConfigApplicationContext();
        context.registerBean(DeptRepository.class, () -> repository);
        context.registerBean(DeptQueryPort.class, () -> queries);
        context.registerBean(Clock.class, Clock::systemUTC);
        context.registerBean(AuditOperatorResolver.class, () -> () -> 0L);
        context.registerBean(com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions.class,
                com.codecodify.crm.testing.system.DirectSystemTransactions::stub);
        context.registerBean(DeptApplicationService.class);
        return context;
    }

    private void register(AnnotationConfigApplicationContext context, String name,
                          DeptLeaderValidator validator, boolean primary) {
        context.registerBean(name, DeptLeaderValidator.class, () -> validator,
                definition -> definition.setPrimary(primary));
    }

    private void createWithLeader(AnnotationConfigApplicationContext context) {
        when(repository.lockById(100L)).thenReturn(Optional.of(
                Dept.restore(100L, 0L, "0", "总公司", null, 0, 0)));
        when(repository.create(any(), anyLong(), any())).thenReturn(105L);
        long id = context.getBean(DeptApplicationService.class)
                .createDept(new DeptCreateCommand("研发部", 100L, 42L, 0, 0));
        assertThat(id).isEqualTo(105L);
        verify(repository).create(any(), anyLong(), any());
    }
}
