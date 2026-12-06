# Textura de goma del pisador: estrías horizontales redondeadas con grano mate. Es un mosaico (se repite sin costura
# en los dos ejes) y ya viene iluminada desde arriba: la luz general y el bisel los pone el tema.
#   uso: python goma.py ../app/src/main/res/drawable-nodpi/goma_pisador.webp
import sys
import numpy as np
from PIL import Image

N = 256
ESTRIAS = 8                      # periodo de 32 px
rng = np.random.default_rng(11)
y, x = np.mgrid[0:N, 0:N].astype(float)

def ruido(suave):
    """Ruido de grano [suave] px que se repite en los bordes: se suaviza en frecuencia, así no hay costura."""
    v = rng.normal(size=(N, N))
    f = np.fft.fftfreq(N)
    fx, fy = np.meshgrid(f, f)
    filtro = np.exp(-2 * np.pi ** 2 * suave ** 2 * (fx ** 2 + fy ** 2))
    v = np.real(np.fft.ifft2(np.fft.fft2(v) * filtro))
    return v / np.abs(v).max()

# Perfil de cada estría: lomo redondeado (seno recortado) y surco plano entre una y otra.
fase = (y / N * ESTRIAS) % 1.0
lomo = np.clip(np.sin(fase * np.pi / 0.74), 0, None) * (fase < 0.74)
altura = lomo ** 0.6
# Iluminación por normales: el lomo mide ~5 px de alto y la luz baja de arriba y un poco de frente.
grano = ruido(0.7) * 0.6 + ruido(1.6) * 0.4
h = altura * 5.0 + grano * 0.35              # el grano también es relieve, no solo color
dy = np.gradient(h, axis=0)
dx = np.gradient(h, axis=1)
n = np.stack([-dx, -dy, np.ones_like(h)], axis=-1)
n /= np.linalg.norm(n, axis=-1, keepdims=True)
L = np.array([-0.25, -0.75, 0.62]); L /= np.linalg.norm(L)
difusa = np.clip(n @ L, 0, 1)
H = L + np.array([0, 0, 1.0]); H /= np.linalg.norm(H)
brillo = np.clip(n @ H, 0, 1) ** 18          # goma: brillo ancho y apagado

v = 0.045 + 0.13 * difusa + 0.06 * brillo
v *= np.where(lomo > 0, 1.0, 0.7)            # fondo del surco: le llega menos luz
v *= 1 + ruido(18) * 0.10                    # manchas de uso, muy suaves
v += rng.normal(scale=0.005, size=v.shape)
v += (lomo == 0) * np.clip(ruido(4), 0, None) * 0.025   # polvo claro en los surcos
v = np.clip(v, 0, 1)
rgb = np.stack([v * 0.98, v * 0.98, v * 1.02], axis=-1).clip(0, 1)
Image.fromarray((rgb * 255).astype(np.uint8), "RGB").save(sys.argv[1], quality=94, method=6)
