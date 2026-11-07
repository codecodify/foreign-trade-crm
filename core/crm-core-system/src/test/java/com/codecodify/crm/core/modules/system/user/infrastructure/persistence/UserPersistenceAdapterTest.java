package com.codecodify.crm.core.modules.system.user.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.system.user.application.dto.DeptFact;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageQuery;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserSimpleView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import com.codecodify.crm.core.modules.system.user.domain.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 持久化适配器的对象映射、局部更新与端口委托。 */
@ExtendWith(MockitoExtension.class)
class UserPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-10-25T08:00:00Z");

    @Mock UserMapper mapper;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), UserPO.class);
    }

    @Test
    void createWritesAuditAndReturnsSnowflakeId() {
        User user = User.newInstance("admin", "hash", "管理员", 100L, "a@b.com", "13800001111",
                new User.LocalTimePair(LocalTime.of(8, 30), LocalTime.of(17, 30)), false, 0, "备注");
        when(mapper.insert(any(UserPO.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, UserPO.class).setId(105L);
            return 1;
        });

        long id = new UserPersistenceAdapter(mapper).create(user, 9L, NOW);

        assertThat(id).isEqualTo(105L);
        verify(mapper).insert(argThat((UserPO row) -> row.getUsername().equals("admin")
                && row.getDeptId().equals(100L)
                && row.getWorkStartTime().equals(LocalTime.of(8, 30))
                && row.getPasswordChangeRequired().equals(Boolean.FALSE)
                && row.getCreator().equals(9L) && row.getUpdateTime().equals(NOW)));
    }

    @Test
    void createRejectsPrePersistedAggregateAndMissingId() {
        var adapter = new UserPersistenceAdapter(mapper);
        User restored = User.restore(105L, "admin", "hash", "管理员", null, null, null,
                new User.LocalTimePair(null, null), false, 0, null);
        assertThatThrownBy(() -> adapter.create(restored, 9L, NOW))
                .isInstanceOf(IllegalArgumentException.class);

        when(mapper.insert(any(UserPO.class))).thenReturn(1);
        User fresh = User.newInstance("admin", "hash", "管理员", null, null, null,
                new User.LocalTimePair(null, null), false, 0, null);
        assertThatThrownBy(() -> adapter.create(fresh, 9L, NOW))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateOnlyWritesChangedColumnsAndWorkTimePair() {
        User user = User.restore(105L, "admin", "hash", "管理员", 100L, null, null,
                new User.LocalTimePair(null, null), true, 0, null);
        user.changeEmail("new@b.com");
        user.changeWorkTime(new com.codecodify.crm.core.modules.system.user.domain.model.WorkTime(
                LocalTime.of(8, 0), LocalTime.of(16, 0)));
        user.changePassword("new-hash");
        lenient().when(mapper.update(eq(null), any(LambdaUpdateWrapper.class))).thenReturn(1);

        boolean updated = new UserPersistenceAdapter(mapper).update(user, 9L, NOW);

        assertThat(updated).isTrue();
        var captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(eq(null), captor.capture());
        String sql = captor.getValue().getSqlSet();
        assertThat(sql).contains("email").contains("work_start_time").contains("work_end_time")
                .contains("password").contains("password_change_required").contains("updater")
                .doesNotContain("nickname").doesNotContain("username").doesNotContain("dept_id");
    }

    @Test
    void clearingWorkTimeWritesNullPair() {
        User user = User.restore(105L, "admin", "hash", "管理员", null, null, null,
                new User.LocalTimePair(LocalTime.of(8, 0), LocalTime.of(16, 0)), false, 0, null);
        user.changeWorkTime(com.codecodify.crm.core.modules.system.user.domain.model.WorkTime.FOLLOW_GLOBAL);
        lenient().when(mapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        new UserPersistenceAdapter(mapper).update(user, 9L, NOW);

        var captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(eq((UserPO) null), captor.capture());
        // 清空覆盖时两个时刻列都参与本次更新，值由参数表携带 null。
        assertThat(captor.getValue().getSqlSet()).contains("work_start_time").contains("work_end_time");
        assertThat(captor.getValue().getParamNameValuePairs().containsValue(null)).isTrue();
    }

    @Test
    void deleteDelegatesToLogicalDeleteWithSameMillis() {
        when(mapper.logicalDeleteWithAudit(105L, 9L, NOW, NOW.toEpochMilli())).thenReturn(1);
        assertThat(new UserPersistenceAdapter(mapper).delete(105L, 9L, NOW)).isTrue();
        verify(mapper).logicalDeleteWithAudit(105L, 9L, NOW, NOW.toEpochMilli());
    }

    @Test
    void viewQueriesMapRowsWithoutPasswordHash() {
        UserPO row = row();
        when(mapper.selectById(105L)).thenReturn(row);
        var adapter = new UserPersistenceAdapter(mapper);

        UserView view = adapter.getUser(105L).orElseThrow();
        assertThat(view.id()).isEqualTo(105L);
        assertThat(view.username()).isEqualTo("admin");
        assertThat(view.deptId()).isEqualTo(100L);
        assertThat(view.workStartTime()).isEqualTo(LocalTime.of(8, 30));
        assertThat(view.passwordChangeRequired()).isTrue();
        assertThat(view.getClass().getRecordComponents())
                .extracting(java.lang.reflect.RecordComponent::getName)
                .doesNotContain("password");

        when(mapper.selectByIds(List.of(105L))).thenReturn(List.of(row));
        assertThat(adapter.getUsers(List.of(105L))).hasSize(1);
        assertThat(adapter.getUsers(null)).isEmpty();
    }

    @Test
    void lockedReadsUseCurrentReadMappers() {
        var adapter = new UserPersistenceAdapter(mapper);
        when(mapper.selectByIdForUpdate(105L)).thenReturn(row());
        assertThat(adapter.getUserForUpdate(105L)).isPresent();
        assertThat(adapter.lockById(105L)).isPresent();

        when(mapper.selectLeaderDeptIdForUpdate(105L)).thenReturn(100L);
        assertThat(adapter.hasDeptLeaderReferenceForUpdate(105L)).isTrue();

        when(mapper.selectEnabledUserIdByDeptForUpdate(100L)).thenReturn(null);
        assertThat(adapter.hasEnabledUserInDeptForUpdate(100L)).isFalse();

        when(mapper.selectDeptForUpdate(100L)).thenReturn(new DeptFact(100L, 0));
        assertThat(adapter.lockDeptForUpdate(100L)).contains(new DeptFact(100L, 0));
    }

    @Test
    @SuppressWarnings("unchecked")
    void pageQueryMapsTotalAndRecords() {
        Page<UserPO> page = new Page<>(1, 10);
        page.setTotal(21);
        page.setRecords(List.of(row()));
        when(mapper.selectPage(any(Page.class), any())).thenReturn(page);
        UserPageView view = new UserPersistenceAdapter(mapper)
                .getUserPage(new UserPageQuery(1, 10, 100L, 0, "admin"));
        assertThat(view.total()).isEqualTo(21);
        assertThat(view.items()).hasSize(1);
        assertThat(view.items().getFirst().username()).isEqualTo("admin");
    }

    @Test
    void simpleUsersOnlyIncludeEnabled() {
        when(mapper.selectList(any())).thenReturn(List.of(row()));
        List<UserSimpleView> users = new UserPersistenceAdapter(mapper).getSimpleUsers();
        assertThat(users).containsExactly(new UserSimpleView(105L, "管理员"));
    }

    @Test
    void usernameExistenceAndEnabledProjectionDelegateToMapper() {
        var adapter = new UserPersistenceAdapter(mapper);
        when(mapper.selectActiveIdByUsername("admin")).thenReturn(105L);
        assertThat(adapter.existsActiveUsername("admin")).isTrue();

        when(mapper.selectEnabledIds(Set.of(105L))).thenReturn(List.of(105L));
        assertThat(adapter.findEnabledIds(List.of(105L))).containsExactly(105L);
        assertThat(adapter.findEnabledIds(null)).isEmpty();
    }

    private static UserPO row() {
        UserPO row = new UserPO();
        row.setId(105L);
        row.setUsername("admin");
        row.setPassword("hash");
        row.setNickname("管理员");
        row.setDeptId(100L);
        row.setWorkStartTime(LocalTime.of(8, 30));
        row.setWorkEndTime(LocalTime.of(17, 30));
        row.setPasswordChangeRequired(true);
        row.setStatus(0);
        row.setCreateTime(NOW);
        return row;
    }
}
