import { create } from 'zustand';

export type ThemeMode = 'light' | 'dark' | 'system';
export type ResolvedTheme = 'light' | 'dark';

const STORAGE_KEY = 'crm_theme';

function isThemeMode(value: string | null): value is ThemeMode {
  return value === 'light' || value === 'dark' || value === 'system';
}

function readStoredMode(): ThemeMode {
  if (typeof window === 'undefined') {
    return 'system';
  }
  try {
    const stored = window.localStorage.getItem(STORAGE_KEY);
    return isThemeMode(stored) ? stored : 'system';
  } catch {
    return 'system';
  }
}

export function resolveTheme(mode: ThemeMode): ResolvedTheme {
  if (mode === 'light' || mode === 'dark') {
    return mode;
  }
  if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
    return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
  }
  return 'light';
}

export function applyThemeToDom(resolved: ResolvedTheme): void {
  if (typeof document === 'undefined') {
    return;
  }
  const root = document.documentElement;
  root.classList.toggle('dark', resolved === 'dark');
  root.style.colorScheme = resolved;
}

interface ThemeState {
  mode: ThemeMode;
  resolvedTheme: ResolvedTheme;
  setMode: (mode: ThemeMode) => void;
  cycleMode: () => void;
  syncWithSystem: () => void;
}

const initialMode = readStoredMode();
const initialResolved = resolveTheme(initialMode);
applyThemeToDom(initialResolved);

export const useThemeStore = create<ThemeState>((set, get) => ({
  mode: initialMode,
  resolvedTheme: initialResolved,
  setMode: (mode) => {
    try {
      window.localStorage.setItem(STORAGE_KEY, mode);
    } catch {
      // ignore storage quota errors
    }
    const resolvedTheme = resolveTheme(mode);
    applyThemeToDom(resolvedTheme);
    set({ mode, resolvedTheme });
  },
  cycleMode: () => {
    const order: ThemeMode[] = ['light', 'dark', 'system'];
    const current = get().mode;
    const next = order[(order.indexOf(current) + 1) % order.length] ?? 'light';
    get().setMode(next);
  },
  syncWithSystem: () => {
    const mode = get().mode;
    if (mode !== 'system') {
      return;
    }
    const resolvedTheme = resolveTheme('system');
    applyThemeToDom(resolvedTheme);
    set({ resolvedTheme });
  },
}));

let mediaListenerBound = false;

export function bindSystemThemeListener(): () => void {
  if (
    mediaListenerBound ||
    typeof window === 'undefined' ||
    typeof window.matchMedia !== 'function'
  ) {
    return () => {};
  }
  const media = window.matchMedia('(prefers-color-scheme: dark)');
  const onChange = () => {
    useThemeStore.getState().syncWithSystem();
  };
  media.addEventListener('change', onChange);
  mediaListenerBound = true;
  return () => {
    media.removeEventListener('change', onChange);
    mediaListenerBound = false;
  };
}
