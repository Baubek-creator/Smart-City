import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { VitePWA } from 'vite-plugin-pwa';

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    react(),
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['favicon.svg'],
      manifest: {
        name: 'Smart Almaty',
        short_name: 'Almaty',
        description: 'Municipal services platform for the city of Almaty.',
        theme_color: '#1f5f8b',
        background_color: '#f5f7f9',
        display: 'standalone',
        start_url: '/',
        icons: [{ src: '/favicon.svg', sizes: 'any', type: 'image/svg+xml', purpose: 'any maskable' }],
      },
      workbox: {
        // Never cache API calls — this app is auth-heavy and always needs live data;
        // the PWA shell (static assets) is what benefits from offline caching.
        globPatterns: [
          '**/*.{css,html}',
          'registerSW.js',
          'theme-init.js',
          'assets/index-*.js',
          'assets/jsx-runtime-*.js',
        ],
        navigateFallbackDenylist: [/^\/api\//],
        // Map tiles (OpenStreetMap and Esri, through this server). CacheFirst so the map keeps
        // rendering offline once a given area has been viewed — the tiles are the
        // only part of the map that needs the network.
        runtimeCaching: [
          {
            urlPattern: ({ sameOrigin, url }) => sameOrigin && /^\/assets\/[^/]+\.js$/.test(url.pathname),
            handler: 'CacheFirst',
            options: {
              cacheName: 'route-scripts',
              expiration: { maxEntries: 100, maxAgeSeconds: 30 * 24 * 60 * 60 },
            },
          },
          {
            urlPattern: ({ sameOrigin, url }) => sameOrigin && url.pathname.startsWith('/tiles/'),
            handler: 'CacheFirst',
            options: {
              cacheName: 'map-tiles',
              expiration: { maxEntries: 600, maxAgeSeconds: 60 * 60 * 24 * 30 },
              cacheableResponse: { statuses: [0, 200] },
            },
          },
        ],
      },
    }),
  ],
  server: {
    port: 5173,
    proxy: {
      // Map tiles go through this server, as nginx does in production.
      '/tiles/osm': {
        target: 'https://tile.openstreetmap.org',
        changeOrigin: true,
        rewrite: (path) => path.slice('/tiles/osm'.length),
        headers: { 'User-Agent': 'SmartAlmaty tile proxy (development)' },
      },
      '/tiles/esri': {
        target: 'https://server.arcgisonline.com',
        changeOrigin: true,
        rewrite: (path) => '/ArcGIS/rest/services/World_Imagery/MapServer/tile' + path.slice('/tiles/esri'.length),
        headers: { 'User-Agent': 'SmartAlmaty tile proxy (development)' },
      },
      // Matches docker-compose's NGINX proxy behavior in dev too, so the frontend
      // never needs to know the backend's real host:port.
      '/api': {
        target: process.env.VITE_DEV_API_PROXY_TARGET ?? 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
});
