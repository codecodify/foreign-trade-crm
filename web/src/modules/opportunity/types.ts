export type OpportunityStageCode =
  | 'REQUIREMENT_CONFIRM'
  | 'QUOTED'
  | 'SAMPLING'
  | 'NEGOTIATION'
  | 'WON'
  | 'LOST'
  | 'INVALID';

export interface OpportunityProductItem {
  id: string;
  opportunityId: string;
  productId: string;
  sku: string;
  productName: string;
  unit: string | null;
  quantity: number;
  unitPrice: number;
  totalPrice: number;
  remark: string | null;
}

export interface OpportunityItem {
  id: string;
  name: string;
  customerId: string;
  customerName: string | null;
  contactId: string | null;
  contactName: string | null;
  stage: OpportunityStageCode;
  winRate: number;
  currency: string;
  expectedAmount: number;
  weightedAmount: number;
  expectedCloseDate: string | null;
  loseReason: string | null;
  closeTime: string | null;
  ownerUserId: string;
  ownerUserName: string | null;
  deptId: string | null;
  lastActivityTime: string;
  remark: string | null;
  items: OpportunityProductItem[];
  createTime: string;
}

export interface OpportunityItemEntry {
  productId: string;
  quantity: number;
  unitPrice?: number;
  remark?: string;
}
