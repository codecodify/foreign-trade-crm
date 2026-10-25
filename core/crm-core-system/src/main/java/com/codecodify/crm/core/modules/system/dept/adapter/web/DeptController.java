package com.codecodify.crm.core.modules.system.dept.adapter.web;

import com.codecodify.crm.core.modules.system.dept.adapter.web.binding.DeptHttpIds;
import com.codecodify.crm.core.modules.system.dept.adapter.web.binding.DeptUpdateBinder;
import com.codecodify.crm.core.modules.system.dept.adapter.web.request.DeptCreateRequest;
import com.codecodify.crm.core.modules.system.dept.adapter.web.request.DeptListRequest;
import com.codecodify.crm.core.modules.system.dept.adapter.web.response.DeptCreateResponse;
import com.codecodify.crm.core.modules.system.dept.adapter.web.response.DeptMutationResponse;
import com.codecodify.crm.core.modules.system.dept.adapter.web.response.DeptResponse;
import com.codecodify.crm.core.modules.system.dept.adapter.web.response.DeptTreeResponse;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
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
import tools.jackson.databind.node.ObjectNode;

import java.util.List;

/** 部门管理 HTTP 接口。 */
@RestController
@RequestMapping("/admin-api/system/dept")
public class DeptController {

    /** 部门应用服务。 */
    private final DeptApplicationService deptService;
    /** 更新请求绑定器，保留字段三态。 */
    private final DeptUpdateBinder updateBinder;

    public DeptController(DeptApplicationService deptService, DeptUpdateBinder updateBinder) {
        this.deptService = deptService;
        this.updateBinder = updateBinder;
    }

    /** 创建部门，返回十进制字符串 ID。 */
    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('system:dept:create')")
    public DeptCreateResponse create(@Valid @RequestBody DeptCreateRequest request) {
        return new DeptCreateResponse(Long.toString(deptService.createDept(request.toCommand())));
    }

    /** 局部更新部门，原始 JSON 绑定以区分“未传”与“显式 null”。 */
    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('system:dept:update')")
    public DeptMutationResponse update(@RequestBody JsonNode request) {
        if (!(request instanceof ObjectNode body)) {
            throw new IllegalArgumentException("请求体必须是 JSON 对象");
        }
        return new DeptMutationResponse(deptService.updateDept(updateBinder.bind(body)));
    }

    /** 删除部门。 */
    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('system:dept:delete')")
    public DeptMutationResponse delete(@RequestParam("id") String id) {
        deptService.deleteDept(DeptHttpIds.parseText(id, "id"));
        return new DeptMutationResponse(true);
    }

    /** 查询部门详情，不存在时报错。 */
    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('system:dept:query')")
    public DeptResponse get(@RequestParam("id") String id) {
        return deptService.getDept(DeptHttpIds.parseText(id, "id")).map(DeptResponse::from)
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
