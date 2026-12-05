import { useQuery } from '@tanstack/react-query';
import { Building2, MessageSquareText, Search } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { EmptyState } from '@/components/common/EmptyState';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Input } from '@/components/ui/input';
import { ScrollArea } from '@/components/ui/scroll-area';
import { Skeleton } from '@/components/ui/skeleton';
import { getCountryLabel } from '@/core/utils/format';
import { cn } from '@/lib/utils';
import { customerApi } from '@/modules/customer/api';
import { FollowUpTimelinePanel } from './FollowUpTimelinePanel';

export function FollowUpPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const initialCustomerId = searchParams.get('customerId');

  const [customerKeyword, setCustomerKeyword] = useState('');
  const [selectedCustomerId, setSelectedCustomerId] = useState<string | null>(
    initialCustomerId,
  );

  const { data: customerPage, isLoading } = useQuery({
    queryKey: ['customer', 'profile', 'selector', customerKeyword],
    queryFn: () =>
      customerApi.pageCustomers({
        pageNo: 1,
        pageSize: 30,
        sceneType: 'ALL',
        keyword: customerKeyword.trim() || undefined,
      }),
  });

  useEffect(() => {
    if (!selectedCustomerId && customerPage?.list[0]) {
      setSelectedCustomerId(customerPage.list[0].id);
    }
  }, [customerPage, selectedCustomerId]);

  const selectedCustomer = customerPage?.list.find((c) => c.id === selectedCustomerId);

  return (
    <div className="space-y-4">
      <PageHeader
        title="跟进记录"
        description="按客户查看或录入外贸沟通纪要（邮件、电话、WhatsApp、会议、展会面谈），支持一键派生下次跟进待办"
      />

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
        {/* 左侧客户选择器 */}
        <div className="rounded-xl border border-border bg-surface p-3 lg:col-span-4">
          <div className="relative mb-3">
            <Search className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-foreground-subtle" />
            <Input
              value={customerKeyword}
              onChange={(e) => setCustomerKeyword(e.target.value)}
              placeholder="搜索私海客户名称或域名..."
              className="h-8 pl-8 text-xs"
            />
          </div>

          <ScrollArea className="h-[560px]">
            {isLoading ? (
              <div className="space-y-2">
                {Array.from({ length: 6 }).map((_, i) => (
                  <Skeleton key={i} className="h-14 w-full rounded-lg" />
                ))}
              </div>
            ) : (customerPage?.list.length ?? 0) === 0 ? (
              <EmptyState
                icon={<Building2 className="h-5 w-5" />}
                title="暂无匹配客户"
                className="border-none py-10"
              />
            ) : (
              <div className="space-y-1.5 pr-2">
                {customerPage!.list.map((c) => {
                  const active = c.id === selectedCustomerId;
                  return (
                    <button
                      key={c.id}
                      type="button"
                      onClick={() => {
                        setSelectedCustomerId(c.id);
                        setSearchParams({ customerId: c.id });
                      }}
                      className={cn(
                        'w-full rounded-xl border p-3 text-left transition-colors cursor-pointer',
                        active
                          ? 'border-primary/40 bg-primary-soft/60'
                          : 'border-border bg-surface hover:bg-surface-subtle',
                      )}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="truncate text-sm font-medium text-foreground">
                          {c.name}
                        </span>
                        <StatusBadge
                          label={`${c.level} 级`}
                          tone={active ? 'primary' : 'default'}
                          withDot={false}
                        />
                      </div>
                      <div className="mt-1 flex items-center gap-2 text-xs text-foreground-muted">
                        <span>{getCountryLabel(c.countryCode)}</span>
                        {c.domain && <span className="font-mono truncate">· {c.domain}</span>}
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </ScrollArea>
        </div>

        {/* 右侧跟进时间轴 */}
        <div className="lg:col-span-8">
          {selectedCustomerId ? (
            <FollowUpTimelinePanel
              customerId={selectedCustomerId}
              customerName={selectedCustomer?.name}
            />
          ) : (
            <EmptyState
              icon={<MessageSquareText className="h-5 w-5" />}
              title="请先在左侧选择一位客户"
              description="选择客户后即可查阅全部往来跟进记录并录入新跟进。"
            />
          )}
        </div>
      </div>
    </div>
  );
}
