package com.codecodify.crm.core.modules.system.dept.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 领域规则测试不创建 Spring 上下文、Mapper 或数据库连接。 */
class DeptTest {

    private Dept restored() {
        return Dept.restore(103, 100, "0,100", "销售部", 42L, 5, 0);
    }

    @Test
    void restorationPreservesFactsWithoutCreatingChanges() {
        Dept dept = restored();
        assertThat(dept.persistedId()).isEqualTo(103L);
        assertThat(dept.parentId()).isEqualTo(100L);
        assertThat(dept.ancestors()).isEqualTo("0,100");
        assertThat(dept.name().value()).isEqualTo("销售部");
        assertThat(dept.leaderUserId()).isEqualTo(42L);
        assertThat(dept.sort()).isEqualTo(5);
        assertThat(dept.status()).isEqualTo(DeptStatus.ENABLED);
        assertThat(dept.changes()).isEmpty();
    }

    @Test
    void childDerivesItsPathAndAwaitsTheExistingIdGenerator() {
        Dept child = Dept.newChild(restored(), new DeptName("销售一部"), null, 0, DeptStatus.DISABLED);
        assertThat(child.id()).isNull();
        assertThat(child.parentId()).isEqualTo(103L);
        assertThat(child.ancestors()).isEqualTo("0,100,103");
        assertThat(child.status()).isEqualTo(DeptStatus.DISABLED);
        assertThat(child.changes()).isEmpty();
        assertThatThrownBy(child::persistedId).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void ancestorsAcceptExactly500AndReject501Characters() {
        Dept boundary = Dept.restore(103, 100, "0," + "1".repeat(494), "父", null, 0, 0);
        assertThat(Dept.newChild(boundary, new DeptName("子"), null, 0, DeptStatus.ENABLED).ancestors()).hasSize(500);
        Dept overflow = Dept.restore(103, 100, "0," + "1".repeat(495), "父", null, 0, 0);
        assertThatThrownBy(() -> Dept.newChild(overflow, new DeptName("子"), null, 0, DeptStatus.ENABLED))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_ANCESTORS_TOO_LONG));
    }

    @Test
    void virtualRootMissingAndUnpersistedParentsCannotCreateAChild() {
        Dept virtualRoot = Dept.restore(0, 0, "0", "虚拟根", null, 0, 0);
        Dept draft = Dept.newChild(restored(), new DeptName("尚未保存"), null, 0, DeptStatus.ENABLED);
        for (Dept parent : new Dept[]{null, virtualRoot, draft}) {
            assertThatThrownBy(() -> Dept.newChild(parent, new DeptName("子"), null, 0, DeptStatus.ENABLED))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_PARENT_NOT_FOUND));
        }
    }

    @Test
    void disabledParentRemainsAnExistingOrganizationFact() {
        Dept disabled = Dept.restore(103, 100, "0,100", "禁用部门", null, 0, 1);
        assertThatCode(() -> Dept.newChild(disabled, new DeptName("子"), null, 0, DeptStatus.ENABLED))
                .doesNotThrowAnyException();
    }

    @Test
    void parentCannotMoveAndSameValueCreatesNoChange() {
        Dept dept = restored();
        dept.assertParentUnchanged(100);
        assertThat(dept.changes()).isEmpty();
        assertThatThrownBy(() -> dept.assertParentUnchanged(130))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_MOVE_NOT_SUPPORTED));
        assertThat(dept.parentId()).isEqualTo(100L);
        assertThat(dept.ancestors()).isEqualTo("0,100");
    }

    @Test
    void suppliedSameValuesStillRecordIntentAndSnapshotsAreImmutable() {
        Dept dept = restored();
        dept.rename(new DeptName("销售部"));
        var previous = dept.changes();
        dept.changeSort(5);
        dept.changeStatus(DeptStatus.ENABLED);
        dept.assignLeader(42L);
        assertThat(previous).containsExactly(Dept.Change.NAME);
        assertThatThrownBy(previous::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThat(dept.changes()).containsExactlyInAnyOrder(Dept.Change.values());
    }

    @Test
    void leaderCanBeClearedWithoutChangingOtherFields() {
        Dept dept = restored();
        dept.assignLeader(null);
        assertThat(dept.leaderUserId()).isNull();
        assertThat(dept.changes()).containsExactly(Dept.Change.LEADER_USER_ID);
        assertThat(dept.name().value()).isEqualTo("销售部");
        assertThat(dept.status()).isEqualTo(DeptStatus.ENABLED);
    }

    @Test
    void rootAndChildFactsPreserveDeletionErrorCodes() {
        Dept root = Dept.restore(100, 0, "0", "总公司", null, 0, 0);
        assertThatThrownBy(() -> root.assertDeletable(false))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_ROOT_DELETE_FORBIDDEN));
        assertThatThrownBy(() -> restored().assertDeletable(true))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_HAS_CHILDREN));
        assertThatCode(() -> restored().assertDeletable(false)).doesNotThrowAnyException();
    }

    @Test
    void nullDomainValuesCannotCorruptAnExistingAggregate() {
        Dept dept = restored();
        assertThatThrownBy(() -> dept.rename(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> dept.changeStatus(null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(dept.name().value()).isEqualTo("销售部");
        assertThat(dept.status()).isEqualTo(DeptStatus.ENABLED);
        assertThat(dept.changes()).isEmpty();
    }
}
