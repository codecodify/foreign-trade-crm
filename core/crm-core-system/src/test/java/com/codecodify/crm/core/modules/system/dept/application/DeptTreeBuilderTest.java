package com.codecodify.crm.core.modules.system.dept.application;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptTreeNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeptTreeBuilderTest {

    @Test
    void groupingHelperAndItsEntryPointRemainPackagePrivate() throws NoSuchMethodException {
        int access = Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE;
        assertThat(DeptTreeBuilder.class.getModifiers() & access).isZero();
        assertThat(Modifier.isFinal(DeptTreeBuilder.class.getModifiers())).isTrue();
        assertThat(DeptTreeBuilder.class.getDeclaredMethod("build", Collection.class).getModifiers() & access).isZero();
    }

    private DeptView dept(long id, long parentId, int sort) {
        return new DeptView(id, parentId, "dept-" + id, null, sort, 0, null);
    }

    @Test
    void emptyInputProducesAnEmptyTree() {
        assertThat(DeptTreeBuilder.build(List.of())).isEmpty();
    }

    @Test
    void unsortedInputBuildsEveryLevelInStableSiblingOrder() {
        var tree = DeptTreeBuilder.build(List.of(dept(106, 103, 1), dept(104, 100, 2),
                dept(100, 0, 0), dept(103, 100, 2), dept(105, 103, 0), dept(101, 100, 1)));

        assertThat(tree).extracting(DeptTreeNode::id).containsExactly(100L);
        assertThat(tree.getFirst().children()).extracting(DeptTreeNode::id).containsExactly(101L, 103L, 104L);
        assertThat(tree.getFirst().children().get(1).children()).extracting(DeptTreeNode::id)
                .containsExactly(105L, 106L);
        assertThat(tree.getFirst().children().getFirst().children()).isEmpty();
    }

    @Test
    void treeIsAnImmutableSnapshotOfTheInput() {
        DeptView child = dept(103, 100, 1);
        var input = new ArrayList<>(List.of(dept(100, 0, 0), child));
        var tree = DeptTreeBuilder.build(input);
        input.set(1, new DeptView(103, 100, "之后的修改", null, 1, 0, null));
        input.clear();

        assertThat(tree.getFirst().children().getFirst().name()).isEqualTo("dept-103");
        assertThatThrownBy(tree::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(tree.getFirst().children()::clear).isInstanceOf(UnsupportedOperationException.class);
    }
}
