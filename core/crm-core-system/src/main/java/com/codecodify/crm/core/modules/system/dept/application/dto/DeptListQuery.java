package com.codecodify.crm.core.modules.system.dept.application.dto;

/**
 * 部门列表查询条件。
 *
 * @param name   名称模糊匹配，可为空
 * @param status 状态精确匹配，可为空
 */
public record DeptListQuery(String name, Integer status) {
}
