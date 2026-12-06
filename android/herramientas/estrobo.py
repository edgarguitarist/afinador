# Textura de esmalte martillado (hammertone) gris verdoso, el de los aparatos de taller de los años 60. Es un mosaico
# (se repite sin costura en los dos ejes) y ya viene iluminada desde arriba a la izquierda; el bisel lo pone el tema.
#   uso: python estrobo.py ../app/src/main/res/drawable-nodpi/estrobo_martillado.webp
import sys
import numpy as np
from PIL import Image

N = 256
rng = np.random.default_rng(23)

def ruido(suave):
    """Ruido de [suave] px que se repite en los bordes: se suaviza en frecuencia, así no hay costura."""
    v = rng.normal(size=(N, N))
    f = np.fft.fftfreq(N)
    fx, fy = np.meshgrid(f, f)
    filtro = np.exp(-2 * np.pi ** 2 * suave ** 2 * (fx ** 2 + fy ** 2))
    v = np.real(np.fft.ifft2(np.fft.fft2(v) * filtro))
    return v / np.abs(v).max()

# Los golpes del martillado: la distancia al golpe más cercano (con vecinos envueltos para el mosaico) da conos
# que, suavizados, quedan como hoyuelos redondos con crestas blandas entre ellos.
puntos = rng.uniform(0, N, size=(110, 2))
y, x = np.mgrid[0:N, 0:N].astype(float)
d1 = np.full((N, N), 1e9)
for px, py in puntos:
    for ox in (-N, 0, N):
        for oy in (-N, 0, N):
            d1 = np.minimum(d1, np.hypot(x - px - ox, y - py - oy))

def suavizar(v, suave):
    f = np.fft.fftfreq(N)
    fx, fy = np.meshgrid(f, f)
    return np.real(np.fft.ifft2(np.fft.fft2(v) * np.exp(-2 * np.pi ** 2 * suave ** 2 * (fx ** 2 + fy ** 2))))

h = suavizar(d1 ** 1.5, 3.0) * 0.035 + ruido(2.5) * 0.10 + ruido(0.7) * 0.02
dy = np.gradient(h, axis=0)
dx = np.gradient(h, axis=1)
n = np.stack([-dx, -dy, np.ones_like(h)], axis=-1)
n /= np.linalg.norm(n, axis=-1, keepdims=True)
L = np.array([-0.45, -0.6, 0.66]); L /= np.linalg.norm(L)
difusa = np.clip(n @ L, 0, 1)
H = L + np.array([0, 0, 1.0]); H /= np.linalg.norm(H)
brillo = np.clip(n @ H, 0, 1) ** 30               # esmalte: brillo vivo pero pequeño

base = np.array([0.50, 0.56, 0.55])                # gris verdoso de laboratorio
v = 0.80 + 0.55 * (difusa - difusa.mean())
rgb = base[None, None, :] * v[..., None] + brillo[..., None] * 0.14
rgb *= (1 + ruido(30) * 0.04)[..., None]           # el esmalte no es parejo del todo
rgb += rng.normal(scale=0.006, size=rgb.shape)
Image.fromarray((rgb.clip(0, 1) * 255).astype(np.uint8), "RGB").save(sys.argv[1], quality=92, method=6)
