package com.codecodify.crm.core.modules.system.dept.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptCreateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptListQuery;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptTreeNode;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptDeleteGuard;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptLeaderValidator;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptQueryPort;
import com.codecodify.crm.core.modules.system.dept.domain.model.Dept;
import com.codecodify.crm.core.modules.system.dept.domain.model.DeptName;
import com.codecodify.crm.core.modules.system.dept.domain.model.DeptStatus;
import com.codecodify.crm.core.modules.system.dept.domain.repository.DeptRepository;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 部门用例与事务编排；组织规则由领域对象维护，数据访问只经仓储和查询端口。 */
@Service
public class DeptApplicationService {

    /** 部门写仓储。 */
    private final DeptRepository repository;
    /** 部门只读查询端口。 */
    private final DeptQueryPort queries;
    /** 统一审计时刻，便于验证时区与删除毫秒一致性。 */
    private final Clock clock;
    /** 可信操作人来源；真实身份接入仍按认证模块阶段实施。 */
    private final AuditOperatorResolver operatorResolver;
    /** 启动时解析可选单实现；缺失允许，候选歧义由 Spring 阻止启动。 */
    private final Optional<DeptLeaderValidator> leaderValidator;
    private final ObjectProvider<DeptDeleteGuard> deleteGuards;
    private final SystemWriteTransactions writeTransactions;

    public DeptApplicationService(DeptRepository repository, DeptQueryPort queries, Clock clock,
                                  AuditOperatorResolver operatorResolver,
                                  Optional<DeptLeaderValidator> leaderValidator,
                                  ObjectProvider<DeptDeleteGuard> deleteGuards,
                                  SystemWriteTransactions writeTransactions) {
        this.repository = repository;
        this.queries = queries;
        this.clock = clock;
        this.operatorResolver = operatorResolver;
        this.leaderValidator = leaderValidator;
        this.deleteGuards = deleteGuards;
        this.writeTransactions = writeTransactions;
    }

    /** 创建先锁父行，再由领域对象派生祖链，保持已有错误优先级与审计顺序。 */
    public long createDept(DeptCreateCommand command) {
        return writeTransactions.required(() -> createDeptInTransaction(command));
    }

    private long createDeptInTransaction(DeptCreateCommand command) {
        var name = new DeptName(command.name());
        var status = DeptStatus.fromCode(command.status() == null ? 0 : command.status());
        int sort = command.sort() == null ? 0 : command.sort();
        Dept parent = lockOrThrow(command.parentId(), SystemErrorCodes.DEPT_PARENT_NOT_FOUND);
        Dept child = Dept.newChild(parent, name, command.leaderUserId(), sort, status);
        validateLeader(command.leaderUserId());
        Instant now = clock.instant();
        return repository.create(child, operatorResolver.resolve(), now);
    }

    /** 字段存在性只在应用层解释，再执行领域行为；不将 FieldChange 传入领域仓储。 */
    public boolean updateDept(DeptUpdateCommand command) {
        return writeTransactions.required(() -> updateDeptInTransaction(command));
    }

    private boolean updateDeptInTransaction(DeptUpdateCommand command) {
        Dept dept = lockOrThrow(command.id(), SystemErrorCodes.DEPT_NOT_FOUND);
        if (command.parentId().supplied()) {
            dept.assertParentUnchanged(command.parentId().value());
        }
        if (command.name().supplied()) {
            dept.rename(new DeptName(command.name().value()));
        }
        if (command.status().supplied()) {
            dept.changeStatus(DeptStatus.fromCode(command.status().value()));
        }
        if (command.leaderUserId().supplied()) {
            validateLeader(command.leaderUserId().value());
            dept.assignLeader(command.leaderUserId().value());
        }
        if (command.sort().supplied()) {
            dept.changeSort(command.sort().value());
        }
        if (!repository.update(dept, operatorResolver.resolve(), clock.instant())) {
            throw new BusinessException(SystemErrorCodes.DEPT_NOT_FOUND);
        }
        return true;
    }

    /** 删除在同一目标行锁内执行子部门当前读、内部守卫与原子审计删除。 */
    public void deleteDept(long id) {
        writeTransactions.required(() -> {
            deleteDeptInTransaction(id);
            return null;
        });
    }

    private void deleteDeptInTransaction(long id) {
        Dept.assertDeletionTarget(id);
        Dept dept = lockOrThrow(id, SystemErrorCodes.DEPT_NOT_FOUND);
        dept.assertDeletable(repository.hasChildrenForUpdate(id));
        deleteGuards.orderedStream().forEach(guard -> guard.checkDeletable(id));
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        if (!repository.delete(id, operatorResolver.resolve(), now)) {
            throw new BusinessException(SystemErrorCodes.DEPT_NOT_FOUND);
        }
    }

    /** 查询单个部门视图。 */
    @Transactional(readOnly = true)
    public Optional<DeptView> getDept(long id) {
        return queries.getDept(id);
    }

    /** 批量查询部门视图，ID 为空时返回空列表。 */
    @Transactional(readOnly = true)
    public List<DeptView> getDepts(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return List.copyOf(queries.getDepts(ids));
    }

    /** 按条件查询部门视图列表。 */
    @Transactional(readOnly = true)
    public List<DeptView> getDeptList(DeptListQuery query) {
        return List.copyOf(queries.getDeptList(query));
    }

    /** 查询部门自身及全部后代 ID。 */
    @Transactional(readOnly = true)
    public Set<Long> getChildDeptIds(long id) {
        return Set.copyOf(queries.getChildDeptIds(id));
    }

    /** 查询部门负责人 ID。 */
    @Transactional(readOnly = true)
    public Optional<Long> getDeptLeaderId(long deptId) {
        return getDept(deptId).map(DeptView::leaderUserId);
    }

    /** 存在性包含禁用但未删除部门，不代表可用于新人员分配。 */
    @Transactional(readOnly = true)
    public void validateDeptsExist(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        Set<Long> distinct = Set.copyOf(ids);
        if (!queries.findExistingIds(distinct).containsAll(distinct)) {
            throw new BusinessException(SystemErrorCodes.DEPT_NOT_FOUND);
        }
    }

    /** 构建完整部门树。 */
    @Transactional(readOnly = true)
    public List<DeptTreeNode> getDeptTree() {
        return DeptTreeBuilder.build(queries.getAllDepts());
    }

    /** 加行锁读取部门，不存在时按指定错误码抛出。 */
    private Dept lockOrThrow(long id, SystemErrorCodes errorCode) {
        return repository.lockById(id).orElseThrow(() -> new BusinessException(errorCode));
    }

    /** 若注册了负责人校验扩展点则执行校验。 */
    private void validateLeader(Long leaderUserId) {
        if (leaderUserId == null) {
            return;
        }
        leaderValidator.ifPresent(validator -> validator.validate(leaderUserId));
    }
}
