import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ShieldOff } from 'lucide-react';
import { useEffect, type ReactNode } from 'react';
import {
  BrowserRouter,
  Navigate,
  Route,
  Routes,
  useNavigate,
} from 'react-router-dom';
import { Toaster } from 'sonner';
import { EmptyState } from '@/components/common/EmptyState';
import { Button } from '@/components/ui/button';
import { TooltipProvider } from '@/components/ui/tooltip';
import { setAuthRedirectHandler } from '@/core/api/client';
import { useAuthStore } from '@/core/auth/auth-store';
import {
  RedirectIfAuthenticated,
  RequireAuth,
  RequireForcePasswordAuth,
} from '@/core/auth/guards';
import { hasPermission } from '@/core/auth/permission';
import { extensionRegistry } from '@/core/extensions/registry';
import { AppShell } from '@/core/layout/AppShell';
import { bindSystemThemeListener, useThemeStore } from '@/core/theme/theme-store';
import { FollowUpPage } from '@/modules/activity/FollowUpPage';
import { ReminderPage } from '@/modules/activity/ReminderPage';
import { TaskPage } from '@/modules/activity/TaskPage';
import { ForcePasswordPage } from '@/modules/auth/ForcePasswordPage';
import { LoginPage } from '@/modules/auth/LoginPage';
import { BlacklistPage } from '@/modules/customer/BlacklistPage';
import { ContactPage } from '@/modules/customer/ContactPage';
import { CustomerProfilePage } from '@/modules/customer/CustomerProfilePage';
import { PoolConfigPage } from '@/modules/customer/PoolConfigPage';
import { PoolPage } from '@/modules/customer/PoolPage';
import { InquiryInboxPage } from '@/modules/inquiry/InquiryInboxPage';
import { LeadPage } from '@/modules/lead/LeadPage';
import { MailPage } from '@/modules/mail/MailPage';
import { OpportunityPage } from '@/modules/opportunity/OpportunityPage';
import { OrderPage } from '@/modules/order/OrderPage';
import { ProductCatalogPage } from '@/modules/product/ProductCatalogPage';
import { ProductCategoryPage } from '@/modules/product/ProductCategoryPage';
import { QuotationPage } from '@/modules/quotation/QuotationPage';
import { ReceiptPage } from '@/modules/receipt/ReceiptPage';
import { ReceiptPlanPage } from '@/modules/receipt/ReceiptPlanPage';
import { StatisticsDashboardPage } from '@/modules/statistics/StatisticsDashboardPage';
import { CompanyProfilePage } from '@/modules/system/CompanyProfilePage';
import { CurrencyPage } from '@/modules/system/CurrencyPage';
import { DeptPage } from '@/modules/system/DeptPage';
import { LoginLogPage } from '@/modules/system/LoginLogPage';
import { MenuPage } from '@/modules/system/MenuPage';
import { RolePage } from '@/modules/system/RolePage';
import { UserPage } from '@/modules/system/UserPage';
import { WorkspacePage } from '@/modules/workspace/WorkspacePage';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: false,
      refetchOnWindowFocus: false,
    },
  },
});

function RoutePermissionGuard({
  permission,
  children,
}: {
  permission: string;
  children: ReactNode;
}) {
  const navigate = useNavigate();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  if (!hasPermission(perms, permission)) {
    return (
      <EmptyState
        icon={<ShieldOff className="h-5 w-5 text-danger" />}
        title="暂无此页面的访问权限"
        description={`需要权限标识：${permission}。如需开通，请联系企业管理员调整角色授权。`}
        action={
          <Button variant="outline" onClick={() => navigate('/workspace')}>
            返回工作台
          </Button>
        }
      />
    );
  }
  return <>{children}</>;
}

function AuthNavigationBridge() {
  const navigate = useNavigate();

  useEffect(() => {
    setAuthRedirectHandler((reason) => {
      if (reason === 'unauthorized') {
        navigate('/login', { replace: true });
      } else if (reason === 'force-password') {
        navigate('/force-password', { replace: true });
      }
    });
    return () => setAuthRedirectHandler(null);
  }, [navigate]);

  return null;
}

function AppRoutes() {
  const extensionRoutes = extensionRegistry.getRoutes();

  return (
    <Routes>
      <Route
        path="/login"
        element={
          <RedirectIfAuthenticated>
            <LoginPage />
          </RedirectIfAuthenticated>
        }
      />

      <Route element={<RequireForcePasswordAuth />}>
        <Route path="/force-password" element={<ForcePasswordPage />} />
      </Route>

      <Route element={<RequireAuth />}>
        <Route element={<AppShell />}>
          <Route path="/workspace" element={<WorkspacePage />} />

          {/* 客户管理 */}
          <Route
            path="/customer/profile"
            element={
              <RoutePermissionGuard permission="customer:customer:query">
                <CustomerProfilePage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/customer/contact"
            element={
              <RoutePermissionGuard permission="customer:contact:query">
                <ContactPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/customer/pool"
            element={
              <RoutePermissionGuard permission="customer:pool:query">
                <PoolPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/customer/pool-config"
            element={
              <RoutePermissionGuard permission="customer:pool-config:query">
                <PoolConfigPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/customer/blacklist"
            element={
              <RoutePermissionGuard permission="customer:blacklist:query">
                <BlacklistPage />
              </RoutePermissionGuard>
            }
          />

          {/* 跟进与待办 */}
          <Route
            path="/activity/reminder"
            element={
              <RoutePermissionGuard permission="activity:reminder:query">
                <ReminderPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/activity/task"
            element={
              <RoutePermissionGuard permission="activity:task:query">
                <TaskPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/activity/follow-up"
            element={
              <RoutePermissionGuard permission="activity:follow-up:query">
                <FollowUpPage />
              </RoutePermissionGuard>
            }
          />

          {/* 系统管理 */}
          <Route
            path="/system/dept"
            element={
              <RoutePermissionGuard permission="system:dept:query">
                <DeptPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/system/user"
            element={
              <RoutePermissionGuard permission="system:user:query">
                <UserPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/system/role"
            element={
              <RoutePermissionGuard permission="system:role:query">
                <RolePage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/system/menu"
            element={
              <RoutePermissionGuard permission="system:menu:query">
                <MenuPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/system/login-log"
            element={
              <RoutePermissionGuard permission="system:login-log:query">
                <LoginLogPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/system/currency"
            element={
              <RoutePermissionGuard permission="system:currency:query">
                <CurrencyPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/system/company"
            element={
              <RoutePermissionGuard permission="system:company:query">
                <CompanyProfilePage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/product/category"
            element={
              <RoutePermissionGuard permission="product:category:query">
                <ProductCategoryPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/product/catalog"
            element={
              <RoutePermissionGuard permission="product:product:query">
                <ProductCatalogPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/inquiry"
            element={
              <RoutePermissionGuard permission="inquiry:inquiry:query">
                <InquiryInboxPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/lead"
            element={
              <RoutePermissionGuard permission="lead:lead:query">
                <LeadPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/opportunity"
            element={
              <RoutePermissionGuard permission="opportunity:opportunity:query">
                <OpportunityPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/quotation"
            element={
              <RoutePermissionGuard permission="quotation:quotation:query">
                <QuotationPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/mail"
            element={
              <RoutePermissionGuard permission="mail:account:query">
                <MailPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/order"
            element={
              <RoutePermissionGuard permission="order:order:query">
                <OrderPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/receipt/plan"
            element={
              <RoutePermissionGuard permission="receipt:plan:query">
                <ReceiptPlanPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/receipt"
            element={
              <RoutePermissionGuard permission="receipt:receipt:query">
                <ReceiptPage />
              </RoutePermissionGuard>
            }
          />
          <Route
            path="/statistics"
            element={
              <RoutePermissionGuard permission="statistics:dashboard:query">
                <StatisticsDashboardPage />
              </RoutePermissionGuard>
            }
          />

          {/* Pro / Custom 扩展路由插槽 */}
          {extensionRoutes.map((route) => (
            <Route
              key={route.path}
              path={route.path}
              element={
                route.permission ? (
                  <RoutePermissionGuard permission={route.permission}>
                    {route.element}
                  </RoutePermissionGuard>
                ) : (
                  route.element
                )
              }
            />
          ))}

          <Route path="/" element={<Navigate to="/workspace" replace />} />
          <Route path="*" element={<Navigate to="/workspace" replace />} />
        </Route>
      </Route>
    </Routes>
  );
}

export function App() {
  const resolvedTheme = useThemeStore((s) => s.resolvedTheme);

  useEffect(() => {
    return bindSystemThemeListener();
  }, []);

  return (
    <QueryClientProvider client={queryClient}>
      <TooltipProvider delayDuration={250}>
        <BrowserRouter>
          <AuthNavigationBridge />
          <AppRoutes />
        </BrowserRouter>
        <Toaster
          theme={resolvedTheme}
          position="bottom-right"
          richColors
          closeButton
        />
      </TooltipProvider>
    </QueryClientProvider>
  );
}

export default App;
