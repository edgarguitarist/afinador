import { defineConfig } from 'vite';
import { VitePWA } from 'vite-plugin-pwa';
import basicSsl from '@vitejs/plugin-basic-ssl';

// El modo "lan" (npm run dev:lan) sirve con HTTPS autofirmado y expone el
// servidor en la red local: getUserMedia solo funciona en contextos seguros,
// así que para probar desde el móvil hace falta https.
export default defineConfig(({ mode }) => ({
  base: './',
  // Puerto propio fijo para no chocar con otros proyectos Vite en el 5173
  server: { port: 4173, strictPort: true },
  preview: { port: 4173, strictPort: true },
  plugins: [
    ...(mode === 'lan' ? [basicSsl()] : []),
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['favicon.svg', 'icons/*.png'],
      manifest: {
        name: 'Afinador de Guitarra y Ukelele',
        short_name: 'Afinador',
        description: 'Afinador cromático en tiempo real para guitarra y ukelele',
        lang: 'es',
        display: 'standalone',
        orientation: 'portrait',
        background_color: '#0b1220',
        theme_color: '#0b1220',
        icons: [
          { src: 'icons/icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: 'icons/icon-512.png', sizes: '512x512', type: 'image/png' },
          { src: 'icons/icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' }
        ]
      }
    })
  ]
}));
