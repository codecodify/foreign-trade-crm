package com.codecodify.crm.core.modules.system.dept.application;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptTreeNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 部门树组装工具：每个节点只构建一次，同级按 sort 和 id 排序，返回不可变列表。 */
final class DeptTreeBuilder {

    /** 同级节点排序：先 sort 后 id。 */
    private static final Comparator<DeptView> ORDER = Comparator.comparingInt(DeptView::sort).thenComparingLong(DeptView::id);

    private DeptTreeBuilder() {
    }

    /** 将扁平部门集合组装为以 parentId=0 为根的树。 */
    static List<DeptTreeNode> build(Collection<DeptView> departments) {
        Map<Long, List<DeptView>> byParent = new HashMap<>();
        for (DeptView dept : departments) {
            byParent.computeIfAbsent(dept.parentId(), key -> new ArrayList<>()).add(dept);
        }
        return childrenOf(0L, byParent);
    }

    /** 递归构建指定父节点的子树。 */
    private static List<DeptTreeNode> childrenOf(long parentId, Map<Long, List<DeptView>> byParent) {
        return byParent.getOrDefault(parentId, List.of()).stream().sorted(ORDER)
                .map(dept -> new DeptTreeNode(dept.id(), dept.parentId(), dept.name(),
                        dept.leaderUserId(), dept.sort(), dept.status(), childrenOf(dept.id(), byParent)))
                .toList();
    }
}
