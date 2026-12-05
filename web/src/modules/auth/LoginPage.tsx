import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { Globe2, Lock, ShieldCheck, Sparkles } from 'lucide-react';
import { useForm } from 'react-hook-form';
import { useLocation, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { z } from 'zod';
import { ThemeToggle } from '@/components/common/ThemeToggle';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { apiPost } from '@/core/api/client';
import { useAuthStore, type LoginUserInfo } from '@/core/auth/auth-store';

interface AuthLoginResponse {
  token: string;
  expireTime: string;
  userInfo: LoginUserInfo;
  passwordChangeRequired: boolean;
}

const loginSchema = z.object({
  username: z.string().trim().min(1, '请输入登录账号').max(64, '账号长度不能超过 64'),
  password: z.string().min(1, '请输入登录密码'),
});

type LoginFormValues = z.infer<typeof loginSchema>;

export function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const setSession = useAuthStore((s) => s.setSession);

  const form = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: {
      username: '',
      password: '',
    },
  });

  const loginMutation = useMutation({
    mutationFn: (values: LoginFormValues) =>
      apiPost<AuthLoginResponse>(
        '/admin-api/system/auth/login',
        values,
        { skipAuth: true },
      ),
    onSuccess: (data, variables) => {
      setSession({
        token: data.token,
        expireTime: data.expireTime,
        userInfo: data.userInfo,
        passwordChangeRequired: data.passwordChangeRequired,
        username: variables.username,
      });

      if (data.passwordChangeRequired || data.userInfo.passwordChangeRequired) {
        toast.info('首次登录或管理员重置密码后，请先修改初始密码');
        navigate('/force-password', { replace: true });
        return;
      }

      toast.success('登录成功');
      const fromPath = (location.state as { from?: { pathname?: string } } | null)?.from
        ?.pathname;
      navigate(fromPath && fromPath !== '/login' ? fromPath : '/workspace', {
        replace: true,
      });
    },
  });

  return (
    <div className="relative flex min-h-screen flex-col justify-between bg-background px-4 py-8">
      <div className="mx-auto flex w-full max-w-5xl items-center justify-between">
        <div className="flex items-center gap-2.5">
          <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-xs">
            <Globe2 className="h-4.5 w-4.5" />
          </span>
          <div>
            <div className="text-sm font-semibold tracking-tight text-foreground">
              外贸 AI CRM
            </div>
            <div className="text-[11px] text-foreground-subtle">
              Private Foreign Trade Inquiry & Customer Workspace
            </div>
          </div>
        </div>
        <ThemeToggle />
      </div>

      <div className="mx-auto grid w-full max-w-5xl items-center gap-10 py-8 lg:grid-cols-12">
        {/* 左侧产品价值说明 */}
        <div className="hidden space-y-6 lg:col-span-7 lg:block">
          <div className="inline-flex items-center gap-2 rounded-full border border-border bg-surface px-3 py-1 text-xs font-medium text-foreground-muted">
            <Sparkles className="h-3.5 w-3.5 text-primary-text" />
            私有化部署 · 防撞单闭环 · 人工确认式 AI
          </div>
          <h1 className="text-3xl font-semibold tracking-tight text-foreground leading-tight">
            把外贸询盘、客户资产与团队协同留在自己手里
          </h1>
          <p className="max-w-lg text-sm leading-relaxed text-foreground-muted">
            面向外贸工厂与贸易团队的业务工作台。打通查重防撞单、公海私海流转、跟进提醒与权限隔离，告别漏跟进与离职带走客户。
          </p>
          <div className="grid max-w-lg grid-cols-2 gap-3 pt-2">
            <div className="rounded-xl border border-border bg-surface p-4">
              <div className="text-xs font-semibold text-foreground">多字段查重防撞单</div>
              <p className="mt-1 text-xs text-foreground-muted">
                公司名、域名、企业邮箱与 WhatsApp 规范化比对，自动排除公共邮箱后缀。
              </p>
            </div>
            <div className="rounded-xl border border-border bg-surface p-4">
              <div className="text-xs font-semibold text-foreground">精细公海流转规则</div>
              <p className="mt-1 text-xs text-foreground-muted">
                按客户等级设置回收周期、原负责人冷却期、持有上限与并发安全抢领。
              </p>
            </div>
          </div>
        </div>

        {/* 右侧登录卡片 */}
        <div className="lg:col-span-5">
          <Card className="border-border shadow-sm">
            <CardContent className="p-6 sm:p-7">
              <div className="mb-6 space-y-1.5">
                <h2 className="text-xl font-semibold tracking-tight text-foreground">
                  登录工作台
                </h2>
                <p className="text-xs text-foreground-muted">
                  请使用企业管理员分配的账号密码登录系统
                </p>
              </div>

              <form
                onSubmit={form.handleSubmit((vals) => loginMutation.mutate(vals))}
                className="space-y-4"
              >
                <div className="space-y-1.5">
                  <Label htmlFor="login-username">登录账号</Label>
                  <Input
                    id="login-username"
                    autoComplete="username"
                    placeholder="例如：admin"
                    {...form.register('username')}
                  />
                  {form.formState.errors.username && (
                    <p className="text-xs text-danger">
                      {form.formState.errors.username.message}
                    </p>
                  )}
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="login-password">登录密码</Label>
                  <Input
                    id="login-password"
                    type="password"
                    autoComplete="current-password"
                    placeholder="请输入登录密码"
                    {...form.register('password')}
                  />
                  {form.formState.errors.password && (
                    <p className="text-xs text-danger">
                      {form.formState.errors.password.message}
                    </p>
                  )}
                </div>

                <Button
                  type="submit"
                  className="w-full h-10"
                  disabled={loginMutation.isPending}
                >
                  <Lock className="h-4 w-4" />
                  {loginMutation.isPending ? '验证登录中...' : '登录'}
                </Button>
              </form>

              <div className="mt-5 flex items-center gap-2 rounded-lg bg-surface-subtle px-3 py-2.5 text-[11px] text-foreground-muted">
                <ShieldCheck className="h-4 w-4 text-primary-text shrink-0" />
                <span>
                  连续输错密码将触发账号临时锁定保护；支持管理员首次登录强制改密。
                </span>
              </div>
            </CardContent>
          </Card>
        </div>
      </div>

      <footer className="mx-auto flex w-full max-w-5xl items-center justify-between text-xs text-foreground-subtle">
        <span>AI-CRM Core · AGPL-3.0 + Commercial Dual License</span>
        <span>Warm Stone Edition</span>
      </footer>
    </div>
  );
}
