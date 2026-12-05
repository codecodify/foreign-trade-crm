import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { KeyRound, LogOut, ShieldAlert } from 'lucide-react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { z } from 'zod';
import { ThemeToggle } from '@/components/common/ThemeToggle';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { apiDelete, apiPut } from '@/core/api/client';
import type { MutationResponse } from '@/core/api/types';
import { useAuthStore } from '@/core/auth/auth-store';

const schema = z
  .object({
    oldPassword: z.string().min(1, '请输入当前初始密码'),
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

export function ForcePasswordPage() {
  const navigate = useNavigate();
  const username = useAuthStore((s) => s.username);
  const clearSession = useAuthStore((s) => s.clearSession);

  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      oldPassword: '',
      newPassword: '',
      confirmPassword: '',
    },
  });

  const updateMutation = useMutation({
    mutationFn: (values: FormValues) =>
      apiPut<MutationResponse>('/admin-api/system/user/update-password', {
        oldPassword: values.oldPassword,
        newPassword: values.newPassword,
      }),
    onSuccess: () => {
      toast.success('初始密码修改成功，请使用新密码重新登录');
      clearSession();
      navigate('/login', { replace: true });
    },
  });

  const handleLogout = async () => {
    try {
      await apiDelete<void>('/admin-api/system/auth/logout', {
        suppressErrorToast: true,
      });
    } catch {
      // always clear session
    }
    clearSession();
    navigate('/login', { replace: true });
  };

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-background px-4 py-8">
      <div className="mb-4 flex w-full max-w-md items-center justify-between">
        <span className="text-xs font-medium text-foreground-muted">
          当前账号：{username || '已登录用户'}
        </span>
        <div className="flex items-center gap-1">
          <ThemeToggle />
          <Button variant="ghost" size="sm" onClick={() => void handleLogout()}>
            <LogOut className="h-3.5 w-3.5" />
            退出登录
          </Button>
        </div>
      </div>

      <Card className="w-full max-w-md">
        <CardContent className="p-6 sm:p-7">
          <div className="mb-5 flex items-start gap-3 rounded-xl border border-warning/30 bg-warning-soft p-3.5">
            <ShieldAlert className="mt-0.5 h-4 w-4 text-warning shrink-0" />
            <div className="space-y-1 text-xs">
              <div className="font-semibold text-warning">安全要求：必须先修改初始密码</div>
              <p className="text-foreground-muted leading-relaxed">
                在完成改密前，其余业务接口已被安全拦截器受限。修改成功后当前会话会注销，请用新密码重新登录。
              </p>
            </div>
          </div>

          <form
            onSubmit={form.handleSubmit((vals) => updateMutation.mutate(vals))}
            className="space-y-4"
          >
            <div className="space-y-1.5">
              <Label htmlFor="fp-old">当前密码</Label>
              <Input
                id="fp-old"
                type="password"
                autoComplete="current-password"
                {...form.register('oldPassword')}
              />
              {form.formState.errors.oldPassword && (
                <p className="text-xs text-danger">
                  {form.formState.errors.oldPassword.message}
                </p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="fp-new">新密码（6–72 字节）</Label>
              <Input
                id="fp-new"
                type="password"
                autoComplete="new-password"
                {...form.register('newPassword')}
              />
              {form.formState.errors.newPassword && (
                <p className="text-xs text-danger">
                  {form.formState.errors.newPassword.message}
                </p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="fp-confirm">确认新密码</Label>
              <Input
                id="fp-confirm"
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

            <Button
              type="submit"
              className="w-full"
              disabled={updateMutation.isPending}
            >
              <KeyRound className="h-4 w-4" />
              {updateMutation.isPending ? '保存中...' : '确认修改并重新登录'}
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
