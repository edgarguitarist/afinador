# Textura de aluminio cepillado: vetas horizontales finas y largas, con algún arañazo del cepillo.
# Se repite sin costuras en los dos ejes (ruido filtrado en frecuencia, que es periódico por construcción),
# porque el tema la pinta en mosaico a tamaño de píxel. El reflejo grande lo pone el tema encima: un mosaico
# no puede llevarlo.
#   uso: python aluminio.py <salida.webp>
import sys
import numpy as np
from PIL import Image

W, H = 512, 256
rng = np.random.default_rng(11)
ky = np.fft.fftfreq(H)[:, None]
kx = np.fft.fftfreq(W)[None, :]


def vetas(largo, fino):
    """Ruido anisótropo: [largo] en píxeles a lo largo del cepillado (x), [fino] a lo ancho (y)."""
    filtro = np.exp(-(kx * largo) ** 2 - (ky * fino) ** 2)
    v = np.real(np.fft.ifft2(np.fft.fft2(rng.normal(size=(H, W))) * filtro))
    return v / v.std()


v = 0.62 * vetas(140, 0.9) + 0.32 * vetas(60, 2.5) + 0.25 * vetas(400, 7)

# Arañazos sueltos: líneas un poco más claras u oscuras, muy largas y de un píxel.
for _ in range(26):
    y = rng.integers(H)
    x0, largo = rng.integers(W), rng.integers(W // 3, W)
    xs = (x0 + np.arange(largo)) % W
    perfil = np.sin(np.linspace(0, np.pi, largo)) * rng.choice([-1, 1]) * rng.uniform(0.8, 1.8)
    v[y, xs] += perfil

v = 0.74 + 0.045 * v / np.abs(v).max() * 2.2
v += rng.normal(scale=0.006, size=v.shape)  # grano
v = np.clip(v, 0, 1)
rgb = np.stack([v * 0.955, v * 0.975, v], axis=-1)  # el aluminio tira un poco a frío
Image.fromarray((rgb * 255).astype(np.uint8), "RGB").save(sys.argv[1], quality=90, method=6)
