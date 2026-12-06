import type { StatusTone } from '@/components/common/StatusBadge';
import type { TradeIncoterm } from '@/modules/quotation/types';

export type OrderApprovalStatusCode = 0 | 1 | 2 | 3;

export type OrderFulfillmentStatusCode = 0 | 1 | 2 | 3 | 4 | 5 | 6;

export type OrderFulfillmentCodeName =
  | 'PENDING_CONFIRM'
  | 'CONFIRMED'
  | 'IN_PRODUCTION'
  | 'READY_TO_SHIP'
  | 'SHIPPED'
  | 'COMPLETED'
  | 'CANCELLED';

export interface OrderApprovalStatusMeta {
  code: OrderApprovalStatusCode;
  label: string;
  tone: StatusTone;
}

export interface OrderFulfillmentStatusMeta {
  code: OrderFulfillmentStatusCode;
  codeName: OrderFulfillmentCodeName;
  label: string;
  tone: StatusTone;
}

export const ORDER_APPROVAL_STATUS_LIST: readonly OrderApprovalStatusMeta[] = [
  { code: 0, label: '草稿', tone: 'default' },
  { code: 1, label: '审批中', tone: 'warning' },
  { code: 2, label: '已通过', tone: 'success' },
  { code: 3, label: '已驳回', tone: 'danger' },
];

export const ORDER_FULFILLMENT_STATUS_LIST: readonly OrderFulfillmentStatusMeta[] = [
  { code: 0, codeName: 'PENDING_CONFIRM', label: '待确认', tone: 'default' },
  { code: 1, codeName: 'CONFIRMED', label: '已确认', tone: 'info' },
  { code: 2, codeName: 'IN_PRODUCTION', label: '生产中', tone: 'warning' },
  { code: 3, codeName: 'READY_TO_SHIP', label: '待出运', tone: 'primary' },
  { code: 4, codeName: 'SHIPPED', label: '已出运', tone: 'info' },
  { code: 5, codeName: 'COMPLETED', label: '已完成', tone: 'success' },
  { code: 6, codeName: 'CANCELLED', label: '已取消', tone: 'danger' },
];

export interface OrderLineItem {
  id: string;
  orderId: string;
  productId: string;
  sku: string;
  productName: string;
  unit: string | null;
  quantity: number;
  unitPrice: number;
  totalPrice: number;
  remark: string | null;
}

export interface OrderItem {
  id: string;
  orderNo: string;
  title: string;
  customerId: string;
  customerName: string | null;
  opportunityId: string | null;
  quotationId: string | null;
  contactId: string | null;
  currency: string;
  exchangeRate: number;
  incoterm: TradeIncoterm | string;
  paymentTerms: string | null;
  orderDate: string | null;
  deliveryDate: string | null;
  discountPercent: number;
  freightAmount: number;
  insuranceAmount: number;
  itemsTotalAmount: number;
  totalAmount: number;
  approvalStatus: number;
  fulfillmentStatus: number;
  locked: boolean;
  rejectReason: string | null;
  cancelReason: string | null;
  approverUserId: string | null;
  approveTime: string | null;
  confirmTime: string | null;
  completeTime: string | null;
  cancelTime: string | null;
  ownerUserId: string;
  ownerUserName: string | null;
  deptId: string | null;
  performanceOwnerUserId: string;
  performanceOwnerUserName: string | null;
  performanceDeptId: string | null;
  remark: string | null;
  items: OrderLineItem[];
  createTime: string;
}

export interface OrderItemEntry {
  productId: string;
  quantity: number;
  unitPrice?: number;
  remark?: string;
}
