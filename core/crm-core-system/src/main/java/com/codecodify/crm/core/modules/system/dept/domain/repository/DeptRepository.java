package com.codecodify.crm.core.modules.system.dept.domain.repository;

import com.codecodify.crm.core.modules.system.dept.domain.model.Dept;

import java.time.Instant;
import java.util.Optional;

/** 部门写入与一致性契约；调用方在应用事务内使用，不暴露 ORM 类型。 */
public interface DeptRepository {

    /** 加行锁当前读未删除目标；用于创建锁父行、更新/删除锁目标行。 */
    Optional<Dept> lockById(long id);

    /** 调用方已锁父行；以有界当前读检查未删除子部门，不能读旧 RR 快照。 */
    boolean hasChildrenForUpdate(long parentId);

    /** 插入新建聚合，按既有雪花配置分配 ID，写入创建及更新审计。 */
    long create(Dept dept, long operator, Instant now);

    /** 只更新聚合的本次变更及更新审计；未命中有效行返回 false。 */
    boolean update(Dept dept, long operator, Instant now);

    /** 同一 SQL 写删除标记及更新审计；时刻须已截断至毫秒。 */
    boolean delete(long id, long operator, Instant now);
}
