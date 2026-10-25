package com.codecodify.crm.core.modules.system.dept.application.dto;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeptTreeNodeTest {

    @Test
    void constructorSnapshotsMutableChildrenAndPreventsMutationThroughTheAccessor() {
        var child = new DeptTreeNode(103L, 100L, "销售部", 42L, 1, 0, List.of());
        var children = new ArrayList<>(List.of(child));
        var parent = new DeptTreeNode(100L, 0L, "总公司", null, 0, 0, children);
        children.clear();

        assertThat(parent.children()).containsExactly(child);
        assertThatThrownBy(parent.children()::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void initiallyEmptyChildrenRemainEmptyAfterTheInputIsChanged() {
        var children = new ArrayList<DeptTreeNode>();
        var parent = new DeptTreeNode(100L, 0L, "总公司", null, 0, 0, children);
        var child = new DeptTreeNode(103L, 100L, "销售部", null, 0, 0, List.of());
        children.add(child);

        assertThat(parent.children()).isEmpty();
        assertThatThrownBy(() -> parent.children().add(child)).isInstanceOf(UnsupportedOperationException.class);
    }
}
