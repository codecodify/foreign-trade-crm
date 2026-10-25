package com.codecodify.crm.core.modules.system.dept.adapter.api;

import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 部门公开 API 适配，将内部查询结果转换为跨模块 DTO。 */
@Service
public class DeptApiImpl implements DeptApi {

    /** 部门应用服务。 */
    private final DeptApplicationService deptService;

    public DeptApiImpl(DeptApplicationService deptService) {
        this.deptService = deptService;
    }

    /** 查询单个部门，不存在返回空。 */
    @Override
    public Optional<DeptDto> getDept(long id) {
        return deptService.getDept(id).map(DeptApiImpl::toDto);
    }

    /** 批量查询部门，仅返回存在的记录。 */
    @Override
    public List<DeptDto> getDepts(Collection<Long> ids) {
        return deptService.getDepts(ids).stream().map(DeptApiImpl::toDto).toList();
    }

    /** 查询部门自身及全部后代 ID。 */
    @Override
    public Set<Long> getChildDeptIds(long id) {
        // 对外契约自行保证快照，避免公开集合的可变性依赖内部服务实现。
        return Set.copyOf(deptService.getChildDeptIds(id));
    }

    /** 查询部门负责人 ID。 */
    @Override
    public Optional<Long> getDeptLeaderId(long deptId) {
        return deptService.getDeptLeaderId(deptId);
    }

    /** 校验给定部门全部存在，否则抛出业务异常。 */
    @Override
    public void validateDeptsExist(Collection<Long> ids) {
        deptService.validateDeptsExist(ids);
    }

    /** 应用视图转跨域 DTO。 */
    private static DeptDto toDto(DeptView dept) {
        return new DeptDto(dept.id(), dept.parentId(), dept.name(),
                dept.leaderUserId(), dept.status());
    }
}
