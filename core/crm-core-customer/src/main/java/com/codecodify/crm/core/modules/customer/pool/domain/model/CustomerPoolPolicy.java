package com.codecodify.crm.core.modules.customer.pool.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;

/**
 * 客户公海流转与私海额度规则领域策略对象（纯 Java 充血模型）：
 * 内聚封装按等级计算未跟进回收截止时间、未成交回收截止时间、预警窗口判定、
 * 原负责人冷却期校验、私海持有上限、锁定上限与自然月领取上限校验。
 */
public final class CustomerPoolPolicy {

    public static final long SINGLETON_CONFIG_ID = 1L;
    public static final String DEFAULT_LEVEL_FOLLOW_DAYS_JSON =
            "{\"A\":60,\"B\":30,\"C\":15,\"D\":15,\"E\":30}";
    private static final Set<String> VALID_LEVELS = Set.of("A", "B", "C", "D", "E");

    private final boolean enabled;
    private final int defaultFollowExpireDays;
    private final int defaultDealExpireDays;
    private final String levelFollowDaysJson;
    private final Map<String, Integer> levelFollowDays;
    private final int notifyDays;
    private final int cooldownDays;
    private final int maxOwnerCount;
    private final boolean dealCountInLimit;
    private final int maxLockCount;
    private final int maxClaimPerMonth;

    public CustomerPoolPolicy(
            boolean enabled,
            int defaultFollowExpireDays,
            int defaultDealExpireDays,
            String levelFollowDaysJson,
            int notifyDays,
            int cooldownDays,
            int maxOwnerCount,
            boolean dealCountInLimit,
            int maxLockCount,
            int maxClaimPerMonth) {
        requireRange(defaultFollowExpireDays, 1, 3_650, "defaultFollowExpireDays");
        requireRange(defaultDealExpireDays, 1, 3_650, "defaultDealExpireDays");
        requireRange(notifyDays, 1, 90, "notifyDays");
        requireRange(cooldownDays, 0, 365, "cooldownDays");
        requireRange(maxOwnerCount, 1, 100_000, "maxOwnerCount");
        requireRange(maxLockCount, 0, 10_000, "maxLockCount");
        requireRange(maxClaimPerMonth, 1, 100_000, "maxClaimPerMonth");

        Map<String, Integer> parsedMap = parseLevelFollowDays(levelFollowDaysJson);
        this.enabled = enabled;
        this.defaultFollowExpireDays = defaultFollowExpireDays;
        this.defaultDealExpireDays = defaultDealExpireDays;
        this.levelFollowDays = Map.copyOf(parsedMap);
        this.levelFollowDaysJson = formatLevelFollowDaysJson(parsedMap);
        this.notifyDays = notifyDays;
        this.cooldownDays = cooldownDays;
        this.maxOwnerCount = maxOwnerCount;
        this.dealCountInLimit = dealCountInLimit;
        this.maxLockCount = maxLockCount;
        this.maxClaimPerMonth = maxClaimPerMonth;
    }

    /** 构造系统默认公海与额度策略。 */
    public static CustomerPoolPolicy defaultPolicy() {
        return new CustomerPoolPolicy(
                true, 30, 90, DEFAULT_LEVEL_FOLLOW_DAYS_JSON,
                3, 15, 300, false, 20, 50);
    }

    /** 获取指定客户等级对应的未跟进回收天数，未单独配置该等级时回退默认未跟进天数。 */
    public int followExpireDaysFor(String level) {
        if (level == null || level.isBlank()) {
            return defaultFollowExpireDays;
        }
        return levelFollowDays.getOrDefault(level.trim().toUpperCase(Locale.ROOT), defaultFollowExpireDays);
    }

    /** 计算未跟进回收截止时刻：基准时间取 max(ownerTime, contactLastTime)。 */
    public Instant followExpireAt(String level, Instant ownerTime, Instant contactLastTime) {
        Instant baseline = maxInstant(ownerTime, contactLastTime);
        if (baseline == null) {
            return null;
        }
        return baseline.plus(Duration.ofDays(followExpireDaysFor(level)));
    }

    /** 计算未成交回收截止时刻：基准时间取 ownerTime。 */
    public Instant dealExpireAt(Instant ownerTime) {
        if (ownerTime == null) {
            return null;
        }
        return ownerTime.plus(Duration.ofDays(defaultDealExpireDays));
    }

    /** 计算某私海客户的最早自动回收截止时刻（取未跟进截止与未成交截止中的较早者）。 */
    public Instant earliestExpireAt(String level, Instant ownerTime, Instant contactLastTime) {
        Instant followAt = followExpireAt(level, ownerTime, contactLastTime);
        Instant dealAt = dealExpireAt(ownerTime);
        if (followAt == null) {
            return dealAt;
        }
        if (dealAt == null) {
            return followAt;
        }
        return followAt.isBefore(dealAt) ? followAt : dealAt;
    }

    /**
     * 判断私海客户在给定时刻 now 是否已达到自动回收条件：
     * 公海开关关闭、已成交（dealStatus = true）或已锁定（lockStatus = true）的客户豁免自动回收。
     */
    public boolean isExpired(
            String level,
            boolean dealStatus,
            boolean lockStatus,
            Instant ownerTime,
            Instant contactLastTime,
            Instant now) {
        if (!enabled || dealStatus || lockStatus || now == null) {
            return false;
        }
        Instant expireAt = earliestExpireAt(level, ownerTime, contactLastTime);
        return expireAt != null && !now.isBefore(expireAt);
    }

    /**
     * 判断私海客户是否处于“即将进公海预警”窗口内（距离回收截止时刻不足 notifyDays 天，包含已到期但尚未被后台任务回收的记录）。
     */
    public boolean isExpiringSoon(
            String level,
            boolean dealStatus,
            boolean lockStatus,
            Instant ownerTime,
            Instant contactLastTime,
            Instant now) {
        if (!enabled || dealStatus || lockStatus || now == null) {
            return false;
        }
        Instant expireAt = earliestExpireAt(level, ownerTime, contactLastTime);
        if (expireAt == null) {
            return false;
        }
        Instant warningStart = expireAt.minus(Duration.ofDays(notifyDays));
        return !now.isBefore(warningStart);
    }

    /**
     * 校验公海领取人是否处于原负责人冷却期内（主管分配不调用此校验）：
     * 当 enabled 为 true 且 cooldownDays > 0 时，若领取人即 preOwnerUserId 且未满冷却天数，抛出 CUSTOMER_CLAIM_IN_COOLDOWN。
     */
    public void assertNotInCooldown(
            long claimerUserId,
            Long preOwnerUserId,
            Instant poolEnteredTime,
            Instant now) {
        if (!enabled || cooldownDays <= 0 || preOwnerUserId == null || poolEnteredTime == null || now == null) {
            return;
        }
        if (Objects.equals(claimerUserId, preOwnerUserId)) {
            Instant cooldownUntil = poolEnteredTime.plus(Duration.ofDays(cooldownDays));
            if (cooldownUntil.isAfter(now)) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_CLAIM_IN_COOLDOWN);
            }
        }
    }

    /** 校验负责人名下私海客户持有数（加上本次新增数量 additionalCount）是否超过上限。 */
    public void assertOwnerQuotaAvailable(long currentOwnedCount, int additionalCount) {
        if (additionalCount <= 0) {
            return;
        }
        if (currentOwnedCount + additionalCount > maxOwnerCount) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_OWNER_LIMIT_EXCEEDED);
        }
    }

    /** 校验业务员当月主动领取公海客户次数是否已达上限。 */
    public void assertMonthlyClaimQuotaAvailable(long currentMonthClaimCount) {
        if (currentMonthClaimCount >= maxClaimPerMonth) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_MONTHLY_CLAIM_LIMIT_EXCEEDED);
        }
    }

    /** 校验员工当前已锁定的私海客户数量是否已达上限。 */
    public void assertLockQuotaAvailable(long currentLockedCount) {
        if (currentLockedCount >= maxLockCount) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_LOCK_LIMIT_EXCEEDED);
        }
    }

    /** 按指定时区计算给定 UTC 时刻所属的自然月整数（如 202611）。 */
    public static int computeYearMonth(Instant instant, ZoneId zone) {
        ZonedDateTime zdt = instant.atZone(zone == null ? ZoneId.of("UTC") : zone);
        return zdt.getYear() * 100 + zdt.getMonthValue();
    }

    public boolean enabled() {
        return enabled;
    }

    public int defaultFollowExpireDays() {
        return defaultFollowExpireDays;
    }

    public int defaultDealExpireDays() {
        return defaultDealExpireDays;
    }

    public String levelFollowDaysJson() {
        return levelFollowDaysJson;
    }

    public Map<String, Integer> levelFollowDays() {
        return levelFollowDays;
    }

    public int notifyDays() {
        return notifyDays;
    }

    public int cooldownDays() {
        return cooldownDays;
    }

    public int maxOwnerCount() {
        return maxOwnerCount;
    }

    public boolean dealCountInLimit() {
        return dealCountInLimit;
    }

    public int maxLockCount() {
        return maxLockCount;
    }

    public int maxClaimPerMonth() {
        return maxClaimPerMonth;
    }

    private static Instant maxInstant(Instant a, Instant b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.isAfter(b) ? a : b;
    }

    private static void requireRange(int value, int min, int max, String field) {
        if (value < min || value > max) {
            throw new InvalidParameterException(field + " 必须在 " + min + ".." + max + " 之间");
        }
    }

    private static Map<String, Integer> parseLevelFollowDays(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("levelFollowDaysJson 不能为空");
        }
        String stripped = raw.trim();
        if (stripped.startsWith("{") && stripped.endsWith("}")) {
            stripped = stripped.substring(1, stripped.length() - 1).trim();
        }
        if (stripped.isEmpty()) {
            return Map.of();
        }
        Map<String, Integer> parsed = new LinkedHashMap<>();
        String[] entries = stripped.split(",");
        for (String entry : entries) {
            String item = entry.trim();
            if (item.isEmpty()) {
                continue;
            }
            int colon = item.indexOf(':');
            if (colon <= 0 || colon == item.length() - 1) {
                throw new InvalidParameterException("levelFollowDaysJson 格式不合法：" + raw);
            }
            String key = unquote(item.substring(0, colon).trim()).toUpperCase(Locale.ROOT);
            if (!VALID_LEVELS.contains(key)) {
                throw new InvalidParameterException("levelFollowDaysJson 仅支持等级 A..E：" + key);
            }
            String valText = unquote(item.substring(colon + 1).trim());
            int days;
            try {
                days = Integer.parseInt(valText);
            } catch (NumberFormatException _) {
                throw new InvalidParameterException("levelFollowDaysJson 天数必须是整数：" + valText);
            }
            requireRange(days, 1, 3_650, "levelFollowDays[" + key + "]");
            parsed.put(key, days);
        }
        Map<String, Integer> ordered = new LinkedHashMap<>();
        for (String level : new String[]{"A", "B", "C", "D", "E"}) {
            if (parsed.containsKey(level)) {
                ordered.put(level, parsed.get(level));
            }
        }
        return ordered;
    }

    private static String unquote(String s) {
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\""))
                || (s.startsWith("'") && s.endsWith("'")))) {
            return s.substring(1, s.length() - 1).trim();
        }
        return s;
    }

    private static String formatLevelFollowDaysJson(Map<String, Integer> map) {
        StringJoiner joiner = new StringJoiner(",", "{", "}");
        for (var entry : map.entrySet()) {
            joiner.add("\"" + entry.getKey() + "\":" + entry.getValue());
        }
        return joiner.toString();
    }
}
