package com.codecodify.crm.core.modules.system.dept.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptListQuery;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptQueryPort;
import com.codecodify.crm.core.modules.system.dept.domain.model.Dept;
import com.codecodify.crm.core.modules.system.dept.domain.repository.DeptRepository;
import com.codecodify.crm.core.modules.system.support.persistence.SqlLikes;
import com.codecodify.crm.core.modules.system.user.application.dto.DeptFact;
import com.codecodify.crm.core.modules.system.user.application.port.UserDeptPort;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 部门仓储与查询端口的 MyBatis 实现，同时承担用户子域需要的部门行锁校验。 */
@Repository
public class DeptPersistenceAdapter implements DeptRepository, DeptQueryPort, UserDeptPort {

    /** 部门表 Mapper。 */
    private final DeptMapper mapper;

    public DeptPersistenceAdapter(DeptMapper mapper) {
        this.mapper = mapper;
    }

    /** 加行锁读取未删除部门，并转为领域聚合。 */
    @Override
    public Optional<Dept> lockById(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(DeptPersistenceAdapter::toDomain);
    }

    /** 判断是否存在未删除的直接子部门。 */
    @Override
    public boolean hasChildrenForUpdate(long parentId) {
        return mapper.selectActiveChildIdForUpdate(parentId) != null;
    }

    /** 插入新部门并返回数据库分配的雪花 ID。 */
    @Override
    public long create(Dept dept, long operator, Instant now) {
        if (dept.id() != null) {
            throw new IllegalArgumentException("新建部门不能已有 ID");
        }
        DeptPO row = new DeptPO();
        row.setParentId(dept.parentId());
        row.setAncestors(dept.ancestors());
        row.setName(dept.name().value());
        row.setLeaderUserId(dept.leaderUserId());
        row.setSort(dept.sort());
        row.setStatus(dept.status().code());
        row.setCreator(operator);
        row.setCreateTime(now);
        row.setUpdater(operator);
        row.setUpdateTime(now);
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("部门插入未返回有效 ID");
        }
        return row.getId();
    }

    /** 只更新本次变更字段及更新审计，无有效行时返回 false。 */
    @Override
    public boolean update(Dept dept, long operator, Instant now) {
        var update = Wrappers.<DeptPO>lambdaUpdate().eq(DeptPO::getId, dept.persistedId());
        Set<Dept.Change> changes = dept.changes();
        for (Dept.Change change : Dept.Change.values()) {
            if (!changes.contains(change)) {
                continue;
            }
            switch (change) {
                case NAME -> update.set(DeptPO::getName, dept.name().value());
                case SORT -> update.set(DeptPO::getSort, dept.sort());
                case STATUS -> update.set(DeptPO::getStatus, dept.status().code());
                case LEADER_USER_ID -> update.set(DeptPO::getLeaderUserId, dept.leaderUserId());
            }
        }
        update.set(DeptPO::getUpdater, operator).set(DeptPO::getUpdateTime, now);
        return mapper.update(null, update) > 0;
    }

    /** 逻辑删除并写入删除审计，无有效行时返回 false。 */
    @Override
    public boolean delete(long id, long operator, Instant now) {
        return mapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    /** 查询单个部门视图。 */
    @Override
    public Optional<DeptView> getDept(long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(DeptPersistenceAdapter::toView);
    }

    /** 批量查询部门视图。 */
    @Override
    public List<DeptView> getDepts(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectByIds(ids).stream().map(DeptPersistenceAdapter::toView).toList();
    }

    /** 按名称模糊、状态精确查询部门视图列表。 */
    @Override
    public List<DeptView> getDeptList(DeptListQuery request) {
        String namePattern = request == null ? null : SqlLikes.containsPattern(request.name());
        var query = Wrappers.<DeptPO>lambdaQuery()
                .apply(namePattern != null, "name LIKE {0} ESCAPE '\\\\'", namePattern)
                .eq(request != null && request.status() != null, DeptPO::getStatus,
                        request == null ? null : request.status())
                .orderByAsc(DeptPO::getSort).orderByAsc(DeptPO::getId);
        return mapper.selectList(query).stream().map(DeptPersistenceAdapter::toView).toList();
    }

    /** 查询全部未删除部门视图，用于组树。 */
    @Override
    public List<DeptView> getAllDepts() {
        return mapper.selectList(Wrappers.emptyWrapper()).stream().map(DeptPersistenceAdapter::toView).toList();
    }

    /** 查询部门自身及全部后代 ID。 */
    @Override
    public Set<Long> getChildDeptIds(long id) {
        if (mapper.selectById(id) == null) {
            return Set.of();
        }
        var ids = new LinkedHashSet<Long>();
        ids.add(id);
        ids.addAll(mapper.selectDescendantIds(id));
        return Set.copyOf(ids);
    }

    /** 返回给定 ID 中存在且未删除的集合。 */
    @Override
    public Set<Long> findExistingIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(mapper.selectActiveIds(Set.copyOf(ids)));
    }

    /** 加行锁查询未删除部门状态，供用户挂靠部门时校验。 */
    @Override
    public Optional<DeptFact> lockDeptForUpdate(long deptId) {
        return Optional.ofNullable(mapper.selectDeptForUpdate(deptId));
    }

    /** 删除用户前的部门负责人引用检查，按“先锁部门、再锁用户”顺序加锁。 */
    @Override
    public boolean hasLeaderReferenceForUpdate(long userId) {
        return mapper.selectLeaderDeptIdForUpdate(userId) != null;
    }

    /** 持久化对象转领域聚合。 */
    private static Dept toDomain(DeptPO row) {
        return Dept.restore(row.getId(), row.getParentId(), row.getAncestors(), row.getName(),
                row.getLeaderUserId(), row.getSort(), row.getStatus());
    }

    /** 持久化对象转查询视图。 */
    private static DeptView toView(DeptPO row) {
        return new DeptView(row.getId(), row.getParentId(), row.getName(), row.getLeaderUserId(),
                row.getSort(), row.getStatus(), row.getCreateTime());
    }
}
