package com.codecodify.crm.core.modules.customer.transfer.adapter.web.response;

import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.TeamMemberView;

/**
 * 客户负责人与团队协作成员响应 DTO。
 */
public record CustomerTeamMemberResponse(
        String userId,
        String username,
        String nickname,
        String deptId,
        String deptName,
        int permissionLevel,
        boolean owner) {

    public static CustomerTeamMemberResponse from(TeamMemberView view) {
        return new CustomerTeamMemberResponse(
                CustomerHttpIds.format(view.userId()),
                view.username(),
                view.nickname(),
                CustomerHttpIds.format(view.deptId()),
                view.deptName(),
                view.permissionLevel(),
                view.owner());
    }
}
