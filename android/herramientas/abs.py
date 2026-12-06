# Textura de plástico ABS gris claro con el granulado fino del molde (como la caja de un instrumento de medida de
# los 80). Mosaico sin costura: el ruido se filtra en frecuencia, que es periódico. Ya viene iluminada desde arriba
# a la izquierda; las sombras grandes, el bisel y el brillo los pone el tema.
#   uso: python abs.py ../app/src/main/res/drawable-nodpi/lcd_abs.webp
import sys
import numpy as np
from PIL import Image

N = 256
rng = np.random.default_rng(23)
f = np.fft.fftfreq(N)
fx, fy = np.meshgrid(f, f)


def ruido(suave):
    v = np.real(np.fft.ifft2(np.fft.fft2(rng.normal(size=(N, N))) * np.exp(-2 * np.pi ** 2 * suave ** 2 * (fx ** 2 + fy ** 2))))
    return v / v.std()


# Relieve: granitos de ~2 px (el granulado del molde) sobre ondulación suave; se ilumina por normales.
h = 0.9 * np.tanh(ruido(0.8) * 0.9) + 0.06 * ruido(2.5)
dy, dx = np.gradient(h)
n = np.stack([-dx * 0.11, -dy * 0.11, np.ones_like(h)], axis=-1)
n /= np.linalg.norm(n, axis=-1, keepdims=True)
L = np.array([-0.45, -0.6, 0.66]); L /= np.linalg.norm(L)
luz = np.clip(n @ L, 0, 1) / L[2]                # 1 en lo plano
v = luz * (1 + 0.012 * ruido(30))                # manchas de tono muy suaves
v += rng.normal(scale=0.008, size=v.shape)
base = np.array([0xC9, 0xC5, 0xB9]) / 255.0      # gris cálido «paloma»
rgb = np.clip(v[..., None] * base, 0, 1)
Image.fromarray((rgb * 255).astype(np.uint8), "RGB").save(sys.argv[1], quality=90, method=6)
print("contraste", float(v.std()))
