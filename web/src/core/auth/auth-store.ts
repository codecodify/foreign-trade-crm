import { create } from 'zustand';
import { createJSONStorage, persist } from 'zustand/middleware';

export interface LoginUserInfo {
  id: string;
  deptId: string | null;
  permissions: string[];
  roleCodes: string[];
  passwordChangeRequired: boolean;
}

export interface AuthSessionPayload {
  token: string;
  expireTime: string;
  userInfo: LoginUserInfo;
  passwordChangeRequired: boolean;
  username?: string;
}

interface AuthState {
  token: string | null;
  expireTime: string | null;
  username: string | null;
  userInfo: LoginUserInfo | null;
  setSession: (payload: AuthSessionPayload) => void;
  setPermissions: (permissions: string[]) => void;
  markPasswordChangeRequired: () => void;
  clearSession: () => void;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      token: null,
      expireTime: null,
      username: null,
      userInfo: null,
      setSession: (payload) =>
        set({
          token: payload.token,
          expireTime: payload.expireTime,
          username: payload.username ?? null,
          userInfo: {
            ...payload.userInfo,
            passwordChangeRequired:
              payload.passwordChangeRequired || payload.userInfo.passwordChangeRequired,
          },
        }),
      setPermissions: (permissions) =>
        set((state) =>
          state.userInfo
            ? {
                userInfo: {
                  ...state.userInfo,
                  permissions: [...permissions],
                },
              }
            : state,
        ),
      markPasswordChangeRequired: () =>
        set((state) =>
          state.userInfo
            ? {
                userInfo: {
                  ...state.userInfo,
                  passwordChangeRequired: true,
                },
              }
            : state,
        ),
      clearSession: () =>
        set({
          token: null,
          expireTime: null,
          username: null,
          userInfo: null,
        }),
    }),
    {
      name: 'crm_auth_session',
      storage: createJSONStorage(() => window.localStorage),
    },
  ),
);
