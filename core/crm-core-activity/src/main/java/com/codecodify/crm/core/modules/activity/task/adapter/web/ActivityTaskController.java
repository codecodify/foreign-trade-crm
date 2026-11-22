package com.codecodify.crm.core.modules.activity.task.adapter.web;

import com.codecodify.crm.core.modules.activity.support.web.binding.ActivityHttpIds;
import com.codecodify.crm.core.modules.activity.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.activity.support.web.response.MutationResponse;
import com.codecodify.crm.core.modules.activity.task.adapter.web.binding.ActivityTaskUpdateBinder;
import com.codecodify.crm.core.modules.activity.task.adapter.web.request.ActivityTaskActionRequest;
import com.codecodify.crm.core.modules.activity.task.adapter.web.request.ActivityTaskCreateRequest;
import com.codecodify.crm.core.modules.activity.task.adapter.web.request.ActivityTaskPageRequest;
import com.codecodify.crm.core.modules.activity.task.adapter.web.response.ActivityTaskPageResponse;
import com.codecodify.crm.core.modules.activity.task.adapter.web.response.ActivityTaskResponse;
import com.codecodify.crm.core.modules.activity.task.application.ActivityTaskApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * 销售待办任务管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/activity/task")
@RequiredArgsConstructor
public class ActivityTaskController {

    private final ActivityTaskApplicationService taskService;
    private final ActivityTaskUpdateBinder updateBinder;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('activity:task:create')")
    public IdResponse create(@Valid @RequestBody ActivityTaskCreateRequest request) {
        return IdResponse.of(taskService.createTask(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('activity:task:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        return MutationResponse.of(taskService.updateTask(updateBinder.bind(request)));
    }

    @PutMapping("/complete")
    @PreAuthorize("@permission.hasPermission('activity:task:update')")
    public MutationResponse complete(@Valid @RequestBody ActivityTaskActionRequest request) {
        taskService.completeTask(request.id());
        return MutationResponse.OK;
    }

    @PutMapping("/cancel")
    @PreAuthorize("@permission.hasPermission('activity:task:update')")
    public MutationResponse cancel(@Valid @RequestBody ActivityTaskActionRequest request) {
        taskService.cancelTask(request.id());
        return MutationResponse.OK;
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('activity:task:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        taskService.deleteTask(ActivityHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('activity:task:query')")
    public ActivityTaskResponse get(@RequestParam("id") String id) {
        return ActivityTaskResponse.from(
                taskService.getTask(ActivityHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('activity:task:query')")
    public ActivityTaskPageResponse page(ActivityTaskPageRequest request) {
        var page = taskService.getTaskPage(request == null ? null : request.toQuery());
        return new ActivityTaskPageResponse(
                page.total(),
                page.items().stream().map(ActivityTaskResponse::from).toList());
    }
}
