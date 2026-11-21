package com.codecodify.crm.core.modules.system.datapermission.application.port;

import com.codecodify.crm.core.modules.system.datapermission.application.dto.BizMemberItem;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** 业务记录协作成员持久化端口。 */
public interface BizMemberPort {

    /** 新增或更新指定记录与员工的协作权限级别。 */
    void upsert(String bizType, long bizId, long userId, int permissionLevel, long operatorId, Instant now);

    /** 逻辑删除指定记录与员工的协作关系，返回受影响行数。 */
    int deleteByMember(String bizType, long bizId, long userId, long operatorId, Instant now);

    /** 查询指定业务记录的有效协作成员列表，按主键升序。 */
    List<BizMemberItem> findActiveMembers(String bizType, long bizId);

    /** 查询指定员工在业务记录中的有效协作权限级别。 */
    Optional<Integer> findPermissionLevel(String bizType, long bizId, long userId);
}
