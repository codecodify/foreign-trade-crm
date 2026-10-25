package com.codecodify.crm.core.modules.system.dept.adapter.web.response;

import com.codecodify.crm.core.modules.system.dept.adapter.web.binding.DeptHttpIds;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptTreeNode;

import java.util.List;

/** 部门树节点响应，children 为不可变列表。 */
public record DeptTreeResponse(
        String id, String parentId, String name, String leaderUserId,
        int sort, int status, List<DeptTreeResponse> children) {

    /** 防御性拷贝，保证节点不可变。 */
    public DeptTreeResponse {
        children = List.copyOf(children);
    }

    /** 应用树节点转响应。 */
    public static DeptTreeResponse from(DeptTreeNode node) {
        return new DeptTreeResponse(DeptHttpIds.format(node.id()), DeptHttpIds.format(node.parentId()), node.name(),
                DeptHttpIds.format(node.leaderUserId()), node.sort(), node.status(),
                node.children().stream().map(DeptTreeResponse::from).toList());
    }
}
