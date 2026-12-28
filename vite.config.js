import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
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
