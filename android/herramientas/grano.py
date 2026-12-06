# Grano de pintura metalizada: un mosaico sin costuras de escamas finas (blancas y negras con alfa) para tender
# sobre el esmalte azul. Las escamas brillan más o menos según hacia dónde miran, de ahí el moteado.
import sys
import numpy as np
from PIL import Image

N = 256
rng = np.random.default_rng(11)

def suave(ruido, sigma):
    # Desenfoque gaussiano por FFT: es periódico, así que el mosaico no tiene costuras.
    f = np.fft.fftfreq(N)
    kx, ky = np.meshgrid(f, f)
    return np.real(np.fft.ifft2(np.fft.fft2(ruido) * np.exp(-2 * (np.pi * sigma) ** 2 * (kx ** 2 + ky ** 2))))

fino = suave(rng.normal(size=(N, N)), 0.6)
fino /= np.abs(fino).max()
nubes = suave(rng.normal(size=(N, N)), 3)
nubes /= np.abs(nubes).max()
v = fino * 0.6 + nubes * 0.1
# Destellos sueltos: escamas que miran justo a la luz
destellos = (rng.random((N, N)) > 0.994) * rng.uniform(0.5, 1.0, (N, N))
v = v + destellos

alfa = np.clip(np.abs(v) * 0.5, 0, 0.6)
blanco = (v > 0).astype(np.float32)
img = np.dstack([blanco, blanco, blanco, alfa])
Image.fromarray((img * 255).astype(np.uint8), "RGBA").save(sys.argv[1], quality=60, alpha_quality=40, method=6)
