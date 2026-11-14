package com.codecodify.crm.core.modules.system.dept.infrastructure.persistence;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptListQuery;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import com.codecodify.crm.core.modules.system.dept.domain.model.Dept;
import com.codecodify.crm.core.modules.system.dept.domain.model.DeptName;
import com.codecodify.crm.core.modules.system.dept.domain.model.DeptStatus;
import com.codecodify.crm.core.modules.system.user.application.dto.DeptFact;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** ORM 元数据、字段转换与 SQL 组织只在基础设施测试中使用。 */
@ExtendWith(MockitoExtension.class)
class DeptPersistenceAdapterTest {
    static final Instant NOW = Instant.parse("2026-10-25T08:00:00.123Z");
    @Mock DeptMapper mapper;
    DeptPersistenceAdapter adapter;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), DeptPO.class);
    }

    @BeforeEach
    void setup() { adapter = new DeptPersistenceAdapter(mapper); }

    private static DeptPO row(long id) {
        var row = new DeptPO();
        row.setId(id); row.setParentId(100L); row.setAncestors("0,100"); row.setName("销售部");
        row.setLeaderUserId(42L); row.setSort(5); row.setStatus(1);
        row.setCreator(7L); row.setCreateTime(NOW); row.setUpdater(8L); row.setUpdateTime(NOW);
        return row;
    }

    private static Dept restored() {
        return Dept.restore(103, 100, "0,100", "销售部", 42L, 5, 1);
    }

    private static Dept draft() {
        Dept parent = Dept.restore(100, 0, "0", "总公司", null, 0, 0);
        return Dept.newChild(parent, new DeptName("销售一部"), null, 2, DeptStatus.ENABLED);
    }

    @Test
    void lockingRestoresDomainFactsWithoutDirtyFields() {
        DeptPO row = row(103);
        when(mapper.selectByIdForUpdate(103L)).thenReturn(row);
        Dept dept = adapter.lockById(103L).orElseThrow();
        row.setName("后续 ORM 变更");
        assertThat(dept.name().value()).isEqualTo("销售部");
        assertThat(dept.status()).isEqualTo(DeptStatus.DISABLED);
        assertThat(dept.ancestors()).isEqualTo("0,100");
        assertThat(dept.leaderUserId()).isEqualTo(42L);
        assertThat(dept.changes()).isEmpty();
        verify(mapper, never()).selectById(anyLong());
    }

    @Test
    void missingLockedRowReturnsEmpty() {
        assertThat(adapter.lockById(999)).isEmpty();
    }

    @Test
    void childExistenceUsesTheDedicatedCurrentRead() {
        when(mapper.selectActiveChildIdForUpdate(103)).thenReturn(105L);
        when(mapper.selectActiveChildIdForUpdate(130)).thenReturn(null);
        assertThat(adapter.hasChildrenForUpdate(103)).isTrue();
        assertThat(adapter.hasChildrenForUpdate(130)).isFalse();
        verify(mapper).selectActiveChildIdForUpdate(103);
        verify(mapper).selectActiveChildIdForUpdate(130);
    }

    @Test
    void creationMapsFactsAuditAndTheExistingGeneratedIdentity() {
        when(mapper.insert(any(DeptPO.class))).thenAnswer(call -> {
            DeptPO inserted = call.getArgument(0);
            assertThat(inserted.getId()).isNull();
            inserted.setId(9007199254740993L);
            return 1;
        });
        assertThat(adapter.create(draft(), 77L, NOW)).isEqualTo(9007199254740993L);
        var captor = ArgumentCaptor.forClass(DeptPO.class);
        verify(mapper).insert(captor.capture());
        DeptPO inserted = captor.getValue();
        assertThat(inserted.getParentId()).isEqualTo(100L);
        assertThat(inserted.getAncestors()).isEqualTo("0,100");
        assertThat(inserted.getName()).isEqualTo("销售一部");
        assertThat(inserted.getLeaderUserId()).isNull();
        assertThat(inserted.getSort()).isEqualTo(2);
        assertThat(inserted.getStatus()).isZero();
        assertThat(inserted.getCreator()).isEqualTo(77L);
        assertThat(inserted.getUpdater()).isEqualTo(77L);
        assertThat(inserted.getCreateTime()).isEqualTo(NOW);
        assertThat(inserted.getUpdateTime()).isEqualTo(NOW);
        assertThat(inserted.getDeletedMillis()).isZero();
    }

    @Test
    void creationRejectsExistingIdentityWithoutCallingMapper() {
        assertThatThrownBy(() -> adapter.create(restored(), 0L, NOW)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(mapper);
    }

    @Test
    void creationCannotReturnSuccessWithoutAnInsertAndGeneratedId() {
        when(mapper.insert(any(DeptPO.class))).thenReturn(0, 1);
        assertThatThrownBy(() -> adapter.create(draft(), 0L, NOW)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> adapter.create(draft(), 0L, NOW)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void updateWritesOnlySelectedFieldsAndExplicitLeaderNull() {
        Dept dept = restored();
        dept.rename(new DeptName("销售二部")); dept.assignLeader(null); dept.changeStatus(DeptStatus.ENABLED);
        when(mapper.update(isNull(), any())).thenReturn(1);
        assertThat(adapter.update(dept, 77L, NOW)).isTrue();
        var captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        var wrapper = captor.getValue();
        assertThat(wrapper.getSqlSet()).contains("name", "leader_user_id", "status", "updater", "update_time")
                .doesNotContain("sort", "parent_id", "ancestors", "creator", "create_time");
        wrapper.getSqlSegment();
        assertThat(wrapper.getParamNameValuePairs()).containsValue("销售二部").containsValue(null)
                .containsValue(0).containsValue(77L).containsValue(NOW).containsValue(103L);
    }

    @Test
    void noBusinessChangesStillRefreshAuditAndKeepCreationFields() {
        adapter.update(restored(), 77L, NOW);
        var captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("updater", "update_time")
                .doesNotContain("name", "sort", "status", "leader_user_id", "creator", "create_time", "parent_id", "ancestors");
    }

    @Test
    void explicitlySuppliedSameValueStillWritesOnlyThatField() {
        Dept dept = restored();dept.changeSort(5);
        adapter.update(dept, 0L, NOW);
        var captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("sort").doesNotContain("name", "status", "leader_user_id");
        assertThat(captor.getValue().getParamNameValuePairs()).containsValue(5);
    }

    @Test
    void unpersistedAggregateCannotBeUpdated() {
        assertThatThrownBy(() -> adapter.update(draft(), 0L, NOW)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(mapper);
    }

    @Test
    void zeroUpdatedRowsReturnFalseForApplicationErrorMapping() {
        assertThat(adapter.update(restored(), 0L, NOW)).isFalse();
    }

    @Test
    void deletionUsesOneAuditedStatementWithTheSameInstant() {
        when(mapper.logicalDeleteWithAudit(103, 77, NOW, NOW.toEpochMilli())).thenReturn(1);
        assertThat(adapter.delete(103, 77, NOW)).isTrue();
        verify(mapper).logicalDeleteWithAudit(103, 77, NOW, NOW.toEpochMilli());
        assertThat(adapter.delete(999, 77, NOW)).isFalse();
        verify(mapper, never()).deleteById(anyLong());
    }

    @Test
    void detailIsAnImmutableViewOfPersistenceFacts() {
        DeptPO row = row(103);when(mapper.selectById(103L)).thenReturn(row);
        DeptView view = adapter.getDept(103L).orElseThrow();row.setName("后续 ORM 变更");
        assertThat(view).isEqualTo(new DeptView(103, 100, "销售部", 42L, 5, 1, NOW));
        assertThat(adapter.getDept(999)).isEmpty();
    }

    @Test
    void emptyBatchAndExistenceRequestsNeverReachMapper() {
        assertThat(adapter.getDepts(null)).isEmpty();assertThat(adapter.getDepts(List.of())).isEmpty();
        assertThat(adapter.findExistingIds(null)).isEmpty();assertThat(adapter.findExistingIds(List.of())).isEmpty();
        verifyNoInteractions(mapper);
    }

    @Test
    void batchAndFullQueriesReturnImmutableViews() {
        when(mapper.selectByIds(List.of(103L, 999L))).thenReturn(List.of(row(103)));
        when(mapper.selectList(any())).thenReturn(List.of(row(103)));
        var batch = adapter.getDepts(List.of(103L, 999L));var all = adapter.getAllDepts();
        assertThat(batch).extracting(DeptView::id).containsExactly(103L);
        assertThat(all).extracting(DeptView::status).containsExactly(1);
        assertThatThrownBy(batch::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(all::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void listUsesBoundFiltersAndStableSort() {
        when(mapper.selectList(any())).thenReturn(List.of(row(103)));
        assertThat(adapter.getDeptList(new DeptListQuery("销售", 1))).hasSize(1);
        var captor = ArgumentCaptor.forClass(Wrapper.class);verify(mapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("name LIKE", "status =", "ORDER BY sort ASC,id ASC");
        assertThat(sql).doesNotContain("销售");
    }

    @Test
    void blankNameAndAbsentStatusKeepAnUnfilteredList() {
        adapter.getDeptList(new DeptListQuery("  ", null));
        var captor = ArgumentCaptor.forClass(Wrapper.class);verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("ORDER BY sort ASC,id ASC").doesNotContain("LIKE", "status");
    }

    @Test
    void missingDescendantStartDoesNotQueryDescendants() {
        assertThat(adapter.getChildDeptIds(999)).isEmpty();
        verify(mapper, never()).selectDescendantIds(anyLong());
    }

    @Test
    void descendantScopeIncludesSelfAndDisabledDepartmentsAsAnImmutableSet() {
        when(mapper.selectById(103L)).thenReturn(row(103));
        when(mapper.selectDescendantIds(103)).thenReturn(List.of(105L, 106L));
        var ids = adapter.getChildDeptIds(103);
        assertThat(ids).isEqualTo(Set.of(103L, 105L, 106L));
        assertThatThrownBy(ids::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void existenceBindsDistinctIdsAndOnlyUsesTheIdProjection() {
        when(mapper.selectActiveIds(Set.of(103L, 130L))).thenReturn(List.of(103L));
        var ids = adapter.findExistingIds(List.of(103L, 103L, 130L));
        assertThat(ids).containsExactly(103L);
        assertThatThrownBy(ids::clear).isInstanceOf(UnsupportedOperationException.class);
        verify(mapper).selectActiveIds(Set.of(103L, 130L));
        verify(mapper, never()).selectByIds(anyCollection());
    }

    @Test
    void userDeptPortChecksDepartmentStatusAndLeaderReferenceWithLocks() {
        when(mapper.selectDeptForUpdate(100L)).thenReturn(new DeptFact(100L, 0));
        assertThat(adapter.lockDeptForUpdate(100L)).contains(new DeptFact(100L, 0));

        when(mapper.selectLeaderDeptIdForUpdate(105L)).thenReturn(100L);
        assertThat(adapter.hasLeaderReferenceForUpdate(105L)).isTrue();
    }

    @Test
    void listEscapesLikeWildcardsInDepartmentNameFilter() {
        adapter.getDeptList(new DeptListQuery("100%_部\\分", null));
        var captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("name LIKE").contains("ESCAPE");
    }
}
