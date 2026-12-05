package com.codecodify.crm.core.modules.inquiry.inbox.application.dto;

import java.time.Instant;

/**
 * 已登记首次回复的询盘的时长计算输入：负责人、创建时刻与首次回复时刻（供按负责人工作作息计算工作时间内的首响时长）。
 */
public record InquiryFirstReplyView(Long ownerUserId, Instant createTime, Instant firstReplyAt) {
}
