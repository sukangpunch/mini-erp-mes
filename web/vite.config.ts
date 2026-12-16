import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    // 개발 서버가 /api 를 core 로 넘긴다. 브라우저에는 같은 출처로 보여 core 에 CORS 설정이 필요 없다.
    // 서버의 core 를 볼 때는 Bastion 터널(infra/oci/scripts/tunnel.sh)을 열고 CORE_URL=http://localhost:18080 으로 띄운다(SCR-05)
    proxy: {
      '/api': process.env.CORE_URL ?? 'http://localhost:8080',
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
  },
})
