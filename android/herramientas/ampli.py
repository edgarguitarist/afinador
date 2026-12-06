# Texturas del tema «Amplificador»: cuero sintético (tolex), tela de rejilla y aluminio cepillado.
#   uso: python ampli.py <carpeta drawable-nodpi>
# Las tres se pintan con la luz arriba a la izquierda, como el resto del aparato. Tolex y rejilla son
# periódicas (se repiten en mosaico sin costuras); el aluminio se estira al tamaño del panel.
import sys
from pathlib import Path
import numpy as np
from PIL import Image

SALIDA = Path(sys.argv[1])
LUZ = np.array([-0.55, -0.65, 0.95])  # hacia la luz: izquierda (-x), arriba (-y), de frente
LUZ /= np.linalg.norm(LUZ)


def ruido_periodico(rng, n, escala):
    """Ruido suave que se repite cada n px: ruido blanco filtrado en frecuencia (gaussiano de ancho ~escala)."""
    f = np.fft.fftfreq(n)
    fx, fy = np.meshgrid(f, f)
    filtro = np.exp(-(fx**2 + fy**2) * (np.pi * escala) ** 2)
    v = np.real(np.fft.ifft2(np.fft.fft2(rng.normal(size=(n, n))) * filtro))
    return v / np.abs(v).max()


def worley(rng, n, celdas, desplaz=None):
    """F1 y F2 de un ruido celular periódico de celdas×celdas puntos; [desplaz] deforma el dominio."""
    paso = n / celdas
    rejilla = np.stack(np.meshgrid(np.arange(celdas), np.arange(celdas), indexing="ij"), -1)
    puntos = (rejilla + rng.random((celdas, celdas, 2))) * paso  # [i, j] = (y, x) del punto de esa celda
    y, x = np.mgrid[0:n, 0:n].astype(float)
    if desplaz is not None:
        x = x + desplaz[0]
        y = y + desplaz[1]
    ci = np.floor(y / paso).astype(int)
    cj = np.floor(x / paso).astype(int)
    dist = []
    for di in (-1, 0, 1):
        for dj in (-1, 0, 1):
            i = ci + di
            j = cj + dj
            p = puntos[i % celdas, j % celdas]
            py = p[..., 0] + np.floor_divide(i, celdas) * n
            px = p[..., 1] + np.floor_divide(j, celdas) * n
            dist.append(np.hypot(px - x, py - y))
    d = np.sort(np.stack(dist), axis=0)
    return d[0] / paso, d[1] / paso


def sombrear(altura, relieve, brillo, dureza):
    """Lambert + un brillo de Blinn con la luz arriba a la izquierda, sobre un mapa de alturas periódico."""
    gx = (np.roll(altura, -1, 1) - np.roll(altura, 1, 1)) / 2 * relieve
    gy = (np.roll(altura, -1, 0) - np.roll(altura, 1, 0)) / 2 * relieve
    nrm = np.stack([-gx, -gy, np.ones_like(altura)], -1)
    nrm /= np.linalg.norm(nrm, axis=-1, keepdims=True)
    difusa = np.clip(nrm @ LUZ, 0, 1)
    medio = LUZ + np.array([0, 0, 1.0])
    medio /= np.linalg.norm(medio)
    especular = np.clip(nrm @ medio, 0, 1) ** dureza * brillo
    return difusa, especular


def guardar(nombre, rgb, calidad):
    img = Image.fromarray((np.clip(rgb, 0, 1) * 255 + 0.5).astype(np.uint8), "RGB")
    ruta = SALIDA / nombre
    img.save(ruta, quality=calidad, method=6)
    print(f"{nombre}: {img.size[0]}x{img.size[1]}, {ruta.stat().st_size / 1024:.1f} KB")


def tolex():
    """Cuero sintético negro: granos de tamaño desigual (dos escalas de celdas, dominio deformado) con surcos finos."""
    rng = np.random.default_rng(11)
    n = 360
    deform = np.stack([ruido_periodico(rng, n, 9) * 5, ruido_periodico(rng, n, 9) * 5])
    f1, f2 = worley(rng, n, 40, deform)
    g1, g2 = worley(rng, n, 17, deform * 1.6)
    # Cada grano es una loma redondeada; los surcos están donde dos celdas se tocan (F2 - F1 pequeño).
    grano = np.clip((f2 - f1) / 0.55, 0, 1) ** 0.6
    grueso = np.clip((g2 - g1) / 0.35, 0, 1) ** 0.8
    altura = grano * 0.75 + grueso * 0.55 + ruido_periodico(rng, n, 1.2) * 0.08 + ruido_periodico(rng, n, 30) * 0.5
    difusa, especular = sombrear(altura, 2.2, 0.22, 9)
    # Vinilo casi negro, con la base algo más clara en las lomas (el desgaste las pule)
    v = 0.035 + 0.085 * difusa + especular + 0.015 * grano
    rgb = np.stack([v * 1.0, v * 0.98, v * 0.95], -1)
    guardar("ampli_tolex.webp", rgb, 82)


def rejilla():
    """Tela de rejilla color trigo: sarga 2/2 de hilos gruesos, urdimbre clara y trama más tostada, con fibra."""
    rng = np.random.default_rng(5)
    hilo = 5                       # px por hilo
    hilos = 28                     # múltiplo de 4 para que la sarga cierre el mosaico
    n = hilo * hilos
    y, x = np.mgrid[0:n, 0:n].astype(float)
    i = (x // hilo).astype(int)    # urdimbre (vertical)
    j = (y // hilo).astype(int)    # trama (horizontal)
    u = (x % hilo + 0.5) / hilo * 2 - 1   # posición dentro del hilo vertical
    w = (y % hilo + 0.5) / hilo * 2 - 1   # posición dentro del hilo horizontal
    arriba = ((i + j) % 4) < 2     # sarga: la urdimbre pasa por encima de dos y por debajo de dos
    # Cerca del cruce siguiente el hilo de arriba se hunde: eso marca las diagonales de la sarga.
    perfil_v = np.sqrt(np.clip(1 - (np.abs(u) * 1.12) ** 2, 0, 1))
    perfil_h = np.sqrt(np.clip(1 - (np.abs(w) * 1.12) ** 2, 0, 1))
    fase_v = (y / hilo + 1 - i) % 4 / 4     # recorrido de la urdimbre por su ciclo de 4 cruces
    fase_h = (x / hilo + 1 - j) % 4 / 4
    ond_v = 0.65 + 0.35 * np.cos((fase_v - 0.25) * 2 * np.pi)
    ond_h = 0.65 + 0.35 * np.cos((fase_h - 0.25) * 2 * np.pi)
    alt_v = perfil_v * ond_v
    alt_h = perfil_h * ond_h
    altura = np.where(arriba, np.maximum(alt_v, alt_h * 0.8), np.maximum(alt_h, alt_v * 0.8))
    vertical = np.where(arriba, alt_v >= alt_h * 0.8, alt_v * 0.8 > alt_h)

    # Fibra: ruido estirado a lo largo de cada hilo; tono propio por hilo
    fibra_v = ruido_periodico(rng, n, 0.8)
    fibra_v = (fibra_v + np.roll(fibra_v, 1, 0) + np.roll(fibra_v, 2, 0) + np.roll(fibra_v, -1, 0)) / 4
    fibra_h = ruido_periodico(rng, n, 0.8)
    fibra_h = (fibra_h + np.roll(fibra_h, 1, 1) + np.roll(fibra_h, 2, 1) + np.roll(fibra_h, -1, 1)) / 4
    tono_i = rng.normal(0, 0.05, hilos)[i]
    tono_j = rng.normal(0, 0.05, hilos)[j]
    claro = np.array([0.88, 0.77, 0.54])
    tostado = np.array([0.62, 0.47, 0.27])
    # Torsión del hilo: dos cabos retorcidos dejan rayitas en diagonal a lo largo de cada hilo
    torsion_v = 1 + 0.14 * np.sin((y * 0.9 + u * hilo * 0.9) * 2 * np.pi / 3.2)
    torsion_h = 1 + 0.14 * np.sin((x * 0.9 + w * hilo * 0.9) * 2 * np.pi / 3.2)
    albedo = np.where(
        vertical[..., None],
        claro * (torsion_v * (1 + tono_i + 0.12 * fibra_v))[..., None],
        tostado * (torsion_h * (1 + tono_j + 0.12 * fibra_h))[..., None],
    )
    difusa, especular = sombrear(altura * 1.7, 1.0, 0.06, 10)
    luz = (0.30 + 0.80 * difusa)[..., None]
    rgb = albedo * luz + especular[..., None] * np.array([1.0, 0.92, 0.75])
    # Entre los hilos se ve el fondo negro del bafle
    hueco = np.clip(altura / 0.12, 0, 1)[..., None] * 0.85 + 0.15
    rgb = rgb * hueco + np.array([0.04, 0.03, 0.02]) * (1 - hueco)
    guardar("ampli_rejilla.webp", rgb, 86)


def cepillado():
    """Aluminio cepillado: rayas horizontales finas y largas, algunas más hondas, y vetas anchas de brillo."""
    rng = np.random.default_rng(3)
    alto, ancho = 400, 1000
    v = rng.normal(size=(alto, ancho + 600))
    # Cepillado: promedio largo en horizontal (rayas), corto en vertical
    k = np.ones(300) / 300
    v = np.apply_along_axis(lambda f: np.convolve(f, k, mode="valid")[:ancho], 1, v)
    v = v / v.std()
    finas = rng.normal(size=(alto, ancho + 60))
    finas = np.apply_along_axis(lambda f: np.convolve(f, np.ones(40) / 40, mode="valid")[:ancho], 1, finas)
    finas = finas / finas.std()
    rayas = 0.028 * v + 0.016 * finas
    # Unas pocas rayas hondas, con principio y fin
    for _ in range(26):
        fila = rng.integers(0, alto)
        x0 = rng.integers(-200, ancho)
        largo = rng.integers(120, 600)
        xs = np.arange(max(0, x0), min(ancho, x0 + largo))
        if len(xs):
            env = np.sin(np.linspace(0, np.pi, len(xs)))
            rayas[fila, xs] += rng.choice([-1, 1]) * 0.05 * env
    # Vetas anchas: el brillo anisótropo cambia despacio a lo ancho
    xx = np.linspace(0, 1, ancho)
    vetas = 0.035 * np.sin(xx * 7.1 + 0.4) + 0.025 * np.sin(xx * 15.3 + 2.0)
    base = 0.74 + rayas + vetas[None, :]
    rgb = np.stack([base * 0.985, base * 0.99, base * 1.0], -1)
    guardar("ampli_aluminio.webp", rgb, 70)


tolex()
rejilla()
cepillado()
