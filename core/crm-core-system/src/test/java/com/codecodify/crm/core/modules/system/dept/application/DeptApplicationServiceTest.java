package com.codecodify.crm.core.modules.system.dept.application;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.dto.*;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptDeleteGuard;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptLeaderValidator;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptQueryPort;
import com.codecodify.crm.core.modules.system.dept.domain.model.Dept;
import com.codecodify.crm.core.modules.system.dept.domain.repository.DeptRepository;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.testing.system.DirectSystemTransactions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 应用用例只 mock 领域仓储及查询端口，不依赖 ORM 元数据或持久化对象。 */
@ExtendWith(MockitoExtension.class)
class DeptApplicationServiceTest {

    static final Instant NOW = Instant.parse("2026-10-25T08:00:00Z");
    @Mock DeptRepository repository;
    @Mock DeptQueryPort queries;
    @Mock DeptLeaderValidator leaderValidator;
    @Mock ObjectProvider<DeptDeleteGuard> deleteGuardProvider;
    DeptApplicationService service;

    @BeforeEach
    void setUp() {
        lenient().when(deleteGuardProvider.orderedStream()).thenAnswer(ignored -> Stream.empty());
        service = new DeptApplicationService(repository, queries, Clock.fixed(NOW, ZoneOffset.UTC),
                () -> 0L, Optional.of(leaderValidator), deleteGuardProvider, DirectSystemTransactions.stub());
    }

    private static Dept dept(long id, long parentId, String ancestors) {
        return Dept.restore(id, parentId, ancestors, "dept-" + id, null, 0, 0);
    }

    private static DeptView view(long id, long parentId, String name, Long leader, int sort) {
        return new DeptView(id, parentId, name, leader, sort, 0, NOW);
    }

    @Test
    void createDeptComputesAncestorsAndAudit() {
        when(repository.lockById(103L)).thenReturn(Optional.of(dept(103L, 100L, "0,100")));
        when(repository.create(any(), eq(0L), eq(NOW))).thenReturn(105L);
        assertThat(service.createDept(new DeptCreateCommand("销售一部", 103L, null, 5, 1))).isEqualTo(105L);
        var captor = ArgumentCaptor.forClass(Dept.class);
        verify(repository).create(captor.capture(), eq(0L), eq(NOW));
        Dept inserted = captor.getValue();
        assertThat(inserted.id()).isNull();
        assertThat(inserted.ancestors()).isEqualTo("0,100,103");
        assertThat(inserted.parentId()).isEqualTo(103L);
        assertThat(inserted.name().value()).isEqualTo("销售一部");
        assertThat(inserted.sort()).isEqualTo(5);
        assertThat(inserted.status().code()).isEqualTo(1);
    }

    @Test
    void createDeptAppliesSortAndStatusDefaults() {
        when(repository.lockById(100L)).thenReturn(Optional.of(dept(100L, 0L, "0")));
        when(repository.create(any(), eq(0L), eq(NOW))).thenReturn(105L);
        service.createDept(new DeptCreateCommand("研发部", 100L, null, null, null));
        var captor = ArgumentCaptor.forClass(Dept.class);
        verify(repository).create(captor.capture(), eq(0L), eq(NOW));
        assertThat(captor.getValue().sort()).isZero();
        assertThat(captor.getValue().status().code()).isZero();
    }

    @Test
    void createDeptRejectsVirtualRootParent() {
        assertThatThrownBy(() -> service.createDept(new DeptCreateCommand("新根", 0L, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_PARENT_NOT_FOUND));
        verify(repository, never()).create(any(), anyLong(), any());
    }

    @Test
    void createDeptRejectsMissingParent() {
        assertThatThrownBy(() -> service.createDept(new DeptCreateCommand("孤儿", 999L, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_PARENT_NOT_FOUND));
    }

    @Test
    void createDeptRejectsInvalidNameAndStatus() {
        assertThatThrownBy(() -> service.createDept(new DeptCreateCommand(" ", 100L, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createDept(new DeptCreateCommand("x".repeat(65), 100L, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createDept(new DeptCreateCommand("x", 100L, null, null, 2)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void createDeptRejectsOverlongAncestors() {
        when(repository.lockById(103L)).thenReturn(Optional.of(dept(103L, 100L, "0," + "1000,1030".repeat(60))));
        assertThatThrownBy(() -> service.createDept(new DeptCreateCommand("深层", 103L, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_ANCESTORS_TOO_LONG));
    }

    @Test
    void createDeptInvokesLeaderValidatorWhenPresent() {
        when(repository.lockById(100L)).thenReturn(Optional.of(dept(100L, 0L, "0")));
        when(repository.create(any(), eq(0L), eq(NOW))).thenReturn(105L);
        service.createDept(new DeptCreateCommand("研发部", 100L, 42L, null, null));
        var order = inOrder(repository, leaderValidator);
        order.verify(repository).lockById(100L);
        order.verify(leaderValidator).validate(42L);
        order.verify(repository).create(any(), eq(0L), eq(NOW));
    }

    @Test
    void rejectedCreationStopsBeforePersistenceAndAuditAcquisition() {
        Clock auditClock = mock(Clock.class);
        AuditOperatorResolver operator = mock(AuditOperatorResolver.class);
        var audited = new DeptApplicationService(repository, queries, auditClock, operator,
                Optional.of(leaderValidator), deleteGuardProvider, DirectSystemTransactions.stub());
        when(repository.lockById(100L)).thenReturn(Optional.of(dept(100L, 0L, "0")));
        var rejection = new IllegalStateException("负责人不可用");
        doThrow(rejection).when(leaderValidator).validate(42L);

        assertThatThrownBy(() -> audited.createDept(new DeptCreateCommand("研发部", 100L, 42L, null, null)))
                .isSameAs(rejection);

        var order = inOrder(repository, leaderValidator);
        order.verify(repository).lockById(100L);
        order.verify(leaderValidator).validate(42L);
        verify(repository, never()).create(any(), anyLong(), any());
        verifyNoInteractions(queries, auditClock, operator);
    }

    @Test
    void updateDeptRejectsMissingTarget() {
        assertThatThrownBy(() -> service.updateDept(unchanged(1L)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    @Test
    void updateDeptRejectsParentMove() {
        when(repository.lockById(105L)).thenReturn(Optional.of(dept(105L, 103L, "0,100,103")));
        assertThatThrownBy(() -> service.updateDept(new DeptUpdateCommand(105L,
                FieldChange.absent(), FieldChange.of(100L), FieldChange.absent(), FieldChange.absent(), FieldChange.absent())))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_MOVE_NOT_SUPPORTED));
        verify(repository, never()).update(any(), anyLong(), any());
    }

    @Test
    void updateDeptAllowsSameParentId() {
        when(repository.lockById(105L)).thenReturn(Optional.of(dept(105L, 103L, "0,100,103")));
        when(repository.update(any(), eq(0L), eq(NOW))).thenReturn(true);
        assertThatCode(() -> service.updateDept(new DeptUpdateCommand(105L,
                FieldChange.absent(), FieldChange.of(103L), FieldChange.absent(), FieldChange.absent(), FieldChange.absent())))
                .doesNotThrowAnyException();
        var captor = ArgumentCaptor.forClass(Dept.class);
        verify(repository).update(captor.capture(), eq(0L), eq(NOW));
        assertThat(captor.getValue().changes()).isEmpty();
    }

    @Test
    void updateDeptAppliesThreeStates() {
        when(repository.lockById(105L)).thenReturn(Optional.of(dept(105L, 103L, "0,100,103")));
        when(repository.update(any(), eq(0L), eq(NOW))).thenReturn(true);
        service.updateDept(new DeptUpdateCommand(105L, FieldChange.of("销售一部"), FieldChange.absent(),
                FieldChange.of(null), FieldChange.absent(), FieldChange.of(1)));
        var captor = ArgumentCaptor.forClass(Dept.class);
        verify(repository).update(captor.capture(), eq(0L), eq(NOW));
        Dept updated = captor.getValue();
        assertThat(updated.changes()).containsExactlyInAnyOrder(Dept.Change.NAME, Dept.Change.LEADER_USER_ID, Dept.Change.STATUS);
        assertThat(updated.leaderUserId()).isNull();
        assertThat(updated.name().value()).isEqualTo("销售一部");
        assertThat(updated.status().code()).isEqualTo(1);
        verifyNoInteractions(leaderValidator);
    }

    @Test
    void updateDeptKeepsEverythingWhenNothingSupplied() {
        when(repository.lockById(105L)).thenReturn(Optional.of(dept(105L, 103L, "0,100,103")));
        when(repository.update(any(), eq(0L), eq(NOW))).thenReturn(true);
        service.updateDept(unchanged(105L));
        var captor = ArgumentCaptor.forClass(Dept.class);
        verify(repository).update(captor.capture(), eq(0L), eq(NOW));
        assertThat(captor.getValue().changes()).isEmpty();
        assertThat(captor.getValue().name().value()).isEqualTo("dept-105");
    }

    @Test
    void updateDeptRejectsInvalidValues() {
        when(repository.lockById(105L)).thenAnswer(ignored -> Optional.of(dept(105L, 103L, "0,100,103")));
        assertThatThrownBy(() -> service.updateDept(new DeptUpdateCommand(105L, FieldChange.of("x".repeat(65)),
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(), FieldChange.absent())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateDept(new DeptUpdateCommand(105L, FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(), FieldChange.of(3))))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).update(any(), anyLong(), any());
    }

    @Test
    void invalidUpdateCommandsAreRejectedBeforeRepositoryAccess() {
        assertThatThrownBy(() -> service.updateDept(new DeptUpdateCommand(105L, FieldChange.absent(),
                FieldChange.of(null), FieldChange.absent(), FieldChange.absent(), FieldChange.absent())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("parentId");
        assertThatThrownBy(() -> service.updateDept(new DeptUpdateCommand(105L, FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.of(null), FieldChange.absent())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("sort");
        assertThatThrownBy(() -> service.updateDept(new DeptUpdateCommand(105L, null,
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(), FieldChange.absent())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name");
        verifyNoInteractions(repository, queries, leaderValidator);
    }

    @Test
    void updateDeptValidatesLeaderWhenSupplied() {
        when(repository.lockById(105L)).thenReturn(Optional.of(dept(105L, 103L, "0,100,103")));
        when(repository.update(any(), eq(0L), eq(NOW))).thenReturn(true);
        service.updateDept(new DeptUpdateCommand(105L, FieldChange.absent(), FieldChange.absent(),
                FieldChange.of(42L), FieldChange.absent(), FieldChange.absent()));
        verify(leaderValidator).validate(42L);
    }

    @Test
    void rejectedLeaderChangeStopsBeforePersistenceAndAuditAcquisition() {
        Clock auditClock = mock(Clock.class);
        AuditOperatorResolver operator = mock(AuditOperatorResolver.class);
        var audited = new DeptApplicationService(repository, queries, auditClock, operator,
                Optional.of(leaderValidator), deleteGuardProvider, DirectSystemTransactions.stub());
        when(repository.lockById(105L)).thenReturn(Optional.of(dept(105L, 103L, "0,100,103")));
        var rejection = new IllegalStateException("负责人不可用");
        doThrow(rejection).when(leaderValidator).validate(42L);

        assertThatThrownBy(() -> audited.updateDept(new DeptUpdateCommand(105L, FieldChange.absent(),
                FieldChange.absent(), FieldChange.of(42L), FieldChange.absent(), FieldChange.absent())))
                .isSameAs(rejection);

        var order = inOrder(repository, leaderValidator);
        order.verify(repository).lockById(105L);
        order.verify(leaderValidator).validate(42L);
        verify(repository, never()).update(any(), anyLong(), any());
        verifyNoInteractions(queries, auditClock, operator);
    }

    @Test
    void updateDeptRejectsZeroAffectedRows() {
        when(repository.lockById(105L)).thenReturn(Optional.of(dept(105L, 103L, "0,100,103")));
        assertThatThrownBy(() -> service.updateDept(unchanged(105L)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    @Test
    void deleteDeptRejectsRoot() {
        assertThatThrownBy(() -> service.deleteDept(Dept.ROOT_DEPT_ID))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_ROOT_DELETE_FORBIDDEN));
        verifyNoInteractions(repository, queries);
    }

    @Test
    void deleteDeptRejectsMissingTarget() {
        assertThatThrownBy(() -> service.deleteDept(105L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    @Test
    void deleteDeptRejectsActiveChildren() {
        when(repository.lockById(103L)).thenReturn(Optional.of(dept(103L, 100L, "0,100")));
        when(repository.hasChildrenForUpdate(103L)).thenReturn(true);
        assertThatThrownBy(() -> service.deleteDept(103L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_HAS_CHILDREN));
        verify(repository, never()).delete(anyLong(), anyLong(), any());
    }

    @Test
    void deleteDeptInvokesGuardsAndDeletes() {
        when(repository.lockById(103L)).thenReturn(Optional.of(dept(103L, 100L, "0,100")));
        when(repository.delete(103L, 0L, NOW)).thenReturn(true);
        DeptDeleteGuard first = mock(DeptDeleteGuard.class), second = mock(DeptDeleteGuard.class);
        when(deleteGuardProvider.orderedStream()).thenReturn(Stream.of(first, second));
        service.deleteDept(103L);
        var order = inOrder(repository, first, second);
        order.verify(repository).lockById(103L);
        order.verify(repository).hasChildrenForUpdate(103L);
        order.verify(first).checkDeletable(103L);
        order.verify(second).checkDeletable(103L);
        order.verify(repository).delete(103L, 0L, NOW);
    }

    @Test
    void deleteDeptPropagatesGuardRejection() {
        when(repository.lockById(103L)).thenReturn(Optional.of(dept(103L, 100L, "0,100")));
        DeptDeleteGuard guard = mock(DeptDeleteGuard.class);
        var rejection = new IllegalStateException("引用拒绝");
        doThrow(rejection).when(guard).checkDeletable(103L);
        when(deleteGuardProvider.orderedStream()).thenReturn(Stream.of(guard));
        assertThatThrownBy(() -> service.deleteDept(103L)).isSameAs(rejection);
        verify(repository, never()).delete(anyLong(), anyLong(), any());
    }

    @Test
    void deleteDeptRecordsOperatorAndOneMillisecondTimestamp() {
        Instant precise = Instant.parse("2026-10-25T08:00:00.123456789Z");
        Instant milliseconds = Instant.parse("2026-10-25T08:00:00.123Z");
        var audited = new DeptApplicationService(repository, queries, Clock.fixed(precise, ZoneOffset.UTC),
                () -> 77L, Optional.of(leaderValidator), deleteGuardProvider, DirectSystemTransactions.stub());
        when(repository.lockById(105L)).thenReturn(Optional.of(dept(105L, 100L, "0,100")));
        when(repository.delete(105L, 77L, milliseconds)).thenReturn(true);
        audited.deleteDept(105L);
        verify(repository).delete(105L, 77L, milliseconds);
    }

    @Test
    void deleteDeptRejectsZeroAffectedRows() {
        when(repository.lockById(105L)).thenReturn(Optional.of(dept(105L, 100L, "0,100")));
        assertThatThrownBy(() -> service.deleteDept(105L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    @Test
    void getChildDeptIdsIncludesSelfAndDescendants() {
        var input = new HashSet<>(Set.of(103L, 105L, 106L));
        when(queries.getChildDeptIds(103L)).thenReturn(input);
        var result = service.getChildDeptIds(103L);
        input.clear();
        assertThat(result).isEqualTo(Set.of(103L, 105L, 106L));
        assertThatThrownBy(result::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void getChildDeptIdsReturnsEmptyForMissingStart() {
        assertThat(service.getChildDeptIds(999L)).isEmpty();
    }

    @Test
    void validateDeptsExistFailsOnMissingId() {
        when(queries.findExistingIds(anyCollection())).thenReturn(Set.of(103L));
        assertThatThrownBy(() -> service.validateDeptsExist(List.of(103L, 130L)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    @Test
    void validateDeptsExistPassesWhenAllPresent() {
        when(queries.findExistingIds(anyCollection())).thenReturn(Set.of(103L, 130L));
        assertThatCode(() -> service.validateDeptsExist(List.of(103L, 130L))).doesNotThrowAnyException();
    }

    @Test
    void validateDeptsExistBindsDistinctIdsAndSkipsEmptyRequests() {
        when(queries.findExistingIds(anyCollection())).thenReturn(Set.of(103L, 130L));
        service.validateDeptsExist(List.of(103L, 103L, 130L));
        service.validateDeptsExist(List.of());
        service.validateDeptsExist(null);
        verify(queries).findExistingIds(Set.of(103L, 130L));
        verifyNoInteractions(repository);
    }

    @Test
    void getDeptLeaderIdReturnsEmptyWhenAbsent() {
        when(queries.getDept(103L)).thenReturn(Optional.of(view(103L, 100L, "部门", null, 0)));
        assertThat(service.getDeptLeaderId(103L)).isEqualTo(Optional.empty());
    }

    @Test
    void getDeptLeaderIdReturnsLeader() {
        when(queries.getDept(103L)).thenReturn(Optional.of(view(103L, 100L, "部门", 42L, 0)));
        assertThat(service.getDeptLeaderId(103L)).contains(42L);
    }

    @Test
    void getDeptTreeBuildsHierarchyWithEmptyChildren() {
        when(queries.getAllDepts()).thenReturn(List.of(view(100L, 0L, "总公司", null, 0),
                view(103L, 100L, "销售部", null, 0), view(105L, 103L, "小组", null, 0)));
        List<DeptTreeNode> tree = service.getDeptTree();
        assertThat(tree).hasSize(1);
        assertThat(tree.getFirst().name()).isEqualTo("总公司");
        assertThat(tree.getFirst().children()).hasSize(1);
        assertThat(tree.getFirst().children().getFirst().id()).isEqualTo(103L);
        assertThat(tree.getFirst().children().getFirst().children().getFirst().id()).isEqualTo(105L);
        assertThat(tree.getFirst().children().getFirst().children().getFirst().children()).isEmpty();
    }

    @Test
    void getDeptTreeSortsSiblingsBySortThenId() {
        when(queries.getAllDepts()).thenReturn(List.of(view(103L, 100L, "二", null, 2),
                view(100L, 0L, "总公司", null, 0), view(101L, 100L, "一", null, 1), view(104L, 100L, "三", null, 2)));
        assertThat(service.getDeptTree().getFirst().children()).extracting(DeptTreeNode::id).containsExactly(101L, 103L, 104L);
    }

    @Test
    void emptyBatchQueriesDoNotReachPorts() {
        assertThat(service.getDepts(null)).isEmpty();
        assertThat(service.getDepts(List.of())).isEmpty();
        verifyNoInteractions(repository, queries);
    }

    @Test
    void queryListsAreImmutableSnapshotsAndNeverLoadAggregates() {
        var input = new ArrayList<>(List.of(view(103L, 100L, "部门", null, 0)));
        when(queries.getDepts(List.of(103L))).thenReturn(input);
        when(queries.getDeptList(null)).thenReturn(input);
        var batch = service.getDepts(List.of(103L));
        var all = service.getDeptList(null);
        input.clear();
        assertThat(batch).hasSize(1);
        assertThat(all).hasSize(1);
        assertThatThrownBy(batch::clear).isInstanceOf(UnsupportedOperationException.class);
        verifyNoInteractions(repository);
    }

    private static DeptUpdateCommand unchanged(long id) {
        return new DeptUpdateCommand(id, FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent());
    }
}
