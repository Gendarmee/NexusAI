import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Host ports from docker-compose.yml: gateway is published on 8088, Keycloak on 8089.
// Vite itself runs on 3000, so browser calls stay same-origin and are proxied here.
const gateway = 'http://localhost:8088';
const keycloak = 'http://localhost:8089';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    host: true,
    proxy: {
      '/api': { target: gateway, changeOrigin: true },
      '/v1': { target: gateway, changeOrigin: true },
      '/openapi': { target: gateway, changeOrigin: true },
      '/swagger-ui': { target: gateway, changeOrigin: true },
      '/v3/api-docs': { target: gateway, changeOrigin: true },
      '/keycloak': { target: keycloak, changeOrigin: true }
    }
  }
});
