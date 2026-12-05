import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it } from 'vitest';
import { useAuthStore } from '@/core/auth/auth-store';
import { RequireAuth, RequireForcePasswordAuth } from '@/core/auth/guards';

function renderGuardedRoutes(initialEntry: string) {
  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <Routes>
        <Route path="/login" element={<div>LOGIN_PAGE</div>} />
        <Route element={<RequireForcePasswordAuth />}>
          <Route path="/force-password" element={<div>FORCE_PASSWORD_PAGE</div>} />
        </Route>
        <Route element={<RequireAuth />}>
          <Route path="/workspace" element={<div>WORKSPACE_SHELL</div>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
}

describe('auth route guards', () => {
  beforeEach(() => {
    window.localStorage.clear();
    useAuthStore.getState().clearSession();
  });

  it('redirects unauthenticated users from /workspace to /login', () => {
    renderGuardedRoutes('/workspace');
    expect(screen.getByText('LOGIN_PAGE')).toBeInTheDocument();
    expect(screen.queryByText('WORKSPACE_SHELL')).not.toBeInTheDocument();
  });

  it('locks passwordChangeRequired=true users inside /force-password and never renders workspace shell', () => {
    useAuthStore.getState().setSession({
      token: 'tok-force',
      expireTime: '2026-12-31T00:00:00Z',
      passwordChangeRequired: true,
      userInfo: {
        id: '1',
        deptId: '100',
        permissions: ['system:user:query'],
        roleCodes: ['BOSS'],
        passwordChangeRequired: true,
      },
    });

    renderGuardedRoutes('/workspace');
    expect(screen.getByText('FORCE_PASSWORD_PAGE')).toBeInTheDocument();
    expect(screen.queryByText('WORKSPACE_SHELL')).not.toBeInTheDocument();
  });

  it('allows normal authenticated users into /workspace', () => {
    useAuthStore.getState().setSession({
      token: 'tok-ok',
      expireTime: '2026-12-31T00:00:00Z',
      passwordChangeRequired: false,
      userInfo: {
        id: '2',
        deptId: '100',
        permissions: [],
        roleCodes: ['SALES'],
        passwordChangeRequired: false,
      },
    });

    renderGuardedRoutes('/workspace');
    expect(screen.getByText('WORKSPACE_SHELL')).toBeInTheDocument();
  });
});
