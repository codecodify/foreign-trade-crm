import type { StatusTone } from '@/components/common/StatusBadge';
import type { OpportunityStageCode } from './types';

export interface OpportunityStageMeta {
  code: OpportunityStageCode;
  label: string;
  defaultWinRate: number;
  closed: boolean;
  loseReasonRequired: boolean;
  tone: StatusTone;
}

export const OPPORTUNITY_STAGES: readonly OpportunityStageMeta[] = [
  {
    code: 'REQUIREMENT_CONFIRM',
    label: '需求确认',
    defaultWinRate: 10,
    closed: false,
    loseReasonRequired: false,
    tone: 'default',
  },
  {
    code: 'QUOTED',
    label: '已报价',
    defaultWinRate: 30,
    closed: false,
    loseReasonRequired: false,
    tone: 'info',
  },
  {
    code: 'SAMPLING',
    label: '样品中',
    defaultWinRate: 50,
    closed: false,
    loseReasonRequired: false,
    tone: 'warning',
  },
  {
    code: 'NEGOTIATION',
    label: '谈判',
    defaultWinRate: 70,
    closed: false,
    loseReasonRequired: false,
    tone: 'primary',
  },
  {
    code: 'WON',
    label: '赢单',
    defaultWinRate: 100,
    closed: true,
    loseReasonRequired: false,
    tone: 'success',
  },
  {
    code: 'LOST',
    label: '输单',
    defaultWinRate: 0,
    closed: true,
    loseReasonRequired: true,
    tone: 'danger',
  },
  {
    code: 'INVALID',
    label: '无效',
    defaultWinRate: 0,
    closed: true,
    loseReasonRequired: true,
    tone: 'default',
  },
];

const STAGE_MAP = new Map<string, OpportunityStageMeta>(
  OPPORTUNITY_STAGES.map((stage) => [stage.code, stage]),
);

const DEFAULT_STAGE_META = OPPORTUNITY_STAGES[0]!;

export const OPEN_FUNNEL_STAGES = OPPORTUNITY_STAGES.filter((s) => !s.closed || s.code === 'WON');

export function getStageMeta(stage: string | null | undefined): OpportunityStageMeta {
  if (!stage) {
    return DEFAULT_STAGE_META;
  }
  return STAGE_MAP.get(stage.toUpperCase()) ?? DEFAULT_STAGE_META;
}

export function isStageClosed(stage: string | null | undefined): boolean {
  return getStageMeta(stage).closed;
}

export function isLoseReasonRequired(stage: string | null | undefined): boolean {
  return getStageMeta(stage).loseReasonRequired;
}

/** 计算商机加权预测金额：预计金额 * 赢率%（保留两位小数） */
export function calcWeightedAmount(expectedAmount: number, winRate: number): number {
  if (!Number.isFinite(expectedAmount) || expectedAmount <= 0) {
    return 0;
  }
  if (!Number.isFinite(winRate) || winRate <= 0) {
    return 0;
  }
  const boundedRate = Math.min(100, Math.max(0, winRate));
  return Math.round(((expectedAmount * boundedRate) / 100) * 100) / 100;
}

const MS_PER_DAY = 86_400_000;

export function getStagnantDays(
  lastActivityTime: string | null | undefined,
  nowMs = Date.now(),
): number | null {
  if (!lastActivityTime) {
    return null;
  }
  const parsed = Date.parse(lastActivityTime);
  if (!Number.isFinite(parsed)) {
    return null;
  }
  return Math.max(0, Math.floor((nowMs - parsed) / MS_PER_DAY));
}

/** 仅进行中商机且超过阈值天数（默认 14 天）无有效跟进活动才视为停滞 */
export function isOpportunityStagnant(
  lastActivityTime: string | null | undefined,
  stage: string | null | undefined,
  thresholdDays = 14,
  nowMs = Date.now(),
): boolean {
  if (isStageClosed(stage)) {
    return false;
  }
  const days = getStagnantDays(lastActivityTime, nowMs);
  return days !== null && days >= thresholdDays;
}
