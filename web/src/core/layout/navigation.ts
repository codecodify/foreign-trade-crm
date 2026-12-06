import {
  BarChart3,
  Bell,
  Briefcase,
  Building2,
  CalendarClock,
  CheckSquare,
  ClipboardCheck,
  Coins,
  Contact,
  FileSpreadsheet,
  FolderKanban,
  FolderTree,
  Inbox,
  KeyRound,
  Landmark,
  LayoutDashboard,
  ListChecks,
  Mail,
  Menu as MenuIcon,
  MessageSquareText,
  Package,
  ScrollText,
  Settings2,
  ShieldAlert,
  ShieldCheck,
  Sparkles,
  Users,
  Wallet,
  Waves,
  type LucideIcon,
} from 'lucide-react';
import { hasPermission } from '@/core/auth/permission';
import { extensionRegistry } from '@/core/extensions/registry';

export interface NavItem {
  id: string;
  label: string;
  path: string;
  icon: LucideIcon;
  permission?: string;
}

export interface NavGroup {
  id:
    | 'workspace'
    | 'customer'
    | 'activity'
    | 'product'
    | 'trade'
    | 'fulfillment'
    | 'system';
  label: string;
  items: NavItem[];
}

const CORE_NAV_GROUPS: NavGroup[] = [
  {
    id: 'workspace',
    label: '工作台',
    items: [
      {
        id: 'workspace-home',
        label: '今日工作台',
        path: '/workspace',
        icon: LayoutDashboard,
      },
      {
        id: 'workspace-statistics',
        label: '经营数据看板',
        path: '/statistics',
        icon: BarChart3,
        permission: 'statistics:dashboard:query',
      },
    ],
  },
  {
    id: 'customer',
    label: '客户管理',
    items: [
      {
        id: 'customer-profile',
        label: '客户档案',
        path: '/customer/profile',
        icon: Building2,
        permission: 'customer:customer:query',
      },
      {
        id: 'customer-contact',
        label: '联系人管理',
        path: '/customer/contact',
        icon: Contact,
        permission: 'customer:contact:query',
      },
      {
        id: 'customer-pool',
        label: '公海客户',
        path: '/customer/pool',
        icon: Waves,
        permission: 'customer:pool:query',
      },
      {
        id: 'customer-pool-config',
        label: '公海规则配置',
        path: '/customer/pool-config',
        icon: Settings2,
        permission: 'customer:pool-config:query',
      },
      {
        id: 'customer-blacklist',
        label: '建档黑名单',
        path: '/customer/blacklist',
        icon: ShieldAlert,
        permission: 'customer:blacklist:query',
      },
    ],
  },
  {
    id: 'activity',
    label: '跟进与待办',
    items: [
      {
        id: 'activity-reminder',
        label: '提醒中心',
        path: '/activity/reminder',
        icon: Bell,
        permission: 'activity:reminder:query',
      },
      {
        id: 'activity-task',
        label: '待办任务',
        path: '/activity/task',
        icon: CheckSquare,
        permission: 'activity:task:query',
      },
      {
        id: 'activity-follow-up',
        label: '跟进记录',
        path: '/activity/follow-up',
        icon: MessageSquareText,
        permission: 'activity:follow-up:query',
      },
    ],
  },
  {
    id: 'product',
    label: '产品管理',
    items: [
      {
        id: 'product-category',
        label: '产品分类',
        path: '/product/category',
        icon: FolderTree,
        permission: 'product:category:query',
      },
      {
        id: 'product-catalog',
        label: '产品档案',
        path: '/product/catalog',
        icon: Package,
        permission: 'product:product:query',
      },
    ],
  },
  {
    id: 'trade',
    label: '获客与售前',
    items: [
      {
        id: 'trade-inquiry',
        label: '询盘收件箱',
        path: '/inquiry',
        icon: Inbox,
        permission: 'inquiry:inquiry:query',
      },
      {
        id: 'trade-lead',
        label: '线索管理',
        path: '/lead',
        icon: Sparkles,
        permission: 'lead:lead:query',
      },
      {
        id: 'trade-opportunity',
        label: '商机管理',
        path: '/opportunity',
        icon: Briefcase,
        permission: 'opportunity:opportunity:query',
      },
      {
        id: 'trade-quotation',
        label: '报价与形式发票',
        path: '/quotation',
        icon: FileSpreadsheet,
        permission: 'quotation:quotation:query',
      },
      {
        id: 'trade-mail',
        label: '企业邮箱',
        path: '/mail',
        icon: Mail,
        permission: 'mail:account:query',
      },
    ],
  },
  {
    id: 'fulfillment',
    label: '订单与回款',
    items: [
      {
        id: 'fulfillment-order',
        label: '销售订单与合同',
        path: '/order',
        icon: ClipboardCheck,
        permission: 'order:order:query',
      },
      {
        id: 'fulfillment-receipt-plan',
        label: '回款计划',
        path: '/receipt/plan',
        icon: CalendarClock,
        permission: 'receipt:plan:query',
      },
      {
        id: 'fulfillment-receipt',
        label: '回款单管理',
        path: '/receipt',
        icon: Wallet,
        permission: 'receipt:receipt:query',
      },
    ],
  },
  {
    id: 'system',
    label: '系统管理',
    items: [
      {
        id: 'system-dept',
        label: '部门管理',
        path: '/system/dept',
        icon: FolderKanban,
        permission: 'system:dept:query',
      },
      {
        id: 'system-user',
        label: '用户管理',
        path: '/system/user',
        icon: Users,
        permission: 'system:user:query',
      },
      {
        id: 'system-role',
        label: '角色与权限',
        path: '/system/role',
        icon: ShieldCheck,
        permission: 'system:role:query',
      },
      {
        id: 'system-menu',
        label: '菜单管理',
        path: '/system/menu',
        icon: ListChecks,
        permission: 'system:menu:query',
      },
      {
        id: 'system-login-log',
        label: '登录日志',
        path: '/system/login-log',
        icon: ScrollText,
        permission: 'system:login-log:query',
      },
      {
        id: 'system-currency',
        label: '币种与汇率',
        path: '/system/currency',
        icon: Coins,
        permission: 'system:currency:query',
      },
      {
        id: 'system-company',
        label: '企业抬头与收款',
        path: '/system/company',
        icon: Landmark,
        permission: 'system:company:query',
      },
    ],
  },
];

export function getVisibleNavGroups(permissions: readonly string[] | undefined): NavGroup[] {
  const extraItems = extensionRegistry.getNavItems();
  const groups: NavGroup[] = CORE_NAV_GROUPS.map((g) => ({
    ...g,
    items: [...g.items],
  }));

  for (const ext of extraItems) {
    const targetGroup = groups.find((g) => g.id === ext.group);
    const navItem: NavItem = {
      id: ext.id,
      label: ext.label,
      path: ext.path,
      icon: ext.icon ?? MenuIcon,
      permission: ext.permission,
    };
    if (targetGroup) {
      targetGroup.items.push(navItem);
    } else if (ext.group === 'trade') {
      const existingTrade = groups.find((g) => g.id === 'trade');
      if (existingTrade) {
        existingTrade.items.push(navItem);
      } else {
        groups.splice(3, 0, {
          id: 'trade',
          label: '商机与交易',
          items: [navItem],
        });
      }
    }
  }

  return groups
    .map((group) => ({
      ...group,
      items: group.items.filter((item) => hasPermission(permissions, item.permission)),
    }))
    .filter((group) => group.items.length > 0);
}

export function resolveBreadcrumb(pathname: string): { group?: string; title: string } {
  for (const group of CORE_NAV_GROUPS) {
    for (const item of group.items) {
      if (pathname === item.path || pathname.startsWith(`${item.path}/`)) {
        return {
          group: group.id === 'workspace' ? undefined : group.label,
          title: item.label,
        };
      }
    }
  }
  if (pathname === '/force-password') {
    return { title: '强制修改初始密码' };
  }
  return { title: '工作台' };
}

export const ROLE_LABELS: Record<string, string> = {
  BOSS: '老板',
  SALES_MANAGER: '业务主管',
  SALES: '业务员',
  MERCHANDISER: '跟单',
  FINANCE: '财务',
};

export function formatRoleLabel(code: string): string {
  return ROLE_LABELS[code] ?? code;
}

export const SYSTEM_MENU_ICON = KeyRound;
