package com.codecodify.crm.core.modules.system.dept.adapter.web.response;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeptTreeResponseTest {

    @Test
    void constructorSnapshotsMutableChildrenAndPreventsMutationThroughTheAccessor() {
        var child = new DeptTreeResponse("103", "100", "销售部", "42", 1, 0, List.of());
        var children = new ArrayList<>(List.of(child));
        var parent = new DeptTreeResponse("100", "0", "总公司", null, 0, 0, children);
        children.clear();

        assertThat(parent.children()).containsExactly(child);
        assertThatThrownBy(parent.children()::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void initiallyEmptyChildrenRemainEmptyAfterTheInputIsChanged() {
        var children = new ArrayList<DeptTreeResponse>();
        var parent = new DeptTreeResponse("100", "0", "总公司", null, 0, 0, children);
        var child = new DeptTreeResponse("103", "100", "销售部", null, 0, 0, List.of());
        children.add(child);

        assertThat(parent.children()).isEmpty();
        assertThatThrownBy(() -> parent.children().add(child)).isInstanceOf(UnsupportedOperationException.class);
    }
}
