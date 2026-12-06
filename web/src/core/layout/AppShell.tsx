import { useQuery } from '@tanstack/react-query';
import {
  Bell,
  ChevronRight,
  Globe2,
  KeyRound,
  LogOut,
  PanelLeftClose,
  PanelLeftOpen,
  Search,
} from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { StatusBadge } from '@/components/common/StatusBadge';
import { ThemeToggle } from '@/components/common/ThemeToggle';
import { Button } from '@/components/ui/button';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { ScrollArea } from '@/components/ui/scroll-area';
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip';
import { apiDelete, apiGet } from '@/core/api/client';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { cn } from '@/lib/utils';
import { ChangePasswordDialog } from './ChangePasswordDialog';
import { GlobalDedupDialog } from './GlobalDedupDialog';
import {
  formatRoleLabel,
  getVisibleNavGroups,
  resolveBreadcrumb,
} from './navigation';

interface ReminderSummaryResponse {
  totalCount: number;
  countsByType: Record<string, number>;
}

const REMINDER_LABELS: Record<string, string> = {
  TODAY_TASK: '今日待办任务',
  OVERDUE_TASK: '逾期未完成任务',
  TODAY_CONTACT_CUSTOMER: '今日待跟进客户',
  NEVER_FOLLOWED_CUSTOMER: '从未跟进客户',
  POOL_EXPIRING_CUSTOMER: '即将进公海预警',
  INQUIRY_SLA_WARNING: '询盘首响 SLA 提醒',
  OPPORTUNITY_STAGNANT: '商机停滞提醒',
  QUOTATION_EXPIRING: '报价单到期提醒',
  RECEIPT_PLAN_DUE: '回款计划到期提醒',
};

export function AppShell() {
  const navigate = useNavigate();
  const location = useLocation();
  const userInfo = useAuthStore((s) => s.userInfo);
  const username = useAuthStore((s) => s.username);
  const setPermissions = useAuthStore((s) => s.setPermissions);
  const clearSession = useAuthStore((s) => s.clearSession);

  const [collapsed, setCollapsed] = useState(false);
  const [dedupOpen, setDedupOpen] = useState(false);
  const [pwdDialogOpen, setPwdDialogOpen] = useState(false);
  const [reminderPopoverOpen, setReminderPopoverOpen] = useState(false);

  const canQueryDedup = hasPermission(userInfo?.permissions, 'customer:customer:query');
  const canQueryReminder = hasPermission(userInfo?.permissions, 'activity:reminder:query');
  const readyForApis = Boolean(userInfo && !userInfo.passwordChangeRequired);

  // 静默同步最新权限，确保后台改权后刷新页面生效
  const { data: latestPerms } = useQuery({
    queryKey: ['system', 'permission', 'login-user'],
    queryFn: () =>
      apiGet<{ permissions: string[] }>(
        '/admin-api/system/permission/get-login-user-permissions',
        undefined,
        { suppressErrorToast: true },
      ),
    enabled: readyForApis,
    staleTime: 60_000,
  });

  useEffect(() => {
    if (latestPerms?.permissions) {
      setPermissions(latestPerms.permissions);
    }
  }, [latestPerms, setPermissions]);

  const { data: reminderSummary } = useQuery({
    queryKey: ['activity', 'reminder', 'summary'],
    queryFn: () =>
      apiGet<ReminderSummaryResponse>(
        '/admin-api/activity/reminder/summary',
        undefined,
        { suppressErrorToast: true },
      ),
    enabled: readyForApis && canQueryReminder,
    refetchInterval: 60_000,
  });

  // 全局 Cmd/Ctrl+K 快速查重快捷键
  useEffect(() => {
    if (!canQueryDedup) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setDedupOpen((prev) => !prev);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [canQueryDedup]);

  const navGroups = useMemo(
    () => getVisibleNavGroups(userInfo?.permissions),
    [userInfo?.permissions],
  );
  const breadcrumb = useMemo(
    () => resolveBreadcrumb(location.pathname),
    [location.pathname],
  );

  const handleLogout = async () => {
    try {
      await apiDelete<void>('/admin-api/system/auth/logout', {
        suppressErrorToast: true,
      });
    } catch {
      // ignore logout error, always clear local state
    }
    clearSession();
    toast.success('已安全退出登录');
    navigate('/login', { replace: true });
  };

  const roleSummary =
    userInfo?.roleCodes.map(formatRoleLabel).join(' · ') || '成员';

  return (
    <div className="no-print flex min-h-screen bg-background text-foreground">
      {/* 左侧暖砂侧边栏 */}
      <aside
        className={cn(
          'sticky top-0 flex h-screen shrink-0 flex-col border-r border-border bg-surface-subtle transition-[width] duration-200',
          collapsed ? 'w-[68px]' : 'w-[240px]',
        )}
      >
        <div className="flex h-14 items-center justify-between border-b border-border px-3.5">
          <button
            type="button"
            onClick={() => navigate('/workspace')}
            className="flex items-center gap-2.5 overflow-hidden text-left cursor-pointer"
          >
            <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-primary text-primary-foreground shadow-xs">
              <Globe2 className="h-4 w-4" />
            </span>
            {!collapsed && (
              <div className="min-w-0">
                <div className="truncate text-sm font-semibold tracking-tight text-foreground">
                  外贸 AI CRM
                </div>
                <div className="truncate text-[11px] text-foreground-subtle">
                  Warm Stone Core
                </div>
              </div>
            )}
          </button>
          <Button
            variant="ghost"
            size="iconSm"
            onClick={() => setCollapsed((c) => !c)}
            aria-label={collapsed ? '展开侧边栏' : '收起侧边栏'}
            className="shrink-0"
          >
            {collapsed ? (
              <PanelLeftOpen className="h-4 w-4" />
            ) : (
              <PanelLeftClose className="h-4 w-4" />
            )}
          </Button>
        </div>

        <ScrollArea className="flex-1 py-3">
          <nav className="space-y-5 px-2.5" aria-label="主导航">
            {navGroups.map((group) => (
              <div key={group.id} className="space-y-1">
                {!collapsed && (
                  <div className="px-2.5 pb-1 text-[11px] font-medium tracking-wider text-foreground-subtle uppercase">
                    {group.label}
                  </div>
                )}
                {group.items.map((item) => {
                  const Icon = item.icon;
                  const link = (
                    <NavLink
                      key={item.id}
                      to={item.path}
                      className={({ isActive }) =>
                        cn(
                          'group flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-[13px] font-medium transition-colors',
                          collapsed && 'justify-center px-0',
                          isActive
                            ? 'bg-primary-soft text-primary-text'
                            : 'text-foreground-muted hover:bg-surface-hover hover:text-foreground',
                        )
                      }
                    >
                      <Icon className="h-4 w-4 shrink-0" />
                      {!collapsed && <span className="truncate">{item.label}</span>}
                    </NavLink>
                  );

                  if (collapsed) {
                    return (
                      <Tooltip key={item.id}>
                        <TooltipTrigger asChild>{link}</TooltipTrigger>
                        <TooltipContent side="right">{item.label}</TooltipContent>
                      </Tooltip>
                    );
                  }
                  return link;
                })}
              </div>
            ))}
          </nav>
        </ScrollArea>

        {/* 侧栏底部账号摘要 */}
        <div className="border-t border-border p-2.5">
          <div
            className={cn(
              'flex items-center gap-2.5 rounded-lg bg-surface px-2.5 py-2 border border-border',
              collapsed && 'justify-center px-0',
            )}
          >
            <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-primary-soft text-xs font-semibold text-primary-text">
              {(username?.[0] ?? userInfo?.id?.[0] ?? 'U').toUpperCase()}
            </div>
            {!collapsed && (
              <div className="min-w-0 flex-1">
                <div className="truncate text-xs font-medium text-foreground">
                  {username || `员工 #${userInfo?.id}`}
                </div>
                <div className="truncate text-[11px] text-foreground-subtle">
                  {roleSummary}
                </div>
              </div>
            )}
          </div>
        </div>
      </aside>

      {/* 右侧主区域 */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex h-14 items-center justify-between gap-4 border-b border-border bg-surface/90 px-6 backdrop-blur-sm">
          {/* 面包屑 */}
          <div className="flex items-center gap-1.5 text-sm min-w-0">
            {breadcrumb.group && (
              <>
                <span className="text-foreground-subtle truncate">{breadcrumb.group}</span>
                <ChevronRight className="h-3.5 w-3.5 text-foreground-subtle shrink-0" />
              </>
            )}
            <span className="font-medium text-foreground truncate">{breadcrumb.title}</span>
          </div>

          {/* 顶部工具条 */}
          <div className="flex items-center gap-1.5">
            {canQueryDedup && (
              <Button
                variant="outline"
                size="sm"
                onClick={() => setDedupOpen(true)}
                className="h-8 gap-2 px-3 text-xs text-foreground-muted"
              >
                <Search className="h-3.5 w-3.5" />
                <span className="hidden sm:inline">防撞单查重</span>
                <kbd className="hidden md:inline-flex items-center rounded border border-border bg-surface-subtle px-1.5 py-0.5 font-mono text-[10px] text-foreground-subtle">
                  ⌘K
                </kbd>
              </Button>
            )}

            {canQueryReminder && (
              <Popover open={reminderPopoverOpen} onOpenChange={setReminderPopoverOpen}>
                <PopoverTrigger asChild>
                  <Button
                    variant="ghost"
                    size="icon"
                    className="relative"
                    aria-label="提醒中心"
                  >
                    <Bell className="h-4 w-4" />
                    {(reminderSummary?.totalCount ?? 0) > 0 && (
                      <span className="absolute right-1.5 top-1.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-danger px-1 text-[10px] font-semibold text-white tabular-nums">
                        {reminderSummary!.totalCount > 99
                          ? '99+'
                          : reminderSummary!.totalCount}
                      </span>
                    )}
                  </Button>
                </PopoverTrigger>
                <PopoverContent align="end" className="w-80 p-0">
                  <div className="flex items-center justify-between border-b border-border px-4 py-3">
                    <span className="text-sm font-semibold">待办与风控提醒</span>
                    <StatusBadge
                      label={`共 ${reminderSummary?.totalCount ?? 0} 条`}
                      tone={(reminderSummary?.totalCount ?? 0) > 0 ? 'warning' : 'default'}
                    />
                  </div>
                  <div className="divide-y divide-border px-4 py-2">
                    {Object.entries(reminderSummary?.countsByType ?? {}).length === 0 ? (
                      <p className="py-6 text-center text-xs text-foreground-subtle">
                        当前暂无待处理提醒
                      </p>
                    ) : (
                      Object.entries(reminderSummary?.countsByType ?? {}).map(([type, count]) => (
                        <button
                          key={type}
                          type="button"
                          onClick={() => {
                            setReminderPopoverOpen(false);
                            navigate(`/activity/reminder?type=${encodeURIComponent(type)}`);
                          }}
                          className="flex w-full items-center justify-between py-2.5 text-left text-xs transition-colors hover:text-primary-text cursor-pointer"
                        >
                          <span className="text-foreground-muted">
                            {REMINDER_LABELS[type] ?? type}
                          </span>
                          <span className="font-semibold tabular-nums text-foreground">
                            {count}
                          </span>
                        </button>
                      ))
                    )}
                  </div>
                  <div className="border-t border-border bg-surface-subtle/50 p-2.5">
                    <Button
                      variant="ghost"
                      size="sm"
                      className="w-full justify-center text-xs"
                      onClick={() => {
                        setReminderPopoverOpen(false);
                        navigate('/activity/reminder');
                      }}
                    >
                      查看提醒中心明细
                    </Button>
                  </div>
                </PopoverContent>
              </Popover>
            )}

            <ThemeToggle />

            <DropdownMenu>
              <DropdownMenuTrigger asChild>
                <Button variant="ghost" size="sm" className="h-8 gap-2 px-2">
                  <span className="flex h-6 w-6 items-center justify-center rounded-full bg-primary-soft text-xs font-semibold text-primary-text">
                    {(username?.[0] ?? userInfo?.id?.[0] ?? 'U').toUpperCase()}
                  </span>
                  <span className="hidden sm:inline text-xs font-medium">
                    {username || `#${userInfo?.id}`}
                  </span>
                </Button>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end" className="w-52">
                <DropdownMenuLabel>
                  <div className="font-medium text-foreground">
                    {username || `员工 #${userInfo?.id}`}
                  </div>
                  <div className="text-[11px] font-normal text-foreground-subtle">
                    角色：{roleSummary}
                  </div>
                </DropdownMenuLabel>
                <DropdownMenuSeparator />
                <DropdownMenuItem onClick={() => setPwdDialogOpen(true)}>
                  <KeyRound className="h-4 w-4" />
                  修改登录密码
                </DropdownMenuItem>
                <DropdownMenuSeparator />
                <DropdownMenuItem
                  onClick={() => void handleLogout()}
                  className="text-danger focus:text-danger"
                >
                  <LogOut className="h-4 w-4" />
                  退出登录
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </div>
        </header>

        <main className="flex-1 p-6">
          <div className="mx-auto max-w-[1440px]">
            <Outlet />
          </div>
        </main>
      </div>

      <GlobalDedupDialog open={dedupOpen} onOpenChange={setDedupOpen} />
      <ChangePasswordDialog open={pwdDialogOpen} onOpenChange={setPwdDialogOpen} />
    </div>
  );
}
