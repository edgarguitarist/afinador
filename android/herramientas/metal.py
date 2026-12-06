# Textura de metal torneado: surcos concéntricos finos y reflejos en abanico, con bisel en el borde.
import sys
import numpy as np
from PIL import Image

N = 400
rng = np.random.default_rng(7)
y, x = np.mgrid[0:N, 0:N]
x = (x + 0.5) / N * 2 - 1
y = (y + 0.5) / N * 2 - 1
r = np.hypot(x, y)
t = np.arctan2(y, x)

def ruido_1d(n, suave):
    v = rng.normal(size=n + suave)
    k = np.ones(suave) / suave
    return np.convolve(v, k, mode="valid")[:n]

# Surcos: dependen solo del radio (finos + una ondulación más ancha)
bins = 1400
surcos = ruido_1d(bins, 2) * 0.9 + ruido_1d(bins, 14) * 1.6
surcos /= np.abs(surcos).max()
g = surcos[np.clip((r * (bins - 1)).astype(int), 0, bins - 1)]

# Reflejo anisótropo: dos abanicos claros opuestos (arriba-izquierda y abajo-derecha) y dos oscuros
t0 = np.deg2rad(-135)
h = (np.cos(2 * (t - t0)) * 0.5 + 0.5) ** 1.6
h2 = (np.cos(4 * (t - t0) + 0.6) * 0.5 + 0.5) ** 3  # reflejos secundarios, más débiles

v = 0.3 + 0.62 * h + 0.07 * h2
v += g * (0.035 + 0.075 * h)                 # los surcos brillan más dentro del reflejo
v += rng.normal(scale=0.008, size=v.shape)   # grano
v *= 1 - 0.14 * np.clip(r, 0, 1) ** 4        # leve caída hacia el borde (cúpula)

# Punto central del torno
v = np.where(r < 0.02, v * 0.75, v)

# Bisel del borde: claro hacia la luz (arriba-izquierda), oscuro al lado contrario
luz = (-x * 0.6 - y * 0.8) / np.maximum(r, 1e-6)
bisel = np.clip((r - 0.92) / 0.08, 0, 1)
v = v * (1 - bisel) + (0.5 + 0.45 * luz) * bisel
# Línea oscura que separa el bisel de la cara
v *= 1 - 0.35 * np.exp(-((r - 0.92) / 0.008) ** 2)

v = np.clip(v, 0, 1)
rgb = np.stack([v * 0.975, v * 0.99, v], axis=-1)
alfa = np.clip((1 - r) * N / 2, 0, 1)
img = np.dstack([rgb, alfa])
Image.fromarray((img * 255).astype(np.uint8), "RGBA").save(sys.argv[1], quality=92, method=6)
