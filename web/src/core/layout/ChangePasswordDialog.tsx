import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { KeyRound } from 'lucide-react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { z } from 'zod';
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
import { apiPut } from '@/core/api/client';
import type { MutationResponse } from '@/core/api/types';
import { useAuthStore } from '@/core/auth/auth-store';

const schema = z
  .object({
    oldPassword: z.string().min(1, '请输入原密码'),
    newPassword: z
      .string()
      .min(6, '新密码至少 6 个字符')
      .refine((v) => v.trim().length > 0, '新密码不能全为空白')
      .refine((v) => new TextEncoder().encode(v).length <= 72, '新密码不能超过 72 字节'),
    confirmPassword: z.string().min(1, '请确认新密码'),
  })
  .refine((vals) => vals.newPassword === vals.confirmPassword, {
    message: '两次输入的新密码不一致',
    path: ['confirmPassword'],
  });

type FormValues = z.infer<typeof schema>;

interface ChangePasswordDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}

export function ChangePasswordDialog({ open, onOpenChange }: ChangePasswordDialogProps) {
  const navigate = useNavigate();
  const clearSession = useAuthStore((s) => s.clearSession);

  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      oldPassword: '',
      newPassword: '',
      confirmPassword: '',
    },
  });

  const mutation = useMutation({
    mutationFn: (values: FormValues) =>
      apiPut<MutationResponse>('/admin-api/system/user/update-password', {
        oldPassword: values.oldPassword,
        newPassword: values.newPassword,
      }),
    onSuccess: () => {
      toast.success('密码已更新，全部旧会话已失效，请使用新密码重新登录');
      onOpenChange(false);
      clearSession();
      navigate('/login', { replace: true });
    },
  });

  const handleClose = (nextOpen: boolean) => {
    if (!nextOpen) {
      form.reset();
    }
    onOpenChange(nextOpen);
  };

  return (
    <Dialog open={open} onOpenChange={handleClose}>
      <DialogContent className="max-w-md p-0">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <KeyRound className="h-4 w-4 text-primary-text" />
            修改登录密码
          </DialogTitle>
          <DialogDescription>
            修改密码后当前所有登录令牌将同步吊销，需使用新密码重新登录。
          </DialogDescription>
        </DialogHeader>

        <form
          onSubmit={form.handleSubmit((vals) => mutation.mutate(vals))}
          className="space-y-4 px-5 py-4"
        >
          <div className="space-y-1.5">
            <Label htmlFor="cp-old">原密码</Label>
            <Input
              id="cp-old"
              type="password"
              autoComplete="current-password"
              {...form.register('oldPassword')}
            />
            {form.formState.errors.oldPassword && (
              <p className="text-xs text-danger">{form.formState.errors.oldPassword.message}</p>
            )}
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="cp-new">新密码（6–72 字符）</Label>
            <Input
              id="cp-new"
              type="password"
              autoComplete="new-password"
              {...form.register('newPassword')}
            />
            {form.formState.errors.newPassword && (
              <p className="text-xs text-danger">{form.formState.errors.newPassword.message}</p>
            )}
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="cp-confirm">确认新密码</Label>
            <Input
              id="cp-confirm"
              type="password"
              autoComplete="new-password"
              {...form.register('confirmPassword')}
            />
            {form.formState.errors.confirmPassword && (
              <p className="text-xs text-danger">
                {form.formState.errors.confirmPassword.message}
              </p>
            )}
          </div>

          <DialogFooter className="-mx-5 -mb-4 mt-4">
            <Button type="button" variant="outline" onClick={() => handleClose(false)}>
              取消
            </Button>
            <Button type="submit" disabled={mutation.isPending}>
              {mutation.isPending ? '提交中...' : '确认修改'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
