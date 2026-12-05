import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    strictPort: true,
    watch: {
      // Playwright writes temporary transform files inside e2e/; watching them
      // makes the dev server crash with EBUSY on Windows.
      ignored: [
        '**/e2e/**',
        '**/test-results/**',
        '**/playwright-report/**',
        '**/.localtmp/**',
        // Playwright's TS loader drops temp dirs next to source files on Windows
        '**/*.tmpdir/**',
        '**/*.tmp',
      ],
    },
  },
})
