# Afinador

Afinador cromático en tiempo real para **guitarra** y **ukelele**, sin publicidades y sin dependencias de runtime. Es una **PWA**: funciona en la PC y se instala en el móvil como una app nativa.

## Características

- **Detección de pitch con YIN** (de Cheveigné & Kawahara, 2002) + interpolación parabólica: precisión de ~1 cent, robusto frente a los armónicos de las cuerdas.
- **Señal cruda del micrófono**: se desactivan la cancelación de eco, la supresión de ruido y el control automático de ganancia del navegador, que degradan la afinación.
- **AudioWorklet**: captura en el hilo de audio con latencia mínima (~21 ms por análisis).
- **Selector de micrófono**: elige cualquier entrada de audio de la PC (o del móvil).
- **Afinaciones de guitarra**: Estándar, Drop D, E♭, D estándar, Drop C, DADGAD, Open G, Open D, Open E.
- **Afinaciones de ukelele**: Estándar (sol agudo), Low G, Barítono, afinación en D.
- **Modo cromático**: detecta cualquier nota.
- **Detección automática de cuerda** (o fijar una cuerda tocándola en pantalla).
- **Calibración A4** ajustable (415–466 Hz).
- Marca ✓ las cuerdas que ya quedaron afinadas, vibra al afinar (móvil) y mantiene la pantalla encendida mientras afinás.

## Uso

```bash
pnpm install
pnpm dev        # desarrollo en la PC → http://localhost:4173
pnpm dev:lan    # probar desde el móvil en la red local (HTTPS autofirmado)
pnpm build      # build de producción en dist/
pnpm preview    # servir el build localmente
```

### Probar en el móvil (red local)

1. `pnpm dev:lan`
2. En el móvil, abre `https://<IP-de-tu-PC>:4173` (la IP aparece en la consola de Vite; escribe el `https://` explícito, si no Chrome intenta http y da ERR_EMPTY_RESPONSE).
3. Acepta la advertencia del certificado autofirmado (es tuyo, es seguro).
4. Concede el permiso de micrófono.

> `getUserMedia` solo funciona en contextos seguros (HTTPS o localhost), por eso el modo `dev:lan` usa un certificado autofirmado.

### Instalar como app (PWA)

- **Android (Chrome)**: menú ⋮ → *Agregar a la pantalla principal* / *Instalar app*.
- **iOS (Safari)**: Compartir → *Agregar a inicio*.
- **PC (Chrome/Edge)**: ícono de instalación en la barra de direcciones.

Para instalarla en el móvil de forma permanente conviene publicarla en un hosting con HTTPS real (GitHub Pages, Cloudflare Pages, Netlify…): `npm run build` y subir `dist/`.

## Estructura

```
src/
├── main.ts           # UI y lógica de la app
├── style.css         # Estilos (dark, mobile-first)
├── tunings.ts        # Instrumentos, afinaciones y utilidades de notas
├── audio/engine.ts   # Captura de micrófono (getUserMedia + AudioWorklet)
└── dsp/yin.ts        # Detector de pitch YIN + buffer deslizante
```

## Cómo funciona la detección

1. El `AudioWorklet` captura la señal cruda y envía paquetes de 1024 muestras al hilo principal.
2. Un buffer deslizante conserva las últimas ~3000 muestras; cada 1024 muestras nuevas (~21 ms) se ejecuta YIN sobre la ventana.
3. YIN calcula la función de diferencia normalizada y busca el primer mínimo bajo el umbral (evita errores de octava); la interpolación parabólica afina el resultado a precisión sub-muestra.
4. Un filtro de mediana (5 lecturas) + suavizado exponencial estabilizan la aguja sin quitarle respuesta; lecturas con poca señal o poca claridad se descartan.

## App de Android (`android/`)

La misma lógica portada a Kotlin + Compose, con el patrón de Lince y Clima: captura con `AudioRecord`
(fuente `VOICE_RECOGNITION`, sin supresión de ruido ni ganancia automática) y el mismo YIN.

```bash
cd android
./gradlew testDebugUnitTest assembleRelease   # JDK 17 a 22 y local.properties → sdk.dir
```

El APK queda en `android/app/build/outputs/apk/release/app-release.apk` (~1,6 MB), firmado con la llave de
Lince si están las propiedades `LINCE_*` (o `AFINADOR_*`); si no, con la debug.

Tipografías de la app: Bungee, Share Tech Mono y Barlow Condensed (licencia SIL Open Font), en `android/app/src/main/res/font/`.
