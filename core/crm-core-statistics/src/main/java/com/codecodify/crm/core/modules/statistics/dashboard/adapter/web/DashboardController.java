package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web;

import com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.request.DashboardRequest;
import com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response.DashboardResponse;
import com.codecodify.crm.core.modules.statistics.dashboard.application.DashboardApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 基础看板 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/statistics")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardApplicationService dashboardService;

    @GetMapping("/dashboard")
    @PreAuthorize("@permission.hasPermission('statistics:dashboard:query')")
    public DashboardResponse getDashboard(DashboardRequest request) {
        DashboardRequest effective = request == null ? DashboardRequest.DEFAULT : request;
        return DashboardResponse.from(dashboardService.getDashboard(effective.toQuery()));
    }
}
