package com.codecodify.crm.core.modules.system.datapermission.infrastructure.persistence;

import com.codecodify.crm.core.modules.system.datapermission.application.dto.BizMemberItem;
import com.codecodify.crm.core.modules.system.datapermission.application.port.BizMemberPort;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/** 基于 MyBatis-Plus 的业务记录协作成员持久化适配器。 */
@Repository
@RequiredArgsConstructor
public class BizMemberPersistenceAdapter implements BizMemberPort {

    private final BizMemberMapper mapper;

    /** 先加行锁检查有效协作关系，存在则更新权限级别，否则插入新记录；并发唯一键冲突时回锁更新。 */
    @Override
    public void upsert(String bizType, long bizId, long userId, int permissionLevel, long operatorId, Instant now) {
        Instant timestamp = now.truncatedTo(ChronoUnit.MILLIS);
        BizMemberPO existing = mapper.selectActiveForUpdate(bizType, bizId, userId);
        if (existing != null) {
            applyUpdate(existing, permissionLevel, operatorId, timestamp);
            return;
        }
        try {
            BizMemberPO entity = new BizMemberPO();
            entity.setBizType(bizType);
            entity.setBizId(bizId);
            entity.setUserId(userId);
            entity.setPermissionLevel(permissionLevel);
            entity.setCreator(operatorId);
            entity.setCreateTime(timestamp);
            entity.setUpdater(operatorId);
            entity.setUpdateTime(timestamp);
            entity.setDeletedMillis(0L);
            mapper.insert(entity);
        } catch (DuplicateKeyException conflict) {
            // 并发线程同时插入相同 (biz_type, biz_id, user_id, deleted_millis=0) 时回查行锁并覆盖最新级别。
            BizMemberPO concurrent = mapper.selectActiveForUpdate(bizType, bizId, userId);
            if (concurrent == null) {
                throw conflict;
            }
            applyUpdate(concurrent, permissionLevel, operatorId, timestamp);
        }
    }

    /** 逻辑删除成员记录，并把 deleted_millis 置为主键 id 以允许后续重新共享。 */
    @Override
    public int deleteByMember(String bizType, long bizId, long userId, long operatorId, Instant now) {
        return mapper.logicalDelete(bizType, bizId, userId, operatorId, now.truncatedTo(ChronoUnit.MILLIS));
    }

    /** 查询指定业务记录的有效协作成员列表。 */
    @Override
    public List<BizMemberItem> findActiveMembers(String bizType, long bizId) {
        return mapper.selectActiveMembers(bizType, bizId);
    }

    /** 查询指定员工的协作权限级别。 */
    @Override
    public Optional<Integer> findPermissionLevel(String bizType, long bizId, long userId) {
        return Optional.ofNullable(mapper.selectActivePermissionLevel(bizType, bizId, userId));
    }

    private void applyUpdate(BizMemberPO existing, int permissionLevel, long operatorId, Instant timestamp) {
        existing.setPermissionLevel(permissionLevel);
        existing.setUpdater(operatorId);
        existing.setUpdateTime(timestamp);
        mapper.updateById(existing);
    }
}
