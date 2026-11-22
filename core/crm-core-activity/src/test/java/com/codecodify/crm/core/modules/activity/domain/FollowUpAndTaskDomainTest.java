package com.codecodify.crm.core.modules.activity.domain;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUp;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpBizType;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpTarget;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpWay;
import com.codecodify.crm.core.modules.activity.task.domain.model.ActivityTask;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskPriority;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskStatus;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskType;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link FollowUp}、{@link FollowUpTarget} 与 {@link ActivityTask} 领域模型单元测试。
 */
class FollowUpAndTaskDomainTest {

    private static final Instant NOW = Instant.parse("2026-11-22T09:00:00Z");

    @Test
    void followUpTargetEnforcesCustomerIdAndContactIdInvariants() {
        FollowUpTarget customerTarget = new FollowUpTarget(FollowUpBizType.CUSTOMER, 100L, null, 200L);
        assertThat(customerTarget.customerId()).isEqualTo(100L);
        assertThat(customerTarget.contactId()).isEqualTo(200L);

        assertThatThrownBy(() -> new FollowUpTarget(FollowUpBizType.CUSTOMER, 100L, 999L, null))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> new FollowUpTarget(FollowUpBizType.LEAD, 100L, null, 200L))
                .isInstanceOf(InvalidParameterException.class);
    }

    @Test
    void followUpRejectsNextContactTimeNotAfterFollowUpTimeAndTracksChanges() {
        FollowUpTarget target = new FollowUpTarget(FollowUpBizType.CUSTOMER, 100L, 100L, null);

        assertThatThrownBy(() -> FollowUp.create(
                target, FollowUpWay.EMAIL, "发送报价单", NOW, NOW, 10L, 100L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ActivityErrorCodes.FOLLOW_UP_NEXT_TIME_INVALID.code());

        FollowUp restored = FollowUp.restore(
                1L, target, FollowUpWay.EMAIL, "首次邮件沟通",
                NOW, NOW.plus(Duration.ofDays(3)), 10L, 100L);

        restored.update(
                FieldChange.of("WHATSAPP"),
                FieldChange.of("客户确认收到样品"),
                FieldChange.of(500L),
                FieldChange.of(NOW.plus(Duration.ofDays(7))));

        assertThat(restored.followUpWay()).isEqualTo(FollowUpWay.WHATSAPP);
        assertThat(restored.content()).isEqualTo("客户确认收到样品");
        assertThat(restored.contactId()).isEqualTo(500L);
        assertThat(restored.changes()).containsExactlyInAnyOrder(
                FollowUp.Change.FOLLOW_UP_WAY,
                FollowUp.Change.CONTENT,
                FollowUp.Change.CONTACT_ID,
                FollowUp.Change.NEXT_CONTACT_TIME);
    }

    @Test
    void activityTaskStateTransitionsPreventIllegalReopenOrEditAfterTerminalState() {
        ActivityTask task = ActivityTask.restore(
                10L, "寄送光模块样品", "顺丰国际",
                TaskType.SAMPLE, TaskPriority.HIGH, TaskStatus.PENDING,
                NOW.plus(Duration.ofDays(2)), null,
                "customer", 100L, 100L, null, null, 10L, 100L);

        task.complete(NOW);
        assertThat(task.status()).isEqualTo(TaskStatus.COMPLETED);
        assertThat(task.completedTime()).isEqualTo(NOW);

        assertThatThrownBy(() -> task.complete(NOW))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ActivityErrorCodes.TASK_ALREADY_COMPLETED.code());

        assertThatThrownBy(task::cancel)
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ActivityErrorCodes.TASK_ALREADY_COMPLETED.code());

        assertThatThrownBy(() -> task.update(
                FieldChange.of("尝试修改已完成任务"),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent()))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ActivityErrorCodes.TASK_ALREADY_COMPLETED.code());
    }
}
