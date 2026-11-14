package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.user.application.dto.CreatedUser;
import com.codecodify.crm.core.modules.system.user.application.dto.DeptFact;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand;
import com.codecodify.crm.core.modules.system.user.application.dto.UserUpdateCommand;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import com.codecodify.crm.core.modules.system.user.application.port.UserDeptPort;
import com.codecodify.crm.core.modules.system.auth.application.port.InitialAdminGuard;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserTokenPort;
import com.codecodify.crm.core.modules.system.user.domain.model.User;
import com.codecodify.crm.core.modules.system.user.domain.model.UserStatus;
import com.codecodify.crm.core.modules.system.user.domain.repository.UserRepository;
import com.codecodify.crm.testing.system.DirectSystemTransactions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 用户应用服务单元测试：加锁顺序、唯一性、密码与状态事务及引用保护。 */
@ExtendWith(MockitoExtension.class)
class UserApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-25T08:00:00Z");

    @Mock UserRepository repository;
    @Mock UserQueryPort queries;
    @Mock UserDeptPort deptPort;
    @Mock UserTokenPort tokens;
    @Mock PasswordEncoder passwordEncoder;
    @Mock AuditOperatorResolver operatorResolver;
    @Mock InitialAdminGuard initialAdminGuard;
    @Mock RoleAssignmentPort roleAssignment;

    UserApplicationService service;
    static LocalValidatorFactoryBean validator;

    @BeforeAll
    static void startValidator() {
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
    }

    @AfterAll
    static void closeValidator() {
        validator.close();
    }

    @BeforeEach
    void setUp() {
        lenient().when(operatorResolver.resolve()).thenReturn(9L);
        service = new UserApplicationService(repository, queries, deptPort, Optional.of(tokens),
                passwordEncoder, Clock.fixed(NOW, ZoneOffset.UTC), operatorResolver, new UserProfileValidator(validator), DirectSystemTransactions.stub(),
                initialAdminGuard, roleAssignment);
    }

    private static User user(long id) {
        return User.restore(id, "admin", "old-hash", "管理员", 100L, null, null,
                new User.LocalTimePair(null, null), false, 0, null);
    }

    @Test
    void createUserLocksDeptBeforeUniqueCheckAndInsert() {
        when(deptPort.lockDeptForUpdate(100L)).thenReturn(Optional.of(new DeptFact(100L, 0)));
        when(queries.existsActiveUsername("admin")).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        when(repository.create(any(), eq(9L), eq(NOW))).thenReturn(105L);

        CreatedUser created = service.createUser(new UserCreateCommand("admin", "secret1", "管理员",
                100L, null, null, null, null, null, null, null));

        assertThat(created.id()).isEqualTo(105L);
        assertThat(created.initialPassword()).isEqualTo("secret1");
        var order = inOrder(deptPort, queries, repository);
        order.verify(deptPort).lockDeptForUpdate(100L);
        order.verify(queries).existsActiveUsername("admin");
        order.verify(repository).create(any(), eq(9L), eq(NOW));
    }

    @Test
    void createUserGeneratesRandomPasswordWhenAbsent() {
        when(queries.existsActiveUsername("admin")).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        when(repository.create(any(), eq(9L), eq(NOW))).thenReturn(105L);

        CreatedUser created = service.createUser(new UserCreateCommand("admin", null, "管理员",
                null, null, null, null, null, null, null, null));

        assertThat(created.initialPassword()).hasSize(UserApplicationService.RANDOM_PASSWORD_LENGTH);
        assertThat(created.initialPassword()).matches("[A-Za-z0-9]+");
        verifyNoInteractions(deptPort);
    }

    @Test
    void createUserRejectsDisabledAndMissingDept() {
        when(deptPort.lockDeptForUpdate(101L)).thenReturn(Optional.of(new DeptFact(101L, 1)));
        assertThatThrownBy(() -> service.createUser(new UserCreateCommand("admin", "secret1", "管理员",
                101L, null, null, null, null, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DEPT_DISABLED));

        when(deptPort.lockDeptForUpdate(102L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createUser(new UserCreateCommand("admin", "secret1", "管理员",
                102L, null, null, null, null, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DEPT_NOT_FOUND));
        verify(repository, never()).create(any(), anyLong(), any());
    }

    @Test
    void createUserTranslatesUniqueIndexConflict() {
        when(queries.existsActiveUsername("admin")).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        when(repository.create(any(), eq(9L), eq(NOW))).thenThrow(new DuplicateKeyException("uk_sys_user_username"));
        assertThatThrownBy(() -> service.createUser(new UserCreateCommand("admin", "secret1", "管理员",
                null, null, null, null, null, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_USERNAME_EXISTS));
    }

    @Test
    void createUserRejectsDuplicateUsernameBeforeInsert() {
        when(queries.existsActiveUsername("admin")).thenReturn(true);
        assertThatThrownBy(() -> service.createUser(new UserCreateCommand("admin", "secret1", "管理员",
                null, null, null, null, null, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_USERNAME_EXISTS));
        verify(repository, never()).create(any(), anyLong(), any());
    }

    @Test
    void updateUserAppliesThreeStatesWithDeptLockFirst() {
        when(deptPort.lockDeptForUpdate(103L)).thenReturn(Optional.of(new DeptFact(103L, 0)));
        when(repository.lockById(105L)).thenReturn(Optional.of(user(105L)));
        when(repository.update(any(), eq(9L), eq(NOW))).thenReturn(true);

        service.updateUser(new UserUpdateCommand(105L,
                FieldChange.of("新名字"),
                FieldChange.of(103L),
                FieldChange.of(null),
                FieldChange.absent(),
                FieldChange.of(LocalTime.of(8, 30)),
                FieldChange.of(LocalTime.of(17, 30)),
                FieldChange.absent()));

        var order = inOrder(deptPort, repository);
        order.verify(deptPort).lockDeptForUpdate(103L);
        order.verify(repository).lockById(105L);
        var captor = ArgumentCaptor.forClass(User.class);
        verify(repository).update(captor.capture(), eq(9L), eq(NOW));
        User updated = captor.getValue();
        assertThat(updated.changes()).containsExactlyInAnyOrder(User.Change.NICKNAME, User.Change.DEPT_ID,
                User.Change.EMAIL, User.Change.WORK_TIME);
        assertThat(updated.deptId()).isEqualTo(103L);
        assertThat(updated.workTime().requireStart()).isEqualTo(LocalTime.of(8, 30));
    }

    @Test
    void updateUserAllowsClearingDeptWithoutDeptLock() {
        when(repository.lockById(105L)).thenReturn(Optional.of(user(105L)));
        when(repository.update(any(), eq(9L), eq(NOW))).thenReturn(true);

        service.updateUser(new UserUpdateCommand(105L,
                FieldChange.absent(),
                FieldChange.of(null),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent()));

        verifyNoInteractions(deptPort);
        var captor = ArgumentCaptor.forClass(User.class);
        verify(repository).update(captor.capture(), eq(9L), eq(NOW));
        assertThat(captor.getValue().deptId()).isNull();
    }

    @Test
    void updateUserRejectsMissingTarget() {
        when(repository.lockById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.updateUser(new UserUpdateCommand(999L,
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent())))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
    }

    @Test
    void disableUserRevokesTokensInTheSameTransaction() {
        when(repository.lockById(105L)).thenReturn(Optional.of(user(105L)));
        when(repository.update(any(), eq(9L), eq(NOW))).thenReturn(true);

        service.updateUserStatus(105L, 1);

        var order = inOrder(repository, tokens);
        order.verify(repository).lockById(105L);
        order.verify(repository).update(any(), eq(9L), eq(NOW));
        order.verify(tokens).revokeAll(105L, 9L, NOW);
    }

    @Test
    void enableUserDoesNotRevokeTokens() {
        User disabled = User.restore(105L, "admin", "old-hash", "管理员", 100L, null, null,
                new User.LocalTimePair(null, null), false, 1, null);
        when(repository.lockById(105L)).thenReturn(Optional.of(disabled));
        when(repository.update(any(), eq(9L), eq(NOW))).thenReturn(true);

        service.updateUserStatus(105L, 0);

        verify(tokens, never()).revokeAll(anyLong(), anyLong(), any());
        var captor = ArgumentCaptor.forClass(User.class);
        verify(repository).update(captor.capture(), eq(9L), eq(NOW));
        assertThat(captor.getValue().status()).isEqualTo(UserStatus.ENABLED);
    }

    @Test
    void deleteUserChecksLeaderReferenceBeforeLockingUserRow() {
        when(deptPort.hasLeaderReferenceForUpdate(105L)).thenReturn(true);
        assertThatThrownBy(() -> service.deleteUser(105L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_REFERENCED_AS_DEPT_LEADER));
        verify(repository, never()).lockById(105L);
        verify(repository, never()).delete(anyLong(), anyLong(), any());
    }

    @Test
    void deleteUserRejectsActiveTokenHolder() {
        when(deptPort.hasLeaderReferenceForUpdate(105L)).thenReturn(false);
        when(repository.lockById(105L)).thenReturn(Optional.of(user(105L)));
        when(tokens.hasActiveTokenForUpdate(105L)).thenReturn(true);
        assertThatThrownBy(() -> service.deleteUser(105L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DELETE_TOKEN_ACTIVE));
        verify(repository, never()).delete(anyLong(), anyLong(), any());
    }

    @Test
    void deleteUserTruncatesMillisAndWritesAudit() {
        when(deptPort.hasLeaderReferenceForUpdate(105L)).thenReturn(false);
        when(repository.lockById(105L)).thenReturn(Optional.of(user(105L)));
        when(repository.delete(105L, 9L, NOW)).thenReturn(true);

        service.deleteUser(105L);

        verify(repository).delete(105L, 9L, NOW);
    }

    @Test
    void updateOwnPasswordUsesOperatorIdentityOnly() {
        when(repository.lockById(9L)).thenReturn(Optional.of(user(9L)));
        when(passwordEncoder.matches("wrong", "old-hash")).thenReturn(false);
        assertThatThrownBy(() -> service.updateOwnPassword("wrong", "new-secret"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_OLD_PASSWORD_MISMATCH));

        when(passwordEncoder.matches("old", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("new-secret")).thenReturn("new-hash");
        when(repository.update(any(), eq(9L), eq(NOW))).thenReturn(true);

        service.updateOwnPassword("old", "new-secret");

        var order = inOrder(repository, tokens);
        var captor = ArgumentCaptor.forClass(User.class);
        order.verify(repository).update(captor.capture(), eq(9L), eq(NOW));
        order.verify(tokens).revokeAll(9L, 9L, NOW);
        assertThat(captor.getValue().password()).isEqualTo("new-hash");
        assertThat(captor.getValue().passwordChangeRequired()).isFalse();
    }

    @Test
    void updateOwnPasswordRejectsOverlongPassword() {
        assertThatThrownBy(() -> service.updateOwnPassword("old", "x".repeat(73)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).update(any(), anyLong(), any());
    }

    @Test
    void revokeUserTokensRequiresExistingTarget() {
        when(repository.lockById(105L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.revokeUserTokens(105L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
        verify(tokens, never()).revokeAll(anyLong(), anyLong(), any());
    }

    @Test
    void missingTokenPortKeepsQueriesAndRevokesNoOp() {
        var noTokens = new UserApplicationService(repository, queries, deptPort, Optional.empty(),
                passwordEncoder, Clock.fixed(NOW, ZoneOffset.UTC), operatorResolver, new UserProfileValidator(validator), DirectSystemTransactions.stub(),
                initialAdminGuard, roleAssignment);
        when(repository.lockById(105L)).thenReturn(Optional.of(user(105L)));
        when(repository.update(any(), eq(9L), eq(NOW))).thenReturn(true);
        noTokens.revokeUserTokens(105L);
        noTokens.updateUserStatus(105L, 1);
        // 两个用例各自锁定目标行；无会话端口时吊销为空操作。
        verify(repository, org.mockito.Mockito.times(2)).lockById(105L);
        verify(repository).update(any(), eq(9L), eq(NOW));
    }

    @Test
    void validateUsersExistRequiresEveryIdEnabled() {
        when(queries.findEnabledIds(java.util.Set.of(1L, 2L))).thenReturn(java.util.Set.of(1L));
        assertThatThrownBy(() -> service.validateUsersExist(java.util.List.of(1L, 2L)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
        service.validateUsersExist(null);
        service.validateUsersExist(java.util.List.of());
        verifyNoInteractions(repository);
    }

    @Test
    void viewQueryDefaultsKeepUserView() {
        when(queries.getUser(105L)).thenReturn(Optional.of(new UserView(105L, "admin", "管理员", 100L,
                null, null, null, null, false, 0, null, NOW)));
        assertThat(service.getUser(105L)).isPresent();
        assertThat(service.getUsers(null)).isEmpty();
        assertThat(service.getUsersByDeptIds(java.util.List.of())).isEmpty();
        verifyNoInteractions(repository);
    }

    @Test
    void invalidProfileFieldsAreRejectedBeforeCreateOrUpdateTouchesPorts() {
        for (String[] fields : new String[][]{{"not-an-email", null, null},
                {"a".repeat(64) + "@" + "b".repeat(60) + ".com", null, null},
                {null, "1".repeat(33), null}, {null, null, "备".repeat(501)}}) {
            assertThatThrownBy(() -> service.createUser(new UserCreateCommand("review", null, "员工", 100L,
                    fields[0], fields[1], null, null, null, null, fields[2])))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.updateUser(new UserUpdateCommand(1L,
                    FieldChange.absent(), FieldChange.of(100L), FieldChange.of(fields[0]), FieldChange.of(fields[1]),
                    FieldChange.absent(), FieldChange.absent(), FieldChange.of(fields[2]))))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        verifyNoInteractions(repository, queries, deptPort, passwordEncoder, tokens);
    }

    @Test
    void maximumProfileLengthsAndNullClearsRemainValid() {
        String email = "a".repeat(64) + "@" + "b".repeat(59) + ".com";
        when(repository.lockById(1L)).thenReturn(Optional.of(user(1L)));
        when(repository.update(any(), eq(9L), eq(NOW))).thenReturn(true);
        assertThat(service.updateUser(new UserUpdateCommand(1L, FieldChange.absent(), FieldChange.absent(),
                FieldChange.of(email), FieldChange.of("1".repeat(32)), FieldChange.absent(), FieldChange.absent(),
                FieldChange.of("备".repeat(500))))).isTrue();
        assertThat(service.updateUser(new UserUpdateCommand(1L, FieldChange.absent(), FieldChange.absent(),
                FieldChange.of(null), FieldChange.of(null), FieldChange.absent(), FieldChange.absent(),
                FieldChange.of(null)))).isTrue();
    }

    @Test
    void invalidNewPasswordsAreRejectedByBothJavaWriteEntrypointsBeforePortCalls() {
        for (String password : new String[]{"x", "12345", "      ", "x".repeat(73), "密".repeat(25)}) {
            assertThatThrownBy(() -> service.createUser(new UserCreateCommand("review", password, "员工", null,
                    null, null, null, null, null, null, null))).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.updateOwnPassword("old", password)).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> service.updateOwnPassword("old", null)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository, queries, deptPort, passwordEncoder, tokens);
    }

    @Test
    void validNewPasswordBoundariesAndLegacyShortOldPasswordsAreSupported() {
        when(passwordEncoder.encode(any())).thenReturn("hash");
        when(repository.create(any(), eq(9L), eq(NOW))).thenReturn(105L);
        when(repository.lockById(9L)).thenAnswer(ignored -> Optional.of(user(9L)));
        when(repository.update(any(), eq(9L), eq(NOW))).thenReturn(true);
        when(passwordEncoder.matches("x", "old-hash")).thenReturn(true);
        for (String password : new String[]{"123456", "x".repeat(72), "密".repeat(24)}) {
            assertThat(service.createUser(new UserCreateCommand("review", password, "员工", null,
                    null, null, null, null, null, null, null)).initialPassword()).isEqualTo(password);
            service.updateOwnPassword("x", password);
        }
    }

    @Test
    void missingBlankOrOverlongOldPasswordIsRejectedBeforeBcryptOrStorage() {
        for (String old : new String[]{null, "", " ", "x".repeat(73), "密".repeat(25)}) {
            assertThatThrownBy(() -> service.updateOwnPassword(old, "new-secret"))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("oldPassword");
        }
        verifyNoInteractions(repository, queries, passwordEncoder, tokens);
    }
}
