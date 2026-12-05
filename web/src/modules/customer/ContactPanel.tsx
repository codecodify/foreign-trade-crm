import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Crown, Pencil, Plus, Star, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { EmptyState } from '@/components/common/EmptyState';
import { MaskedValue } from '@/components/common/MaskedValue';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Skeleton } from '@/components/ui/skeleton';
import { Textarea } from '@/components/ui/textarea';
import { buildPatchPayload, MaskedFieldWriteError } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { customerApi } from './api';
import type { ContactItem } from './types';

const contactSchema = z.object({
  name: z.string().trim().min(1, '请输入联系人姓名').max(64),
  title: z.string().max(64).optional().or(z.literal('')),
  email: z.string().max(128).optional().or(z.literal('')),
  mobile: z.string().max(32).optional().or(z.literal('')),
  whatsapp: z.string().max(32).optional().or(z.literal('')),
  remark: z.string().max(500).optional().or(z.literal('')),
});

type ContactFormValues = z.infer<typeof contactSchema>;

interface ContactPanelProps {
  customerId: string;
  readOnly?: boolean;
  preloadedContacts?: ContactItem[];
}

export function ContactPanel({
  customerId,
  readOnly = false,
  preloadedContacts,
}: ContactPanelProps) {
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = !readOnly && hasPermission(perms, 'customer:contact:create');
  const canUpdate = !readOnly && hasPermission(perms, 'customer:contact:update');
  const canDelete = !readOnly && hasPermission(perms, 'customer:contact:delete');
  const canViewPlain = !readOnly && hasPermission(perms, 'customer:contact:plain');

  const [revealedMap, setRevealedMap] = useState<Record<string, ContactItem>>({});
  const [revealingId, setRevealingId] = useState<string | null>(null);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<ContactItem | null>(null);
  const [initialSnapshot, setInitialSnapshot] = useState<ContactFormValues | null>(null);
  const [deleting, setDeleting] = useState<ContactItem | null>(null);

  const { data: fetchedContacts = [], isLoading } = useQuery({
    queryKey: ['customer', 'contacts', customerId],
    queryFn: () => customerApi.listContactsByCustomer(customerId),
    enabled: Boolean(customerId) && !preloadedContacts,
  });

  const contacts = preloadedContacts ?? fetchedContacts;

  const form = useForm<ContactFormValues>({
    resolver: zodResolver(contactSchema),
    defaultValues: {
      name: '',
      title: '',
      email: '',
      mobile: '',
      whatsapp: '',
      remark: '',
    },
  });

  const invalidateContacts = () => {
    void queryClient.invalidateQueries({ queryKey: ['customer', 'contacts', customerId] });
    void queryClient.invalidateQueries({ queryKey: ['customer', 'detail', customerId] });
    void queryClient.invalidateQueries({ queryKey: ['customer', 'profile'] });
  };

  const createMutation = useMutation({
    mutationFn: (vals: ContactFormValues) =>
      customerApi.createContact({
        customerId,
        name: vals.name,
        title: vals.title?.trim() || undefined,
        email: vals.email?.trim() || undefined,
        mobile: vals.mobile?.trim() || undefined,
        whatsapp: vals.whatsapp?.trim() || undefined,
        remark: vals.remark?.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('联系人已添加');
      setDialogOpen(false);
      invalidateContacts();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: Record<string, unknown> & { id: string }) =>
      customerApi.updateContact(payload),
    onSuccess: (res) => {
      toast.success(res.success ? '联系人已更新' : '未修改任何字段');
      setDialogOpen(false);
      setEditing(null);
      setInitialSnapshot(null);
      setRevealedMap({});
      invalidateContacts();
    },
  });

  const setPrimaryMutation = useMutation({
    mutationFn: (contactId: string) =>
      customerApi.setPrimaryContact({ id: contactId, customerId }),
    onSuccess: () => {
      toast.success('已切换主联系人');
      invalidateContacts();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => customerApi.deleteContact(id),
    onSuccess: () => {
      toast.success('联系人已删除');
      setDeleting(null);
      invalidateContacts();
    },
  });

  const handleReveal = async (id: string) => {
    setRevealingId(id);
    try {
      const plain = await customerApi.getContact(id);
      setRevealedMap((prev) => ({ ...prev, [id]: plain }));
    } finally {
      setRevealingId(null);
    }
  };

  const openCreate = () => {
    setEditing(null);
    setInitialSnapshot(null);
    form.reset({
      name: '',
      title: '',
      email: '',
      mobile: '',
      whatsapp: '',
      remark: '',
    });
    setDialogOpen(true);
  };

  const openEdit = async (item: ContactItem) => {
    try {
      const detail = await customerApi.getContact(item.id);
      const snapshot: ContactFormValues = {
        name: detail.name,
        title: detail.title ?? '',
        email: detail.email ?? '',
        mobile: detail.mobile ?? '',
        whatsapp: detail.whatsapp ?? '',
        remark: detail.remark ?? '',
      };
      setEditing(detail);
      setInitialSnapshot(snapshot);
      form.reset(snapshot);
      setDialogOpen(true);
    } catch {
      // handled globally
    }
  };

  const onSubmit = (vals: ContactFormValues) => {
    if (!editing || !initialSnapshot) {
      createMutation.mutate(vals);
      return;
    }

    try {
      const payload = buildPatchPayload(editing.id, initialSnapshot, vals, {
        maskedFields: ['email', 'mobile', 'whatsapp'],
        nullableFields: ['title', 'email', 'mobile', 'whatsapp', 'remark'],
      });
      if (Object.keys(payload).length <= 1) {
        toast.info('未修改任何字段');
        setDialogOpen(false);
        return;
      }
      updateMutation.mutate(payload);
    } catch (err) {
      if (err instanceof MaskedFieldWriteError) {
        form.setError(err.field as keyof ContactFormValues, { message: err.message });
        toast.error(err.message);
        return;
      }
      throw err;
    }
  };

  return (
    <div className="space-y-3">
      {canCreate && (
        <div className="flex items-center justify-between">
          <span className="text-xs text-foreground-muted">
            列表展示已自动脱敏；{canViewPlain ? '具备明文权限可点击「明文」查看。' : '明文仅限授权角色查看。'}
          </span>
          <Button size="sm" onClick={openCreate}>
            <Plus className="h-3.5 w-3.5" />
            新增联系人
          </Button>
        </div>
      )}

      {isLoading ? (
        <div className="space-y-2">
          <Skeleton className="h-24 w-full rounded-xl" />
          <Skeleton className="h-24 w-full rounded-xl" />
        </div>
      ) : contacts.length === 0 ? (
        <EmptyState
          title="暂无联系人"
          description={readOnly ? '该公海客户暂未登记联系人。' : '为该客户添加海外采购或决策联系人。'}
          action={
            canCreate && (
              <Button size="sm" onClick={openCreate}>
                <Plus className="h-3.5 w-3.5" />
                新增联系人
              </Button>
            )
          }
        />
      ) : (
        <div className="space-y-2.5">
          {contacts.map((raw) => {
            const c = revealedMap[raw.id] ?? raw;
            return (
              <div
                key={c.id}
                className="rounded-xl border border-border bg-surface p-4"
              >
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-sm font-semibold text-foreground">{c.name}</span>
                      {c.title && (
                        <span className="text-xs text-foreground-muted">· {c.title}</span>
                      )}
                      {c.primaryContact && (
                        <StatusBadge
                          label={
                            <span className="inline-flex items-center gap-1">
                              <Crown className="h-3 w-3" /> 主联系人
                            </span>
                          }
                          tone="primary"
                          withDot={false}
                        />
                      )}
                    </div>
                  </div>
                  <div className="flex items-center gap-1">
                    {canUpdate && !c.primaryContact && (
                      <Button
                        variant="ghost"
                        size="sm"
                        disabled={setPrimaryMutation.isPending}
                        onClick={() => setPrimaryMutation.mutate(c.id)}
                      >
                        <Star className="h-3.5 w-3.5" />
                        设为主联系人
                      </Button>
                    )}
                    {canUpdate && (
                      <Button
                        variant="ghost"
                        size="iconSm"
                        onClick={() => void openEdit(c)}
                        aria-label="编辑联系人"
                      >
                        <Pencil className="h-3.5 w-3.5" />
                      </Button>
                    )}
                    {canDelete && (
                      <Button
                        variant="ghost"
                        size="iconSm"
                        onClick={() => setDeleting(c)}
                        className="text-danger hover:text-danger"
                        aria-label="删除联系人"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </Button>
                    )}
                  </div>
                </div>

                <div className="mt-3 grid grid-cols-1 gap-2 text-xs sm:grid-cols-3">
                  <div className="rounded-lg bg-surface-subtle/60 px-3 py-2">
                    <div className="text-[11px] text-foreground-subtle mb-0.5">邮箱</div>
                    <MaskedValue
                      value={c.email}
                      canReveal={canViewPlain}
                      revealing={revealingId === c.id}
                      onReveal={() => void handleReveal(c.id)}
                    />
                  </div>
                  <div className="rounded-lg bg-surface-subtle/60 px-3 py-2">
                    <div className="text-[11px] text-foreground-subtle mb-0.5">电话</div>
                    <MaskedValue
                      value={c.mobile}
                      canReveal={canViewPlain}
                      revealing={revealingId === c.id}
                      onReveal={() => void handleReveal(c.id)}
                    />
                  </div>
                  <div className="rounded-lg bg-surface-subtle/60 px-3 py-2">
                    <div className="text-[11px] text-foreground-subtle mb-0.5">WhatsApp</div>
                    <MaskedValue
                      value={c.whatsapp}
                      canReveal={canViewPlain}
                      revealing={revealingId === c.id}
                      onReveal={() => void handleReveal(c.id)}
                    />
                  </div>
                </div>

                {c.remark && (
                  <p className="mt-2.5 text-xs text-foreground-muted">备注：{c.remark}</p>
                )}
              </div>
            );
          })}
        </div>
      )}

      {/* 新增 / 编辑联系人弹窗 */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑联系人' : '新增联系人'}</DialogTitle>
            <DialogDescription>
              {editing
                ? '如联系方式维持带 * 号的脱敏串未更改，将自动跳过不覆盖原明文；请勿手工输入 * 号。'
                : '同一客户下联系人邮箱或 WhatsApp 也会参与防撞单查重。'}
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="ct-name">姓名 *</Label>
                <Input id="ct-name" placeholder="例如：John Meyer" {...form.register('name')} />
                {form.formState.errors.name && (
                  <p className="text-xs text-danger">{form.formState.errors.name.message}</p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="ct-title">职位</Label>
                <Input id="ct-title" placeholder="Purchasing Manager" {...form.register('title')} />
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="ct-email">邮箱</Label>
              <Input id="ct-email" placeholder="buyer@company.com" {...form.register('email')} />
              {form.formState.errors.email && (
                <p className="text-xs text-danger">{form.formState.errors.email.message}</p>
              )}
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="ct-mobile">电话</Label>
                <Input id="ct-mobile" placeholder="+49 30 123456" {...form.register('mobile')} />
                {form.formState.errors.mobile && (
                  <p className="text-xs text-danger">{form.formState.errors.mobile.message}</p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="ct-wa">WhatsApp</Label>
                <Input id="ct-wa" placeholder="+49 170 1234567" {...form.register('whatsapp')} />
                {form.formState.errors.whatsapp && (
                  <p className="text-xs text-danger">{form.formState.errors.whatsapp.message}</p>
                )}
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="ct-remark">备注</Label>
              <Textarea id="ct-remark" rows={2} {...form.register('remark')} />
            </div>

            <DialogFooter className="-mx-5 -mb-4 mt-4">
              <Button type="button" variant="outline" onClick={() => setDialogOpen(false)}>
                取消
              </Button>
              <Button
                type="submit"
                disabled={createMutation.isPending || updateMutation.isPending}
              >
                保存
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除联系人"
        description={`确定要删除联系人「${deleting?.name}」吗？`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleting) deleteMutation.mutate(deleting.id);
        }}
      />
    </div>
  );
}
