import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    host: '0.0.0.0',
    port: 8080,
    strictPort: false,
    proxy: {
      '/api': {
        target: process.env.VITE_API_BASE || 'https://localhost:8090',
        changeOrigin: true,
        secure: false,
      },
      '/ws-api': {
        target: process.env.VITE_API_BASE || 'https://localhost:8090',
        changeOrigin: true,
        secure: false,
        ws: true,
      },
      '/ws/voice': {
        target: (process.env.VITE_API_BASE || 'https://localhost:8090').replace('https', 'wss'),
        ws: true,
        changeOrigin: true,
        secure: false,
      },
    }
  },
  define: {
    global: 'globalThis',
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/echarts')) {
            return 'echarts'
          }
        }
      }
    }
  }
})
