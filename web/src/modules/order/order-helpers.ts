import {
  ORDER_APPROVAL_STATUS_LIST,
  ORDER_FULFILLMENT_STATUS_LIST,
  type OrderApprovalStatusMeta,
  type OrderFulfillmentCodeName,
  type OrderFulfillmentStatusMeta,
} from './types';

const DEFAULT_APPROVAL_META = ORDER_APPROVAL_STATUS_LIST[0]!;
const DEFAULT_FULFILLMENT_META = ORDER_FULFILLMENT_STATUS_LIST[0]!;

const APPROVAL_MAP = new Map<number, OrderApprovalStatusMeta>(
  ORDER_APPROVAL_STATUS_LIST.map((item) => [item.code, item]),
);

const FULFILLMENT_MAP = new Map<number, OrderFulfillmentStatusMeta>(
  ORDER_FULFILLMENT_STATUS_LIST.map((item) => [item.code, item]),
);

const FULFILLMENT_BY_NAME = new Map<OrderFulfillmentCodeName, OrderFulfillmentStatusMeta>(
  ORDER_FULFILLMENT_STATUS_LIST.map((item) => [item.codeName, item]),
);

export const ORDER_FULFILLMENT_STEPS: readonly OrderFulfillmentStatusMeta[] =
  ORDER_FULFILLMENT_STATUS_LIST.filter((s) => s.code !== 6);

export function getOrderApprovalMeta(status: number | null | undefined): OrderApprovalStatusMeta {
  if (status === null || status === undefined) {
    return DEFAULT_APPROVAL_META;
  }
  return APPROVAL_MAP.get(status) ?? DEFAULT_APPROVAL_META;
}

export function getOrderFulfillmentMeta(
  status: number | null | undefined,
): OrderFulfillmentStatusMeta {
  if (status === null || status === undefined) {
    return DEFAULT_FULFILLMENT_META;
  }
  return FULFILLMENT_MAP.get(status) ?? DEFAULT_FULFILLMENT_META;
}

export function getOrderFulfillmentMetaByName(
  name: OrderFulfillmentCodeName,
): OrderFulfillmentStatusMeta {
  return FULFILLMENT_BY_NAME.get(name) ?? DEFAULT_FULFILLMENT_META;
}

/** 对齐后端 OrderFulfillmentStatus#assertTransitionTo 状态跃迁矩阵 */
export function getAllowedNextFulfillmentStatuses(
  fulfillmentStatus: number,
): OrderFulfillmentStatusMeta[] {
  let names: OrderFulfillmentCodeName[];
  switch (fulfillmentStatus) {
    case 1: // CONFIRMED
      names = ['IN_PRODUCTION', 'READY_TO_SHIP', 'COMPLETED'];
      break;
    case 2: // IN_PRODUCTION
      names = ['READY_TO_SHIP'];
      break;
    case 3: // READY_TO_SHIP
      names = ['SHIPPED'];
      break;
    case 4: // SHIPPED
      names = ['COMPLETED'];
      break;
    default:
      names = [];
      break;
  }
  return names.map(getOrderFulfillmentMetaByName);
}

export interface OrderStateLike {
  approvalStatus: number;
  fulfillmentStatus: number;
  locked: boolean;
}

export function canEditOrder(order: OrderStateLike): boolean {
  return (
    (order.approvalStatus === 0 || order.approvalStatus === 3) &&
    !order.locked &&
    order.fulfillmentStatus !== 6
  );
}

export function canSubmitOrder(order: OrderStateLike): boolean {
  return (
    (order.approvalStatus === 0 || order.approvalStatus === 3) &&
    !order.locked &&
    order.fulfillmentStatus !== 6
  );
}

export function canWithdrawOrder(order: OrderStateLike): boolean {
  return (
    (order.approvalStatus === 1 || order.approvalStatus === 2) &&
    !order.locked &&
    order.fulfillmentStatus !== 6
  );
}

export function canConfirmOrder(order: OrderStateLike): boolean {
  return order.approvalStatus === 2 && order.fulfillmentStatus === 0 && !order.locked;
}

export function canAdvanceFulfillment(order: OrderStateLike): boolean {
  return (
    order.approvalStatus === 2 &&
    getAllowedNextFulfillmentStatuses(order.fulfillmentStatus).length > 0
  );
}

export function canCancelOrder(order: OrderStateLike): boolean {
  return order.fulfillmentStatus !== 5 && order.fulfillmentStatus !== 6;
}

export function canDeleteOrder(order: OrderStateLike): boolean {
  return (order.approvalStatus === 0 || order.approvalStatus === 3) && !order.locked;
}

export function canCreateReceiptForOrder(order: OrderStateLike): boolean {
  return order.approvalStatus === 2 && order.fulfillmentStatus !== 6;
}
