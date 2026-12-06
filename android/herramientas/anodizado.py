# Textura del tema «Solo luces»: aluminio granallado y anodizado en verde oliva mate. Es un mosaico (se repite sin
# costura en los dos ejes): grano fino del granallado, algún cráter algo más grande y un moteado muy suave del baño
# de anodizado. Sin luz direccional: la luz general y los biseles los pone el tema.
#   uso: python anodizado.py ../app/src/main/res/drawable-nodpi/luces_anodizado.webp
import sys
import numpy as np
from PIL import Image

N = 256
rng = np.random.default_rng(23)


def ruido(suave):
    """Ruido de grano [suave] px que se repite en los bordes: se suaviza en frecuencia, así no hay costura."""
    v = rng.normal(size=(N, N))
    f = np.fft.fftfreq(N)
    fx, fy = np.meshgrid(f, f)
    filtro = np.exp(-2 * np.pi ** 2 * suave ** 2 * (fx ** 2 + fy ** 2))
    v = np.real(np.fft.ifft2(np.fft.fft2(v) * filtro))
    return v / np.abs(v).max()


# Relieve del granallado: grano fino + cráteres; se ilumina por normales con una luz cenital suave, para que el grano
# tenga brillo y sombra (no solo color) sin marcar dirección.
h = ruido(0.6) * 0.8 + ruido(1.4) * 0.6
dy, dx = np.gradient(h * 3.0)
n = np.stack([-dx, -dy, np.ones_like(h)], axis=-1)
n /= np.linalg.norm(n, axis=-1, keepdims=True)
L = np.array([-0.2, -0.35, 0.91]); L /= np.linalg.norm(L)
difusa = np.clip(n @ L, 0, 1)

v = 0.80 + 0.20 * (difusa - difusa.mean()) / difusa.std() * 0.25
v *= 1 + ruido(22) * 0.045            # moteado del baño
v += rng.normal(scale=0.012, size=v.shape)

# Verde oliva militar (FS 34087 aproximado), algo apagado.
base = np.array([0.33, 0.35, 0.22])
rgb = (v[..., None] * base[None, None, :]).clip(0, 1)
Image.fromarray((rgb * 255).astype(np.uint8), "RGB").save(sys.argv[1], quality=92, method=6)
