import type { ReactNode } from 'react';
import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuthStore } from './auth-store';
import { hasAnyPermission, hasBossPermission, hasPermission } from './permission';

export function RequireAuth() {
  const token = useAuthStore((s) => s.token);
  const userInfo = useAuthStore((s) => s.userInfo);
  const location = useLocation();

  if (!token || !userInfo) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (userInfo.passwordChangeRequired) {
    return <Navigate to="/force-password" replace />;
  }

  return <Outlet />;
}

export function RequireForcePasswordAuth() {
  const token = useAuthStore((s) => s.token);
  const userInfo = useAuthStore((s) => s.userInfo);

  if (!token || !userInfo) {
    return <Navigate to="/login" replace />;
  }

  if (!userInfo.passwordChangeRequired) {
    return <Navigate to="/workspace" replace />;
  }

  return <Outlet />;
}

export function RedirectIfAuthenticated({ children }: { children: ReactNode }) {
  const token = useAuthStore((s) => s.token);
  const userInfo = useAuthStore((s) => s.userInfo);

  if (token && userInfo) {
    if (userInfo.passwordChangeRequired) {
      return <Navigate to="/force-password" replace />;
    }
    return <Navigate to="/workspace" replace />;
  }

  return <>{children}</>;
}

interface PermissionGateProps {
  permission?: string;
  anyOf?: readonly string[];
  requireBoss?: boolean;
  fallback?: ReactNode;
  children: ReactNode;
}

export function PermissionGate({
  permission,
  anyOf,
  requireBoss = false,
  fallback = null,
  children,
}: PermissionGateProps) {
  const userInfo = useAuthStore((s) => s.userInfo);
  const perms = userInfo?.permissions;
  const roles = userInfo?.roleCodes;

  const permAllowed = anyOf
    ? hasAnyPermission(perms, anyOf)
    : hasPermission(perms, permission);

  const allowed = requireBoss
    ? hasBossPermission(roles, perms, permission) && permAllowed
    : permAllowed;

  if (!allowed) {
    return <>{fallback}</>;
  }

  return <>{children}</>;
}
