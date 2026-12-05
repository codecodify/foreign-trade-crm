package com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codecodify.crm.core.modules.customer.pool.application.dto.OwnerRecordView;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolConfigView;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerClaimLogPort;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerOwnerRecordPort;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerPoolConfigPort;
import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;
import com.codecodify.crm.core.modules.customer.pool.domain.repository.CustomerPoolConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 公海与额度规则配置、归属变更流水与公海领取日志持久化适配器。
 */
@Repository
@RequiredArgsConstructor
public class CustomerPoolPersistenceAdapter
        implements CustomerPoolConfigRepository, CustomerPoolConfigPort,
        CustomerOwnerRecordPort, CustomerClaimLogPort {

    private final CustomerPoolConfigMapper configMapper;
    private final CustomerOwnerRecordMapper ownerRecordMapper;
    private final CustomerClaimLogMapper claimLogMapper;

    @Override
    public CustomerPoolPolicy getPolicy() {
        CustomerPoolConfigPO po = configMapper.selectById(CustomerPoolPolicy.SINGLETON_CONFIG_ID);
        return po == null ? CustomerPoolPolicy.defaultPolicy() : po.toPolicy();
    }

    @Override
    public CustomerPoolPolicy lockPolicy() {
        CustomerPoolConfigPO po = configMapper.selectByIdForUpdate(CustomerPoolPolicy.SINGLETON_CONFIG_ID);
        return po == null ? CustomerPoolPolicy.defaultPolicy() : po.toPolicy();
    }

    @Override
    public boolean savePolicy(CustomerPoolPolicy policy, long operator, Instant now) {
        var update = Wrappers.<CustomerPoolConfigPO>lambdaUpdate()
                .eq(CustomerPoolConfigPO::getId, CustomerPoolPolicy.SINGLETON_CONFIG_ID)
                .set(CustomerPoolConfigPO::getEnabled, policy.enabled())
                .set(CustomerPoolConfigPO::getDefaultFollowExpireDays, policy.defaultFollowExpireDays())
                .set(CustomerPoolConfigPO::getDefaultDealExpireDays, policy.defaultDealExpireDays())
                .set(CustomerPoolConfigPO::getLevelFollowDaysJson, policy.levelFollowDaysJson())
                .set(CustomerPoolConfigPO::getNotifyDays, policy.notifyDays())
                .set(CustomerPoolConfigPO::getCooldownDays, policy.cooldownDays())
                .set(CustomerPoolConfigPO::getMaxOwnerCount, policy.maxOwnerCount())
                .set(CustomerPoolConfigPO::getDealCountInLimit, policy.dealCountInLimit())
                .set(CustomerPoolConfigPO::getMaxLockCount, policy.maxLockCount())
                .set(CustomerPoolConfigPO::getMaxClaimPerMonth, policy.maxClaimPerMonth())
                .set(CustomerPoolConfigPO::getUpdater, operator)
                .set(CustomerPoolConfigPO::getUpdateTime, now);
        if (configMapper.update(null, update) > 0) {
            return true;
        }
        return configMapper.insert(CustomerPoolConfigPO.fromPolicy(policy, operator, now)) > 0;
    }

    @Override
    public PoolConfigView getConfigView() {
        CustomerPoolConfigPO po = configMapper.selectById(CustomerPoolPolicy.SINGLETON_CONFIG_ID);
        return po == null ? CustomerPoolConfigPO.defaultView() : po.toView();
    }

    @Override
    public void appendRecord(
            long customerId,
            int actionType,
            Long fromUserId,
            Long toUserId,
            long operatorUserId,
            String reason,
            Instant createTime) {
        ownerRecordMapper.insert(CustomerOwnerRecordPO.fromNew(
                customerId, actionType, fromUserId, toUserId, operatorUserId, reason, createTime));
    }

    @Override
    public List<OwnerRecordView> listByCustomerId(long customerId) {
        var condition = Wrappers.<CustomerOwnerRecordPO>lambdaQuery()
                .eq(CustomerOwnerRecordPO::getCustomerId, customerId)
                .orderByDesc(CustomerOwnerRecordPO::getCreateTime)
                .orderByDesc(CustomerOwnerRecordPO::getId);
        return ownerRecordMapper.selectList(condition).stream()
                .map(CustomerOwnerRecordPO::toView)
                .toList();
    }

    @Override
    public long countByFromUser(Collection<Integer> actionTypes, Instant startTime, Instant endTime,
                                Collection<Long> userIds) {
        return ownerRecordMapper.countByFromUser(actionTypes, startTime, endTime, userIds);
    }

    @Override
    public long countByToUser(Collection<Integer> actionTypes, Instant startTime, Instant endTime,
                              Collection<Long> userIds) {
        return ownerRecordMapper.countByToUser(actionTypes, startTime, endTime, userIds);
    }

    @Override
    public long countClaimedThenDealt(Instant startTime, Instant endTime, Collection<Long> userIds) {
        return ownerRecordMapper.countClaimedThenDealt(startTime, endTime, userIds);
    }

    @Override
    public void appendClaimLog(long customerId, long userId, int claimYearMonth, Instant claimTime) {
        claimLogMapper.insert(CustomerClaimLogPO.fromNew(customerId, userId, claimYearMonth, claimTime));
    }

    @Override
    public long countMonthlyClaims(long userId, int claimYearMonth) {
        return claimLogMapper.countByUserAndMonth(userId, claimYearMonth);
    }
}
