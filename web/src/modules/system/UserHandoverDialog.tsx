import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowRightLeft, Loader2, ShieldAlert } from 'lucide-react';
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { StatusBadge } from '@/components/common/StatusBadge';
import { UserSelect } from '@/components/common/UserSelect';
import { Button } from '@/components/ui/button';
import { Checkbox } from '@/components/ui/checkbox';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { sharedLookupKeys } from '@/core/api/lookups';
import { useAuthStore } from '@/core/auth/auth-store';
import { systemApi } from './api';
import type { UserItem } from './types';

interface UserHandoverDialogProps {
  user: UserItem | null;
  onOpenChange: (open: boolean) => void;
  onHandoverCompleted: () => void;
}

export function UserHandoverDialog({
  user,
  onOpenChange,
  onHandoverCompleted,
}: UserHandoverDialogProps) {
  const queryClient = useQueryClient();
  const currentUserId = useAuthStore((s) => s.userInfo?.id);

  const [targetUserId, setTargetUserId] = useState<string | null>(null);
  const [customerStrategy, setCustomerStrategy] = useState<'TRANSFER_TO_USER' | 'RETURN_TO_POOL'>(
    'TRANSFER_TO_USER',
  );
  const [disableSourceUser, setDisableSourceUser] = useState(true);
  const [reason, setReason] = useState('员工离职工作交接');

  const isSelf = Boolean(user && currentUserId && user.id === currentUserId);

  useEffect(() => {
    if (user) {
      setTargetUserId(null);
      setCustomerStrategy('TRANSFER_TO_USER');
      setDisableSourceUser(!isSelf);
      setReason('员工离职工作交接');
    }
  }, [user, isSelf]);

  const previewQuery = useQuery({
    queryKey: ['system', 'user', 'handover', 'preview', user?.id],
    queryFn: () => systemApi.previewUserHandover(user!.id),
    enabled: Boolean(user?.id),
  });

  const executeMutation = useMutation({
    mutationFn: () =>
      systemApi.executeUserHandover({
        fromUserId: user!.id,
        targetUserId: targetUserId!,
        customerStrategy,
        disableSourceUser: isSelf ? false : disableSourceUser,
        reason: reason.trim() || undefined,
      }),
    onSuccess: (res) => {
      const breakdown = res.items
        .filter((i) => i.transferredCount > 0)
        .map((i) => `${i.displayName} ${i.transferredCount} 条`)
        .join('、');
      toast.success(
        `交接完成，共移交 ${res.totalTransferredCount} 条业务记录${breakdown ? `（${breakdown}）` : ''}${res.sourceUserDisabled ? '，并已禁用原账号' : ''}`,
      );
      void queryClient.invalidateQueries({ queryKey: ['system', 'user'] });
      void queryClient.invalidateQueries({ queryKey: sharedLookupKeys.users });
      void queryClient.invalidateQueries({ queryKey: ['customer'] });
      void queryClient.invalidateQueries({ queryKey: ['lead'] });
      void queryClient.invalidateQueries({ queryKey: ['inquiry'] });
      void queryClient.invalidateQueries({ queryKey: ['activity'] });
      onHandoverCompleted();
      onOpenChange(false);
    },
  });

  const preview = previewQuery.data;

  return (
    <Dialog open={Boolean(user)} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <ArrowRightLeft className="h-4 w-4 text-primary-text" />
            离职员工一键工作交接
          </DialogTitle>
          <DialogDescription>
            正在处理员工「{user?.nickname}（@{user?.username}）」名下的在手客户、线索、询盘与未完成待办任务
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-4">
          {/* 待交接业务统计 */}
          <div className="rounded-xl border border-border bg-surface-subtle/40 p-3.5 space-y-2.5">
            <div className="flex items-center justify-between text-xs">
              <span className="font-semibold text-foreground">名下待交接业务统计</span>
              {preview && (
                <StatusBadge
                  label={`待交接合计 ${preview.totalPendingCount} 项`}
                  tone={preview.totalPendingCount > 0 ? 'warning' : 'default'}
                />
              )}
            </div>
            {previewQuery.isLoading ? (
              <div className="flex items-center gap-2 py-3 text-xs text-foreground-muted">
                <Loader2 className="h-3.5 w-3.5 animate-spin" />
                正在统计该员工名下的客户、线索、询盘与待办任务...
              </div>
            ) : (
              <div className="grid grid-cols-2 gap-2">
                {preview?.items.map((item) => (
                  <div
                    key={item.bizType}
                    className="flex items-center justify-between rounded-lg border border-border bg-background px-3 py-2 text-xs"
                  >
                    <span className="text-foreground-muted">{item.displayName}</span>
                    <span className="font-semibold tabular-nums text-foreground">
                      {item.pendingCount}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="space-y-1.5">
            <Label>工作接收人（仅限在职启用员工）*</Label>
            <UserSelect
              value={targetUserId}
              onChange={setTargetUserId}
              excludeUserIds={user ? [user.id] : undefined}
              placeholder="选择接替跟进的同事..."
            />
          </div>

          <div className="space-y-1.5">
            <Label>私海客户处置方式</Label>
            <Select
              value={customerStrategy}
              onValueChange={(val) =>
                setCustomerStrategy(val as 'TRANSFER_TO_USER' | 'RETURN_TO_POOL')
              }
            >
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="TRANSFER_TO_USER">
                  全部私海客户（含商机/报价/订单/回款）直接移交给接收人
                </SelectItem>
                <SelectItem value="RETURN_TO_POOL">
                  私海客户统一退回公海池（在途单据仍移交接收人）
                </SelectItem>
              </SelectContent>
            </Select>
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="handover-reason">交接说明 / 备注</Label>
            <Textarea
              id="handover-reason"
              rows={2}
              maxLength={255}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="例如：因业务调整/员工离职，工作全部交接给新同事跟进"
            />
          </div>

          <label className="flex items-start gap-2.5 rounded-xl border border-border bg-surface-subtle/40 p-3 text-xs cursor-pointer">
            <Checkbox
              checked={!isSelf && disableSourceUser}
              disabled={isSelf}
              onCheckedChange={(checked) => setDisableSourceUser(checked === true)}
              className="mt-0.5"
            />
            <div className="space-y-0.5">
              <div className="font-medium text-foreground">
                交接完成后同步禁用「{user?.nickname}」账号并强制下线
              </div>
              <div className="text-foreground-muted">
                {isSelf ? (
                  <span className="flex items-center gap-1 text-warning-text">
                    <ShieldAlert className="h-3 w-3" />
                    当前操作账号为本人，系统禁止在交接时禁用自己
                  </span>
                ) : (
                  '停用账号并立即使其退出登录，防止离职后继续查看客户资料'
                )}
              </div>
            </div>
          </label>
        </div>

        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            onClick={() => onOpenChange(false)}
            disabled={executeMutation.isPending}
          >
            取消
          </Button>
          <Button
            type="button"
            disabled={!targetUserId || previewQuery.isLoading || executeMutation.isPending}
            onClick={() => executeMutation.mutate()}
          >
            {executeMutation.isPending ? '正在交接...' : '确认执行一键交接'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
