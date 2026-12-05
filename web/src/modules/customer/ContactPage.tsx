import { useQuery } from '@tanstack/react-query';
import { Building2, Contact, Search } from 'lucide-react';
import { useEffect, useState } from 'react';
import { EmptyState } from '@/components/common/EmptyState';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Input } from '@/components/ui/input';
import { ScrollArea } from '@/components/ui/scroll-area';
import { Skeleton } from '@/components/ui/skeleton';
import { getCountryLabel } from '@/core/utils/format';
import { cn } from '@/lib/utils';
import { customerApi } from './api';
import { ContactPanel } from './ContactPanel';

export function ContactPage() {
  const [keyword, setKeyword] = useState('');
  const [selectedCustomerId, setSelectedCustomerId] = useState<string | null>(null);

  const { data: customerPage, isLoading } = useQuery({
    queryKey: ['customer', 'contact-page-customers', keyword],
    queryFn: () =>
      customerApi.pageCustomers({
        pageNo: 1,
        pageSize: 30,
        sceneType: 'ALL',
        keyword: keyword.trim() || undefined,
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
        title="联系人管理"
        description="按所属客户查阅与维护采购/决策联系人，列表自动脱敏保护，支持授权查看明文与切换主联系人"
      />

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
        <div className="rounded-xl border border-border bg-surface p-3 lg:col-span-4">
          <div className="relative mb-3">
            <Search className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-foreground-subtle" />
            <Input
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="搜索私海客户名称..."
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
                      onClick={() => setSelectedCustomerId(c.id)}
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
                      <div className="mt-1 text-xs text-foreground-muted">
                        {getCountryLabel(c.countryCode)}
                        {c.primaryContact ? ` · 主联系人：${c.primaryContact.name}` : ''}
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </ScrollArea>
        </div>

        <div className="lg:col-span-8 space-y-3">
          {selectedCustomer ? (
            <>
              <div className="rounded-xl border border-border bg-surface px-4 py-3 flex items-center justify-between">
                <div>
                  <div className="text-sm font-semibold text-foreground">
                    {selectedCustomer.name}
                  </div>
                  <div className="text-xs text-foreground-muted">
                    {getCountryLabel(selectedCustomer.countryCode)}
                    {selectedCustomer.domain ? ` · ${selectedCustomer.domain}` : ''}
                  </div>
                </div>
                <StatusBadge label={`${selectedCustomer.level} 级`} tone="primary" withDot={false} />
              </div>
              <ContactPanel customerId={selectedCustomer.id} />
            </>
          ) : (
            <EmptyState
              icon={<Contact className="h-5 w-5" />}
              title="请先选择左侧客户"
              description="选择私海客户后即可查看其全部联系人。"
            />
          )}
        </div>
      </div>
    </div>
  );
}
