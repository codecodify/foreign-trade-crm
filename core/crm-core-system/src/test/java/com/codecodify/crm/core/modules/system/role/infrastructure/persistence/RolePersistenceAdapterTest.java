package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageQuery;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageView;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 角色持久化适配器单元测试：覆盖批量授权读写、主键逻辑删与分页通配符转义。 */
@ExtendWith(MockitoExtension.class)
class RolePersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-11-10T08:00:00.456Z");
    private static final Instant TRUNCATED_NOW = Instant.parse("2026-11-10T08:00:00.456Z");

    @Mock
    private RoleMapper roleMapper;
    @Mock
    private MenuMapper menuMapper;
    @Mock
    private UserRoleMapper userRoleMapper;
    @Mock
    private RoleMenuMapper roleMenuMapper;
    @Mock
    private RoleDeptMapper roleDeptMapper;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), RolePO.class);
    }

    private RolePersistenceAdapter adapter() {
        return new RolePersistenceAdapter(roleMapper, menuMapper, userRoleMapper, roleMenuMapper, roleDeptMapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void setRoleMenusUsesBatchDeleteAndBatchInsertWithGeneratedIds() {
        adapter().setRoleMenus(50L, Set.of(9L, 10L), Set.of(7L, 8L), 1L, NOW);

        verify(roleMenuMapper).logicalDeleteByMenus(50L, Set.of(9L, 10L), 1L, TRUNCATED_NOW);
        ArgumentCaptor<Collection<RoleMenuPO>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(roleMenuMapper).insertBatch(captor.capture());

        assertThat(captor.getValue())
                .hasSize(2)
                .allSatisfy(row -> {
                    assertThat(row.getId()).isPositive();
                    assertThat(row.getRoleId()).isEqualTo(50L);
                    assertThat(row.getDeletedMillis()).isZero();
                    assertThat(row.getCreator()).isEqualTo(1L);
                    assertThat(row.getUpdater()).isEqualTo(1L);
                    assertThat(row.getCreateTime()).isEqualTo(TRUNCATED_NOW);
                })
                .extracting(RoleMenuPO::getMenuId)
                .containsExactlyInAnyOrder(7L, 8L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void setUserRolesUsesBatchDeleteAndBatchInsertWithGeneratedIds() {
        adapter().setUserRoles(42L, Set.of(3L), Set.of(4L, 5L), 1L, NOW);

        verify(userRoleMapper).logicalDeleteByRoles(42L, Set.of(3L), 1L, TRUNCATED_NOW);
        ArgumentCaptor<Collection<UserRolePO>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(userRoleMapper).insertBatch(captor.capture());

        assertThat(captor.getValue())
                .hasSize(2)
                .allSatisfy(row -> {
                    assertThat(row.getId()).isPositive();
                    assertThat(row.getUserId()).isEqualTo(42L);
                    assertThat(row.getDeletedMillis()).isZero();
                })
                .extracting(UserRolePO::getRoleId)
                .containsExactlyInAnyOrder(4L, 5L);
    }

    @Test
    void setRoleMenusSkipsMapperWhenSetsAreEmpty() {
        adapter().setRoleMenus(50L, Set.of(), Set.of(), 1L, NOW);
        verifyNoInteractions(roleMenuMapper);
    }

    @Test
    void logicalDeleteRoleDelegatesDirectlyToPrimaryKeyDelete() {
        adapter().logicalDeleteRole(50L, 1L, NOW);
        verify(roleMapper).logicalDelete(50L, 1L, TRUNCATED_NOW);
    }

    @Test
    @SuppressWarnings("unchecked")
    void findRolePageEscapesLikeWildcardsInKeyword() {
        Page<RolePO> empty = new Page<>(1, 10);
        empty.setRecords(List.of());
        when(roleMapper.selectPage(any(Page.class), any())).thenReturn(empty);

        RolePageView page = adapter().findRolePage(new RolePageQuery(1, 10, 0, "100%_a\\b"));

        assertThat(page.total()).isZero();
        ArgumentCaptor<Wrapper<RolePO>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(roleMapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("code LIKE").contains("name LIKE").contains("ESCAPE");
    }
}
