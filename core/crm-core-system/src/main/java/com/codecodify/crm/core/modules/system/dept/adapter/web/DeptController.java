package com.codecodify.crm.core.modules.system.dept.adapter.web;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.adapter.web.binding.DeptUpdateBinder;
import com.codecodify.crm.core.modules.system.dept.adapter.web.request.DeptCreateRequest;
import com.codecodify.crm.core.modules.system.dept.adapter.web.request.DeptListRequest;
import com.codecodify.crm.core.modules.system.dept.adapter.web.response.DeptResponse;
import com.codecodify.crm.core.modules.system.dept.adapter.web.response.DeptTreeResponse;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;
import com.codecodify.crm.core.modules.system.support.web.binding.JsonObjectPatchReader;
import com.codecodify.crm.core.modules.system.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.system.support.web.response.MutationResponse;
import jakarta.validation.Valid;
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

import java.util.List;

/** 部门管理 HTTP 接口。 */
@RestController
@RequestMapping("/admin-api/system/dept")
public class DeptController {

    /** 部门应用服务。 */
    private final DeptApplicationService deptService;
    /** 更新参数绑定器，用来区分字段“未传”与“显式传 null”。 */
    private final DeptUpdateBinder updateBinder;

    public DeptController(DeptApplicationService deptService, DeptUpdateBinder updateBinder) {
        this.deptService = deptService;
        this.updateBinder = updateBinder;
    }

    /** 创建部门，返回十进制字符串 ID。 */
    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('system:dept:create')")
    public IdResponse create(@Valid @RequestBody DeptCreateRequest request) {
        return IdResponse.of(deptService.createDept(request.toCommand()));
    }

    /** 局部更新部门；通过原始 JSON 区分“未传字段”和“显式传 null”。 */
    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('system:dept:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        return MutationResponse.of(deptService.updateDept(updateBinder.bind(JsonObjectPatchReader.requireObjectBody(request))));
    }

    /** 删除部门。 */
    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('system:dept:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        deptService.deleteDept(HttpIds.parseText(id, "id"));
        return MutationResponse.OK;
    }

    /** 查询部门详情，不存在时报错。 */
    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('system:dept:query')")
    public DeptResponse get(@RequestParam("id") String id) {
        return deptService.getDept(HttpIds.parseText(id, "id")).map(DeptResponse::from)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    /** 查询部门列表，支持名称模糊与状态过滤。 */
    @GetMapping("/list")
    @PreAuthorize("@permission.hasPermission('system:dept:query')")
    public List<DeptResponse> list(DeptListRequest request) {
        return deptService.getDeptList(request.toQuery()).stream().map(DeptResponse::from).toList();
    }

    /** 查询完整部门树，供下拉选择使用。 */
    @GetMapping("/simple-tree")
    public List<DeptTreeResponse> simpleTree() {
        return deptService.getDeptTree().stream().map(DeptTreeResponse::from).toList();
    }
}
