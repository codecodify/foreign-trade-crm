package com.codecodify.crm.core.modules.order.contract.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.order.OrderErrorCodes;

import java.util.Locale;

/**
 * 外贸销售订单业务履约状态枚举（对齐业务规则手册 §2.6 状态流转矩阵与确认锁定规则，遵循 Tell, Don't Ask 原则）。
 */
public enum OrderFulfillmentStatus {

    /** 0 - 待确认（初始履约状态，未锁定）。 */
    PENDING_CONFIRM(0, "PENDING_CONFIRM", "待确认"),

    /** 1 - 已确认（确认后锁定订单，严禁再编辑、撤回或删除）。 */
    CONFIRMED(1, "CONFIRMED", "已确认"),

    /** 2 - 生产中（工厂排产与生产阶段）。 */
    IN_PRODUCTION(2, "IN_PRODUCTION", "生产中"),

    /** 3 - 待出运（备货完成待订舱装船）。 */
    READY_TO_SHIP(3, "READY_TO_SHIP", "待出运"),

    /** 4 - 已出运（已装船出运）。 */
    SHIPPED(4, "SHIPPED", "已出运"),

    /** 5 - 已完成（履约完毕，终态）。 */
    COMPLETED(5, "COMPLETED", "已完成"),

    /** 6 - 已取消（订单取消，终态）。 */
    CANCELLED(6, "CANCELLED", "已取消");

    private final int code;
    private final String codeName;
    private final String label;

    OrderFulfillmentStatus(int code, String codeName, String label) {
        this.code = code;
        this.codeName = codeName;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String codeName() {
        return codeName;
    }

    public String label() {
        return label;
    }

    public static OrderFulfillmentStatus fromCode(int code) {
        return switch (code) {
            case 0 -> PENDING_CONFIRM;
            case 1 -> CONFIRMED;
            case 2 -> IN_PRODUCTION;
            case 3 -> READY_TO_SHIP;
            case 4 -> SHIPPED;
            case 5 -> COMPLETED;
            case 6 -> CANCELLED;
            default -> throw new InvalidParameterException("不支持的订单履约状态码：" + code);
        };
    }

    public static OrderFulfillmentStatus fromName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("targetFulfillmentStatus 不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "PENDING_CONFIRM" -> PENDING_CONFIRM;
            case "CONFIRMED" -> CONFIRMED;
            case "IN_PRODUCTION" -> IN_PRODUCTION;
            case "READY_TO_SHIP" -> READY_TO_SHIP;
            case "SHIPPED" -> SHIPPED;
            case "COMPLETED" -> COMPLETED;
            case "CANCELLED" -> CANCELLED;
            default -> throw new InvalidParameterException("不支持的目标订单履约状态：" + raw);
        };
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }

    /** 校验当前处于“待确认”状态（允许执行确认并锁定）。 */
    public void assertConfirmable() {
        if (this != PENDING_CONFIRM) {
            throw new BusinessException(OrderErrorCodes.ORDER_INVALID_FULFILLMENT_TRANSITION);
        }
    }

    /**
     * 按外贸订单状态流转矩阵校验从当前履约状态流转到目标状态是否合法：
     * <ul>
     *     <li>{@code CONFIRMED -> IN_PRODUCTION / READY_TO_SHIP / COMPLETED}</li>
     *     <li>{@code IN_PRODUCTION -> READY_TO_SHIP}</li>
     *     <li>{@code READY_TO_SHIP -> SHIPPED}</li>
     *     <li>{@code SHIPPED -> COMPLETED}</li>
     * </ul>
     */
    public void assertTransitionTo(OrderFulfillmentStatus target) {
        if (target == null || target == this) {
            throw new BusinessException(OrderErrorCodes.ORDER_INVALID_FULFILLMENT_TRANSITION);
        }
        boolean allowed = switch (this) {
            case CONFIRMED -> target == IN_PRODUCTION || target == READY_TO_SHIP || target == COMPLETED;
            case IN_PRODUCTION -> target == READY_TO_SHIP;
            case READY_TO_SHIP -> target == SHIPPED;
            case SHIPPED -> target == COMPLETED;
            case PENDING_CONFIRM, COMPLETED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new BusinessException(OrderErrorCodes.ORDER_INVALID_FULFILLMENT_TRANSITION);
        }
    }

    /** 校验当前履约状态允许被取消（已完成或已取消的终态订单不可取消）。 */
    public void assertCancellable() {
        if (isTerminal()) {
            throw new BusinessException(OrderErrorCodes.ORDER_INVALID_FULFILLMENT_TRANSITION);
        }
    }
}
