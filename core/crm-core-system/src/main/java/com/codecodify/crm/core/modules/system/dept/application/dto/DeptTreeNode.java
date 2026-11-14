package com.codecodify.crm.core.modules.system.dept.application.dto;

import java.util.List;

/** 部门树节点，children 为不可变列表。 */
public record DeptTreeNode(
        long id, long parentId, String name, Long leaderUserId,
        int sort, int status, List<DeptTreeNode> children) {

    /** 防御性拷贝，保证节点不可变。 */
    public DeptTreeNode {
        children = List.copyOf(children);
    }
}
