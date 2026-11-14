package com.codecodify.crm.core.modules.system.role.application.dto;

import java.util.List;

/** 角色分页结果；total 为过滤后总数，items 为当前页不可变列表。 */
public record RolePageView(long total, List<RoleView> items) {

    public RolePageView {
        items = List.copyOf(items);
    }
}
