package com.codecodify.crm.core.modules.system.user.domain.repository;

import com.codecodify.crm.core.modules.system.user.domain.model.User;

import java.time.Instant;
import java.util.Optional;

/** 用户仓储接口，供应用服务在事务内调用，不暴露 ORM 类型。 */
public interface UserRepository {

    /** 按主键加行锁查询未删除用户（用于更新、改密、状态变更及删除前锁定目标行）。 */
    Optional<User> lockById(long id);

    /** 插入新用户并返回数据库分配的雪花 ID，写入创建及更新审计。 */
    long create(User user, long operator, Instant now);

    /** 只更新聚合的本次变更及更新审计；未命中有效行返回 false。 */
    boolean update(User user, long operator, Instant now);

    /** 同一 SQL 写删除标记及更新审计；时刻须已截断至毫秒。 */
    boolean delete(long id, long operator, Instant now);
}
