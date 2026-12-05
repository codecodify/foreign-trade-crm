package com.codecodify.crm.core.modules.activity.followup.adapter.api;

import com.codecodify.crm.core.modules.activity.api.ActivityApi;
import com.codecodify.crm.core.modules.activity.api.dto.FollowUpDto;
import com.codecodify.crm.core.modules.activity.api.dto.FollowUpStatisticsDto;
import com.codecodify.crm.core.modules.activity.followup.application.FollowUpApplicationService;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPlanStatisticsView;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Activity 对外公开 Java 接口实现，仅调用本模块应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class ActivityApiImpl implements ActivityApi {

    private final FollowUpApplicationService followUpService;

    @Override
    public List<FollowUpDto> listFollowUpsByBiz(String bizType, long bizId) {
        if (bizType == null || bizType.isBlank() || bizId <= 0L) {
            return List.of();
        }
        return List.copyOf(followUpService.listFollowUpsByBizRaw(bizType, bizId).stream()
                .map(ActivityApiImpl::toDto)
                .toList());
    }

    @Override
    public int migrateFollowUps(
            String sourceBizType,
            long sourceBizId,
            String targetBizType,
            long targetBizId,
            Long targetCustomerId) {
        return followUpService.migrateFollowUps(
                sourceBizType, sourceBizId, targetBizType, targetBizId, targetCustomerId);
    }

    @Override
    public long countFollowUpsByOwner(long ownerUserId, Instant startTime, Instant endTime) {
        return followUpService.countFollowUpsByOwner(ownerUserId, startTime, endTime);
    }

    @Override
    public FollowUpStatisticsDto getFollowUpStatistics(Instant startTime, Instant endTime) {
        FollowUpPlanStatisticsView view = followUpService.getFollowUpStatisticsRaw(startTime, endTime);
        return new FollowUpStatisticsDto(view.dueCount(), view.doneCount());
    }

    @Override
    public boolean hasActiveBizReferenceForUpdate(String bizType, long bizId) {
        return followUpService.hasActiveBizReferenceForUpdate(bizType, bizId);
    }

    private static FollowUpDto toDto(FollowUpView view) {
        return new FollowUpDto(
                view.id(),
                view.bizType(),
                view.bizId(),
                view.customerId(),
                view.contactId(),
                view.followUpWay(),
                view.content(),
                view.followUpTime(),
                view.nextContactTime(),
                view.ownerUserId(),
                view.deptId(),
                view.createTime());
    }
}
