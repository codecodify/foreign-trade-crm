package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

/**
 * 按某个分组取值计数的一行（如国家或地区、客户来源）。
 *
 * @param label 分组取值；为空表示客户未填写该项
 */
public record LabelCountItemView(String label, long count) {
}
