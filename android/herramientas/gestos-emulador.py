# Prueba los gestos de cada tema en el emulador, leyendo el árbol de accesibilidad (uiautomator) antes y después.
#   uso: python gestos.py [tema ...]
import os, re, subprocess, sys, time, xml.etree.ElementTree as ET

ADB = "C:/Users/Edgar/AppData/Local/Android/Sdk/platform-tools/adb.exe"
P = "com.edgarguitarist.afinador"
TEMAS = sys.argv[1:] or ["pedal-pisador", "caja-aluminio", "digital-azul", "amplificador", "lcd", "luces", "estrobo",
                         "casetera", "pedal-crema", "pedal-negro", "pedal-mostaza"]


def adb(*a):
    return subprocess.run([ADB, *a], capture_output=True, text=True, encoding="utf-8", errors="replace").stdout


def nodos():
    for _ in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/v.xml")
        x = adb("exec-out", "cat", "/sdcard/v.xml")
        if x.startswith("<?xml"):
            out = []
            for n in ET.fromstring(x).iter("node"):
                b = list(map(int, re.findall(r"\d+", n.get("bounds"))))
                out.append((n.get("content-desc") or "", n.get("text") or "", b))
            return out
        time.sleep(1)
    return []


def busca(patron, ns=None):
    for d, t, b in (ns or nodos()):
        if re.search(patron, d) or re.search(patron, t):
            return d or t, b
    return None, None


def toca(b):
    adb("shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)); time.sleep(0.9)


def paso(nombre, ok, detalle=""):
    print(f"   {'OK   ' if ok else 'FALLA'} {nombre} {detalle}")
    return ok


fallas = 0
for tema in TEMAS:
    print(tema)
    adb("shell", "am", "start", "-S", "-n", f"{P}/.MainActivity", "--es", "tema", tema, "--es", "instrumento", "guitar"); time.sleep(3)
    ns = nodos()
    if not ns:
        fallas += 1; paso("leer la pantalla", False); continue
    aviso, _ = busca(r"micrófono", ns)
    if aviso: print("   aviso:", aviso)

    # 1. Instrumento: un toque pasa al siguiente.
    antes, b = busca(r"^INSTRUMENTO: ", ns)
    if b: toca(b)
    despues, _ = busca(r"^INSTRUMENTO: ")
    fallas += not paso("toque en instrumento", b is not None and despues != antes, f"{antes} -> {despues}")

    # 2. Afinación: arrastrar la cambia.
    antes, b = busca(r"^AFINACIÓN: ")
    if b:
        cx, cy = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
        ancho = b[2] - b[0]
        if b[3] - b[1] < ancho * 0.6:   # deslizante: de izquierda a derecha
            adb("shell", "input", "swipe", str(b[0] + 30), str(cy), str(b[2] - 30), str(cy), "500")
        else:                            # perilla: de arriba hacia la izquierda, alrededor del eje
            r = int(ancho * 0.36)
            adb("shell", "input", "swipe", str(cx), str(cy - r), str(cx + (r if "5 CUERDAS" in antes else -r)), str(cy - r // 3), "600")
        time.sleep(0.9)
    despues, _ = busca(r"^AFINACIÓN: ")
    fallas += not paso("arrastre en afinación", b is not None and despues != antes, f"{antes} -> {despues}")

    if os.environ.get("RAPIDO") and tema != "pedal-pisador": continue
    # 3. Cuerda: un toque la fija y otro la suelta.
    antes, b = busca(r"^Cuerda \d")
    if b: toca(b)
    fijada, b2 = busca(r"^Cuerda \d.*fijada")
    modo, _ = busca(r"FIJA · ")
    ok = paso("fijar cuerda", fijada is not None, f"{antes} -> {fijada} | modo: {modo}")
    if b2: toca(b2)
    suelta, _ = busca(r"^Cuerda \d.*fijada")
    fallas += not (ok and paso("soltar cuerda", suelta is None))

    # 4. Pausa y vuelta a escuchar.
    PAUSAR = r"Pausar|MICRÓFONO: ESCUCHA"
    REANUDAR = r"Reanudar|MICRÓFONO: PAUSA"
    antes, b = busca(PAUSAR)
    if b: toca(b)
    pausada, b2 = busca(REANUDAR)
    ok = paso("pausar", b is not None and pausada is not None, f"{antes} -> {pausada}")
    if b2: toca(b2)
    otra, _ = busca(PAUSAR)
    fallas += not (ok and paso("reanudar", otra is not None, str(otra)))

    # 5. Calibración: abre el diálogo, sube un hercio y lo vuelve a dejar.
    _, b = busca(r"LA = ?\d|Calibración: LA|^440 Hz$|LA =")
    if b: toca(b)
    ns = nodos()
    titulo, _ = busca(r"^Calibración$", ns)
    _, mas = busca(r"^\+$", ns)
    if mas: toca(mas)
    valor, _ = busca(r"LA = 441 Hz")
    _, menos = busca(r"^−$")
    if menos: toca(menos)
    _, listo = busca(r"^Listo$")
    if listo: toca(listo)
    fallas += not paso("calibración", titulo is not None and valor is not None, f"{valor}")

    # 6. Lista de temas: se abre desde el rótulo y se cierra.
    _, b = busca(r"CAMBIAR TEMA|^TEMA$|Cambiar de tema")
    if b: toca(b)
    time.sleep(1.5)
    lista, _ = busca(r"^TEMAS$")
    _, cerrar = busca(r"^CERRAR$")
    if cerrar: toca(cerrar)
    cerrada, _ = busca(r"^TEMAS$")
    fallas += not paso("lista de temas", lista is not None and cerrada is None)

print("FALLAS:", fallas)
