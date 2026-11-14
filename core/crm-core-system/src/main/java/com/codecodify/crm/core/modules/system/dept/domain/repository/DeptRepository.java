package com.codecodify.crm.core.modules.system.dept.domain.repository;

import com.codecodify.crm.core.modules.system.dept.domain.model.Dept;

import java.time.Instant;
import java.util.Optional;

/** 部门仓储接口，供应用服务在事务内调用，不暴露 ORM 类型。 */
public interface DeptRepository {

    /** 按主键加行锁查询未删除部门（创建时锁父行，更新/删除时锁目标行）。 */
    Optional<Dept> lockById(long id);

    /** 在锁定父行后实时检查是否存在未删除子部门（避免读取外层 REPEATABLE READ 事务的旧数据）。 */
    boolean hasChildrenForUpdate(long parentId);

    /** 插入新建聚合，按既有雪花配置分配 ID，写入创建及更新审计。 */
    long create(Dept dept, long operator, Instant now);

    /** 只更新聚合的本次变更及更新审计；未命中有效行返回 false。 */
    boolean update(Dept dept, long operator, Instant now);

    /** 同一 SQL 写删除标记及更新审计；时刻须已截断至毫秒。 */
    boolean delete(long id, long operator, Instant now);
}
