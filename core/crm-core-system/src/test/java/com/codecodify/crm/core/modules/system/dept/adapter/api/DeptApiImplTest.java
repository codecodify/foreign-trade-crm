package com.codecodify.crm.core.modules.system.dept.adapter.api;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** 验证部门公开 API 行为（不依赖 HTTP 与 ORM），覆盖大 ID、层级与可空负责人。 */
@ExtendWith(MockitoExtension.class)
class DeptApiImplTest {

    @Mock DeptApplicationService service;
    DeptApiImpl api;

    @BeforeEach
    void setup() {
        api = new DeptApiImpl(service);
    }

    @Test
    void detailPreservesEveryPublicFieldAndLargeIdentities() {
        long id = 9007199254740993L;
        long parentId = 9007199254740995L;
        long leaderId = 9007199254740997L;
        when(service.getDept(id)).thenReturn(Optional.of(new DeptView(
                id, parentId, "禁用销售部", leaderId, 7, 1, Instant.EPOCH)));

        assertThat(api.getDept(id)).contains(new DeptDto(id, parentId, "禁用销售部", leaderId, 1));
        verify(service).getDept(id);
    }

    @Test
    void detailPreservesAnAbsentLeaderWithoutReplacingTheParent() {
        when(service.getDept(105L)).thenReturn(Optional.of(
                new DeptView(105L, 103L, "销售小组", null, 3, 0, Instant.EPOCH)));

        assertThat(api.getDept(105L)).contains(new DeptDto(105L, 103L, "销售小组", null, 0));
    }

    @Test
    void missingDetailRemainsEmpty() {
        when(service.getDept(999L)).thenReturn(Optional.empty());
        assertThat(api.getDept(999L)).isEmpty();
    }

    @Test
    void batchPreservesEveryFieldAndReturnsAnImmutableResult() {
        var ids = List.of(105L, 106L, 999L);
        when(service.getDepts(ids)).thenReturn(List.of(
                new DeptView(105L, 103L, "销售一组", 42L, 9, 1, Instant.EPOCH),
                new DeptView(106L, 105L, "销售二组", null, 2, 0, Instant.EPOCH)));

        var result = api.getDepts(ids);
        assertThat(result).containsExactly(
                new DeptDto(105L, 103L, "销售一组", 42L, 1),
                new DeptDto(106L, 105L, "销售二组", null, 0));
        assertThatThrownBy(result::clear).isInstanceOf(UnsupportedOperationException.class);
        verify(service).getDepts(ids);
    }

    @Test
    void emptyBatchStaysEmptyAndImmutable() {
        when(service.getDepts(List.of())).thenReturn(List.of());
        var result = api.getDepts(List.of());
        assertThat(result).isEmpty();
        assertThatThrownBy(() -> result.add(new DeptDto(105L, 103L, "销售组", null, 0)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void nullBatchDelegatesToTheApplicationsEmptyResult() {
        when(service.getDepts(null)).thenReturn(List.of());
        assertThat(api.getDepts(null)).isEmpty();
        verify(service).getDepts(null);
    }

    @Test
    void descendantScopeIsAnImmutableSnapshotAtThePublicBoundary() {
        var source = new HashSet<>(Set.of(103L, 105L));
        when(service.getChildDeptIds(103L)).thenReturn(source);

        var result = api.getChildDeptIds(103L);
        source.clear();

        assertThat(result).containsExactlyInAnyOrder(103L, 105L);
        assertThatThrownBy(result::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void emptyDescendantScopeCannotAcquireLaterInternalChanges() {
        var source = new HashSet<Long>();
        when(service.getChildDeptIds(999L)).thenReturn(source);

        var result = api.getChildDeptIds(999L);
        source.add(103L);

        assertThat(result).isEmpty();
        assertThatThrownBy(() -> result.add(105L)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void queryFailuresPreserveTheOriginalApplicationRejection() {
        var rejection = new BusinessException(SystemErrorCodes.DEPT_NOT_FOUND);
        when(service.getDept(999L)).thenThrow(rejection);
        when(service.getDepts(List.of(999L))).thenThrow(rejection);
        when(service.getChildDeptIds(999L)).thenThrow(rejection);
        when(service.getDeptLeaderId(999L)).thenThrow(rejection);

        assertThatThrownBy(() -> api.getDept(999L)).isSameAs(rejection);
        assertThatThrownBy(() -> api.getDepts(List.of(999L))).isSameAs(rejection);
        assertThatThrownBy(() -> api.getChildDeptIds(999L)).isSameAs(rejection);
        assertThatThrownBy(() -> api.getDeptLeaderId(999L)).isSameAs(rejection);
    }

    @Test
    void scopeAndLeaderQueriesPreserveApplicationResults() {
        when(service.getChildDeptIds(103L)).thenReturn(Set.of(103L, 105L));
        when(service.getDeptLeaderId(103L)).thenReturn(Optional.of(42L));
        when(service.getDeptLeaderId(999L)).thenReturn(Optional.empty());

        assertThat(api.getChildDeptIds(103L)).containsExactlyInAnyOrder(103L, 105L);
        assertThat(api.getDeptLeaderId(103L)).contains(42L);
        assertThat(api.getDeptLeaderId(999L)).isEmpty();
    }

    @Test
    void existenceValidationDelegatesAndPreservesTheOriginalRejection() {
        api.validateDeptsExist(List.of(103L));
        verify(service).validateDeptsExist(List.of(103L));
        var ids = List.of(103L, 999L);
        var rejection = new BusinessException(SystemErrorCodes.DEPT_NOT_FOUND);
        doThrow(rejection).when(service).validateDeptsExist(ids);
        assertThatThrownBy(() -> api.validateDeptsExist(ids)).isSameAs(rejection);
    }
}
