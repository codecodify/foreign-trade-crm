package com.codecodify.crm.core.modules.system.dept.application.dto;

import java.time.Instant;

/** 应用内部的不可变部门查询视图，不暴露 ORM 或领域可变对象。 */
public record DeptView(long id, long parentId, String name, Long leaderUserId,
                       int sort, int status, Instant createTime) {
}
