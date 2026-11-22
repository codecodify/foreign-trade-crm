package com.codecodify.crm.core.modules.activity.reminder.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;
import com.codecodify.crm.core.modules.activity.api.ReminderProvider;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderItemDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderPageDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderType;
import com.codecodify.crm.core.modules.activity.reminder.application.dto.ReminderItemView;
import com.codecodify.crm.core.modules.activity.reminder.application.dto.ReminderPageView;
import com.codecodify.crm.core.modules.activity.reminder.application.dto.ReminderSummaryView;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 统一提醒中心应用服务：
 * 收集所有注册的 {@link ReminderProvider}，校验每种 {@link ReminderType} 最多只有一个提供者，
 * 并对外提供角标汇总与分类分页查询。
 */
@Service
public class ReminderApplicationService {

    private final Map<ReminderType, ReminderProvider> providersByType;
    private final CurrentUserAccessor currentUserAccessor;

    public ReminderApplicationService(
            List<ReminderProvider> providers,
            CurrentUserAccessor currentUserAccessor) {
        this.currentUserAccessor = Objects.requireNonNull(currentUserAccessor, "currentUserAccessor 不能为空");
        EnumMap<ReminderType, ReminderProvider> map = new EnumMap<>(ReminderType.class);
        if (providers != null) {
            for (ReminderProvider provider : providers) {
                ReminderType type = Objects.requireNonNull(provider.reminderType(), "reminderType 不能为空");
                ReminderProvider previous = map.putIfAbsent(type, provider);
                if (previous != null) {
                    throw new IllegalStateException("重复注册了相同提醒类型的 ReminderProvider：" + type);
                }
            }
        }
        this.providersByType = Map.copyOf(map);
    }

    /** 查询当前登录用户的全部提醒类型数量汇总及总待处理数。 */
    public ReminderSummaryView getSummary() {
        long currentUserId = requireCurrentUserId();
        Map<String, Long> counts = new LinkedHashMap<>();
        long total = 0L;
        for (ReminderType type : ReminderType.values()) {
            ReminderProvider provider = providersByType.get(type);
            long count = provider == null ? 0L : Math.max(0L, provider.countReminders(currentUserId));
            if (provider != null || count > 0L) {
                counts.put(type.name(), count);
                total += count;
            }
        }
        return new ReminderSummaryView(total, counts);
    }

    /** 按指定提醒类型分页查询当前登录用户的提醒明细列表。 */
    public ReminderPageView getReminderPage(String rawType, int pageNo, int pageSize) {
        if (pageNo < 1) {
            throw new InvalidParameterException("pageNo 最小为 1");
        }
        int normalizedSize = PageSize.normalize(pageSize);
        ReminderType type = parseReminderType(rawType);
        long currentUserId = requireCurrentUserId();

        ReminderProvider provider = providersByType.get(type);
        if (provider == null) {
            return new ReminderPageView(0L, List.of());
        }
        ReminderPageDto page = provider.queryReminders(currentUserId, pageNo, normalizedSize);
        List<ReminderItemView> items = page.items().stream()
                .map(ReminderApplicationService::toView)
                .toList();
        return new ReminderPageView(page.total(), items);
    }

    private long requireCurrentUserId() {
        return currentUserAccessor.getCurrentUser()
                .filter(u -> !u.passwordChangeRequired())
                .map(LoginUser::id)
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
    }

    private static ReminderType parseReminderType(String rawType) {
        try {
            return ReminderType.fromCode(rawType);
        } catch (InvalidParameterException _) {
            throw new BusinessException(ActivityErrorCodes.REMINDER_TYPE_INVALID);
        }
    }

    private static ReminderItemView toView(ReminderItemDto dto) {
        return new ReminderItemView(
                dto.reminderType().name(),
                dto.bizType(),
                dto.bizId(),
                dto.customerId(),
                dto.title(),
                dto.subtitle(),
                dto.referenceTime());
    }
}
