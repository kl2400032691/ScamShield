import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Vite config: dev server runs on port 5173 (matches backend CORS allowlist).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    host: true,
  },
});
