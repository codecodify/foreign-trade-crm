package com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolConfigView;
import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 对应数据库表 {@code crm_customer_pool_config}（单行配置主键固定为 1）。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_customer_pool_config")
public class CustomerPoolConfigPO {

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    private Boolean enabled;

    private Integer defaultFollowExpireDays;

    private Integer defaultDealExpireDays;

    private String levelFollowDaysJson;

    private Integer notifyDays;

    private Integer cooldownDays;

    private Integer maxOwnerCount;

    private Boolean dealCountInLimit;

    private Integer maxLockCount;

    private Integer maxClaimPerMonth;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    /** 构造默认公海配置持久化对象（当单行配置尚未落库时补写默认记录）。 */
    static CustomerPoolConfigPO fromPolicy(CustomerPoolPolicy policy, long operator, Instant now) {
        var po = new CustomerPoolConfigPO();
        po.setId(CustomerPoolPolicy.SINGLETON_CONFIG_ID);
        po.setEnabled(policy.enabled());
        po.setDefaultFollowExpireDays(policy.defaultFollowExpireDays());
        po.setDefaultDealExpireDays(policy.defaultDealExpireDays());
        po.setLevelFollowDaysJson(policy.levelFollowDaysJson());
        po.setNotifyDays(policy.notifyDays());
        po.setCooldownDays(policy.cooldownDays());
        po.setMaxOwnerCount(policy.maxOwnerCount());
        po.setDealCountInLimit(policy.dealCountInLimit());
        po.setMaxLockCount(policy.maxLockCount());
        po.setMaxClaimPerMonth(policy.maxClaimPerMonth());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    /** 还原为领域策略对象。 */
    CustomerPoolPolicy toPolicy() {
        return new CustomerPoolPolicy(
                Boolean.TRUE.equals(enabled),
                defaultFollowExpireDays == null ? 30 : defaultFollowExpireDays,
                defaultDealExpireDays == null ? 90 : defaultDealExpireDays,
                levelFollowDaysJson == null ? CustomerPoolPolicy.DEFAULT_LEVEL_FOLLOW_DAYS_JSON : levelFollowDaysJson,
                notifyDays == null ? 3 : notifyDays,
                cooldownDays == null ? 15 : cooldownDays,
                maxOwnerCount == null ? 300 : maxOwnerCount,
                Boolean.TRUE.equals(dealCountInLimit),
                maxLockCount == null ? 20 : maxLockCount,
                maxClaimPerMonth == null ? 50 : maxClaimPerMonth);
    }

    /** 转换为应用层只读视图。 */
    PoolConfigView toView() {
        return new PoolConfigView(
                id == null ? CustomerPoolPolicy.SINGLETON_CONFIG_ID : id,
                Boolean.TRUE.equals(enabled),
                defaultFollowExpireDays == null ? 30 : defaultFollowExpireDays,
                defaultDealExpireDays == null ? 90 : defaultDealExpireDays,
                levelFollowDaysJson == null ? CustomerPoolPolicy.DEFAULT_LEVEL_FOLLOW_DAYS_JSON : levelFollowDaysJson,
                notifyDays == null ? 3 : notifyDays,
                cooldownDays == null ? 15 : cooldownDays,
                maxOwnerCount == null ? 300 : maxOwnerCount,
                Boolean.TRUE.equals(dealCountInLimit),
                maxLockCount == null ? 20 : maxLockCount,
                maxClaimPerMonth == null ? 50 : maxClaimPerMonth,
                updateTime);
    }

    /** 将领域默认策略转换为默认只读视图。 */
    static PoolConfigView defaultView() {
        CustomerPoolPolicy policy = CustomerPoolPolicy.defaultPolicy();
        return new PoolConfigView(
                CustomerPoolPolicy.SINGLETON_CONFIG_ID,
                policy.enabled(),
                policy.defaultFollowExpireDays(),
                policy.defaultDealExpireDays(),
                policy.levelFollowDaysJson(),
                policy.notifyDays(),
                policy.cooldownDays(),
                policy.maxOwnerCount(),
                policy.dealCountInLimit(),
                policy.maxLockCount(),
                policy.maxClaimPerMonth(),
                null);
    }
}
