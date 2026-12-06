import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发时把 /api 代理到后端，避免 CORS；后端地址可用 BACKEND_URL 覆盖
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    host: '0.0.0.0',
    proxy: {
      '/api': {
        target: process.env.BACKEND_URL || 'http://localhost:8090',
        changeOrigin: true
      },
      '/ws': {
        target: process.env.BACKEND_URL || 'http://localhost:8090',
        changeOrigin: true,
        ws: true
      },
      '/uploads': {
        target: process.env.BACKEND_URL || 'http://localhost:8090',
        changeOrigin: true
      }
    }
  },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 1500
  }
})
