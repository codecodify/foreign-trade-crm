package com.codecodify.crm.architecture.fixtures.ddd.application.dto.view;

/** 只用于验证 DTO 家族可递归分组，嵌套记录不成为领域模型。 */
public record ItemView(long id, String name, Detail detail) {
    public record Detail(String label) {
    }
}
