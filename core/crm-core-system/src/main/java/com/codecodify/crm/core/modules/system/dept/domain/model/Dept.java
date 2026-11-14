package com.codecodify.crm.core.modules.system.dept.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** 部门领域实体，维护部门层级与状态校验规则，持久化和外部引用检查通过端口完成。 */
public final class Dept {

    /** 根部门固定 ID。 */
    public static final long ROOT_DEPT_ID = 100L;
    /** ancestors 字段最大长度。 */
    public static final int ANCESTORS_MAX_LENGTH = 500;

    /** 本次明确执行的业务变更，保持局部更新及同值赋值的调用意图。 */
    public enum Change {
        /** 名称。 */
        NAME,
        /** 排序。 */
        SORT,
        /** 状态。 */
        STATUS,
        /** 负责人。 */
        LEADER_USER_ID
    }

    /** 新建对象在仓储插入、生成雪花 ID 之前尚无 ID。 */
    private final Long id;
    /** 父部门 ID，根部门为 0。 */
    private final long parentId;
    /** 祖先路径，逗号分隔，如 "0,100"。 */
    private final String ancestors;
    /** 部门名称。 */
    private DeptName name;
    /** 负责人用户 ID，可为空。 */
    private Long leaderUserId;
    /** 排序值，升序。 */
    private int sort;
    /** 部门状态。 */
    private DeptStatus status;
    /** 本次变更字段集合，供仓储按需更新。 */
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Dept(Long id, long parentId, String ancestors, DeptName name,
                 Long leaderUserId, int sort, DeptStatus status) {
        if (name == null || status == null || ancestors == null) {
            throw new IllegalArgumentException("部门名称、状态和祖链不能为空");
        }
        this.id = id;
        this.parentId = parentId;
        this.ancestors = ancestors;
        this.name = name;
        this.leaderUserId = leaderUserId;
        this.sort = sort;
        this.status = status;
    }

    /** 从数据库记录还原部门实体（不计入本次字段变更）。 */
    public static Dept restore(long id, long parentId, String ancestors, String name,
                               Long leaderUserId, int sort, int status) {
        return new Dept(id, parentId, ancestors, new DeptName(name), leaderUserId,
                sort, DeptStatus.fromCode(status));
    }

    /** 创建子部门并拼接祖先路径；调用前应在事务中对父部门加行锁。 */
    public static Dept newChild(Dept parent, DeptName name, Long leaderUserId, int sort, DeptStatus status) {
        if (parent == null || parent.id == null || parent.id == 0L) {
            throw new BusinessException(SystemErrorCodes.DEPT_PARENT_NOT_FOUND);
        }
        String ancestors = parent.ancestors + "," + parent.id;
        if (ancestors.length() > ANCESTORS_MAX_LENGTH) {
            throw new BusinessException(SystemErrorCodes.DEPT_ANCESTORS_TOO_LONG);
        }
        return new Dept(null, parent.id, ancestors, name, leaderUserId, sort, status);
    }

    /** 当前版本不支持调整父部门（传入相同 parentId 视为未修改）。 */
    public void assertParentUnchanged(long requestedParentId) {
        if (requestedParentId != parentId) {
            throw new BusinessException(SystemErrorCodes.DEPT_MOVE_NOT_SUPPORTED);
        }
    }

    /** 修改名称并记录变更。 */
    public void rename(DeptName name) {
        if (name == null) {
            throw new InvalidParameterException("name 不能为空");
        }
        this.name = name;
        changes.add(Change.NAME);
    }

    /** 修改排序并记录变更。 */
    public void changeSort(int sort) {
        this.sort = sort;
        changes.add(Change.SORT);
    }

    /** 修改状态并记录变更。 */
    public void changeStatus(DeptStatus status) {
        if (status == null) {
            throw new InvalidParameterException("status 只允许 0 或 1");
        }
        this.status = status;
        changes.add(Change.STATUS);
    }

    /** 允许清空负责人；有效用户校验由应用端口提供。 */
    public void assignLeader(Long leaderUserId) {
        this.leaderUserId = leaderUserId;
        changes.add(Change.LEADER_USER_ID);
    }

    /** 校验删除目标是否合法（禁止删除根部门）。 */
    public static void assertDeletionTarget(long id) {
        if (id == ROOT_DEPT_ID) {
            throw new BusinessException(SystemErrorCodes.DEPT_ROOT_DELETE_FORBIDDEN);
        }
    }

    /** 校验部门是否允许删除；hasChildren 需在目标部门加锁后实时查询。 */
    public void assertDeletable(boolean hasChildren) {
        assertDeletionTarget(persistedId());
        if (hasChildren) {
            throw new BusinessException(SystemErrorCodes.DEPT_HAS_CHILDREN);
        }
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("新建部门尚未持久化");
        }
        return id;
    }

    public Long id() { return id; }
    public long parentId() { return parentId; }
    public String ancestors() { return ancestors; }
    public DeptName name() { return name; }
    public Long leaderUserId() { return leaderUserId; }
    public int sort() { return sort; }
    public DeptStatus status() { return status; }
    /** 返回本次修改涉及的字段集合（只读）。 */
    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }
}
