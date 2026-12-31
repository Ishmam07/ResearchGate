import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import fontScale from './src/font-scale.js';

export default defineConfig({
  plugins: [react()],
  css: { postcss: { plugins: [fontScale()] } },
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': {
        target: process.env.RESEARCHCONNECT_API_ORIGIN || 'http://localhost:8081',
        changeOrigin: true,
        secure: false,
      },
      '/ws': {
        target: process.env.RESEARCHCONNECT_API_ORIGIN || 'http://localhost:8081',
        changeOrigin: true,
        secure: false,
        ws: true,
      },
    },
  },
});
