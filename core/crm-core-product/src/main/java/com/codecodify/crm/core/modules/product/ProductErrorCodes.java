package com.codecodify.crm.core.modules.product;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Product（产品分类、外贸产品档案与阶梯定价）模块错误码，统一使用 1005xxxxxx 段：
 * 1005000xxx 为模块通用并发冲突，1005001xxx 为产品分类，1005002xxx 为产品档案与阶梯定价。
 */
public enum ProductErrorCodes implements ErrorCode {

    // 1005000xxx 通用并发
    PRODUCT_CONCURRENT_MODIFICATION(1_005_000_001, "产品数据并发修改冲突，请重试"),

    // 1005001xxx 产品分类
    CATEGORY_NOT_FOUND(1_005_001_001, "产品分类不存在"),
    CATEGORY_NAME_DUPLICATE(1_005_001_002, "同级下已存在相同名称的产品分类"),
    CATEGORY_CODE_DUPLICATE(1_005_001_003, "产品分类编码已存在"),
    CATEGORY_PARENT_INVALID(1_005_001_004, "父级产品分类不存在或已停用"),
    CATEGORY_CYCLE_DETECTED(1_005_001_005, "不能将产品分类移动到自身或其子分类下"),
    CATEGORY_HAS_CHILDREN(1_005_001_006, "产品分类下存在子分类，无法停用或删除"),
    CATEGORY_HAS_PRODUCTS(1_005_001_007, "产品分类下存在关联产品，无法删除"),
    CATEGORY_DISABLED_CANNOT_ASSIGN(1_005_001_008, "产品分类已停用，不能挂入新产品"),
    CATEGORY_OWNER_INVALID(1_005_001_009, "产品线负责人不存在、已停用或未分配启用部门"),

    // 1005002xxx 产品档案与阶梯定价
    PRODUCT_NOT_FOUND(1_005_002_001, "产品不存在"),
    PRODUCT_SKU_DUPLICATE(1_005_002_002, "产品 SKU 编码已存在"),
    PRODUCT_DISABLED(1_005_002_003, "产品已下架停用，无法参与报价或下单"),
    PRODUCT_PRICE_INVARIANT_VIOLATED(1_005_002_004, "产品价格必须非负，且满足：成本价 <= 底价 <= 基准销售价"),
    PRODUCT_TIER_RANGE_OVERLAP(1_005_002_005, "产品数量价格阶梯区间存在重叠或顺序不合法"),
    PRODUCT_TIER_PRICE_NOT_MONOTONIC(1_005_002_006, "高数量阶梯的销售单价不能高于低数量阶梯的单价"),
    PRODUCT_COST_PRICE_FORBIDDEN(1_005_002_007, "当前角色无权查看或设置产品底价与成本价"),
    PRODUCT_REFERENCED_BY_BIZ(1_005_002_008, "产品已被业务单据引用，无法删除");

    private final int code;
    private final String message;

    ProductErrorCodes(int code, String message) {
        this.code = code;
        this.message = message;
    }

    @Override
    public int code() {
        return code;
    }

    @Override
    public String message() {
        return message;
    }
}
