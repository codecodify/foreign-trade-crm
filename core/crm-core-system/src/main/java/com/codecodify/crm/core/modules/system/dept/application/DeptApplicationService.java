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

/** 部门应用服务，负责用例事务控制；具体组织规则由 Dept 领域对象维护。 */
@Service
public class DeptApplicationService {

    /** 部门写仓储。 */
    private final DeptRepository repository;
    /** 部门只读查询端口。 */
    private final DeptQueryPort queries;
    /** 统一审计时刻，便于验证时区与删除毫秒一致性。 */
    private final Clock clock;
    /** 审计操作人解析器。 */
    private final AuditOperatorResolver operatorResolver;
    /** 可选的部门负责人校验扩展点；未注册实现时跳过校验，存在多个冲突实现时启动报错。 */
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

    /** 创建部门：先锁父部门行，再生成祖先路径并入库，保持原有的校验优先级。 */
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

    /** 更新部门：在应用层解析各字段变更意图，再交由领域对象执行更新。 */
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

    /** 删除部门：在目标行锁内实时检查是否有子部门、执行删除前置检查并逻辑删除。 */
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

    /** 校验部门存在且未删除（禁用部门仍算存在，但不代表可分配新人员）。 */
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
