import path from 'node:path';
import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig, loadEnv } from 'vite';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const apiTarget = env.VITE_API_TARGET || 'http://127.0.0.1:8080';

  return {
    plugins: [react(), tailwindcss()],
    resolve: {
      alias: {
        '@': path.resolve(__dirname, './src'),
      },
    },
    server: {
      port: 5173,
      proxy: {
        '/admin-api': {
          target: apiTarget,
          changeOrigin: true,
        },
      },
    },
    build: {
      rollupOptions: {
        output: {
          manualChunks(id) {
            if (!id.includes('node_modules')) {
              return;
            }
            if (
              id.includes('/react/') ||
              id.includes('/react-dom/') ||
              id.includes('/react-router-dom/') ||
              id.includes('/scheduler/')
            ) {
              return 'react-vendor';
            }
            if (id.includes('/@radix-ui/')) {
              return 'radix-vendor';
            }
            if (
              id.includes('/@tanstack/') ||
              id.includes('/zustand/') ||
              id.includes('/zod/') ||
              id.includes('/react-hook-form/') ||
              id.includes('/@hookform/')
            ) {
              return 'data-vendor';
            }
            if (id.includes('/lucide-react/')) {
              return 'icons-vendor';
            }
          },
        },
      },
    },
  };
});
