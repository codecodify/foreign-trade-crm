export interface DashboardCard<T> {
  permitted: boolean;
  data: T | null;
}

export interface CurrencyAmountItem {
  currency: string;
  count: number;
  amount: number;
  mainCurrencyAmount: number | null;
}

export interface RankingItem {
  ownerUserId: string;
  ownerUserName: string | null;
  count: number;
  amount: number;
}

export interface DeptRankingItem {
  deptId: string | null;
  deptName: string | null;
  count: number;
  amount: number;
}

export interface InquiryOverviewData {
  createdCount: number;
  ignoredCount: number;
  effectiveInquiryCount: number;
  validCount: number;
  validRate: number | null;
  convertedCount: number;
  conversionRate: number | null;
  repliedCount: number;
  avgFirstReplyWorkingSeconds: number | null;
  avgFirstReplyWorkingHours: number | null;
  avgFirstReplySeconds: number | null;
  avgFirstReplyHours: number | null;
  avgFirstReplySampleCount: number;
}

export interface OpportunityFunnelStageItem {
  stage: string;
  currency: string;
  opportunityCount: number;
  expectedAmount: number;
  weightedAmount: number;
  exchangeRate: number | null;
  mainCurrencyExpectedAmount: number | null;
  mainCurrencyWeightedAmount: number | null;
}

export interface OpportunityFunnelData {
  stages: OpportunityFunnelStageItem[];
  wonCount: number;
  lostCount: number;
  winRate: number | null;
  mainCurrencyExpectedAmount: number | null;
  mainCurrencyWeightedAmount: number | null;
  unconvertedCurrencies: string[];
}

export interface OrderPerformanceData {
  periodApprovedOrders: CurrencyAmountItem[];
  mainCurrencyTotalAmount: number | null;
  orderAmountRanking: RankingItem[];
  deptAmountRanking: DeptRankingItem[];
}

export interface ReceiptSummaryData {
  periodApprovedReceipts: CurrencyAmountItem[];
  mainCurrencyTotalAmount: number | null;
  receiptAmountRanking: RankingItem[];
}

export interface ReceivableItem {
  currency: string;
  outstandingOrderAmount: number;
  receivedAmount: number;
  receivableAmount: number;
  mainCurrencyReceivableAmount: number | null;
}

export interface ReceivableData {
  items: ReceivableItem[];
  mainCurrencyTotalAmount: number | null;
}

export interface CustomerLevelCount {
  level: string;
  count: number;
}

export interface CustomerLabelCount {
  label: string | null;
  count: number;
}

export interface CustomerOverviewData {
  newCustomerCount: number;
  levelDistribution: CustomerLevelCount[];
  newCustomerRanking: RankingItem[];
  countryDistribution: CustomerLabelCount[];
  sourceDistribution: CustomerLabelCount[];
}

export interface PoolTurnoverData {
  recycledCount: number;
  autoRecycledCount: number;
  putBackCount: number;
  claimedCount: number;
  claimedThenDealtCount: number;
}

export interface FollowUpCompletionData {
  dueCount: number;
  doneCount: number;
  completionRate: number | null;
}

export interface DashboardResponse {
  startTime: string;
  endTime: string;
  mainCurrency: string | null;
  inquiry: DashboardCard<InquiryOverviewData>;
  opportunity: DashboardCard<OpportunityFunnelData>;
  orderPerformance: DashboardCard<OrderPerformanceData>;
  receipt: DashboardCard<ReceiptSummaryData>;
  receivable: DashboardCard<ReceivableData>;
  customer: DashboardCard<CustomerOverviewData>;
  poolTurnover: DashboardCard<PoolTurnoverData>;
  followUpCompletion: DashboardCard<FollowUpCompletionData>;
}
