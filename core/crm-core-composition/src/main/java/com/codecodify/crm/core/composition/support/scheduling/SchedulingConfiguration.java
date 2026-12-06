package com.codecodify.crm.core.composition.support.scheduling;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 后台定时任务配置入口：按 {@code crm.scheduling.enabled=true} 显式启用定时调度与各周期性检查任务。
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "crm.scheduling.enabled", havingValue = "true", matchIfMissing = false)
@Import({CustomerPoolRecycleScheduler.class, MailSyncScheduler.class})
public class SchedulingConfiguration {
}
