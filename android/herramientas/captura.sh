#!/bin/sh
# Abre la app en modo demo en el emulador y guarda una captura reducida (540x1200).
# Varias ramas comparten el emulador: un candado evita que se pisen la pantalla.
#   uso: captura.sh <sufijo> <tema> <demo> <salida.png> [instrumento]
#   sufijo: el de -PidSufijo ("" para la app normal). demo: reposo|afinando|afinada|pausa.
#   instrumento: guitar|ukulele|chromatic (por defecto, guitar).
ADB="$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
PKG="com.edgarguitarist.afinador$1"
CANDADO="$LOCALAPPDATA/Temp/afinador-captura.candado"
i=0
until mkdir "$CANDADO" 2>/dev/null; do
    sleep 1; i=$((i + 1))
    # Un candado de más de 40 s es de alguien que murió sin soltarlo.
    if [ $i -gt 40 ]; then rmdir "$CANDADO" 2>/dev/null; i=0; fi
done
trap 'rmdir "$CANDADO" 2>/dev/null' EXIT
# El emulador puede haberse reiniciado: esperar a que vuelva a estar listo (hasta 3 minutos).
j=0
until [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '')" = 1 ]; do
    sleep 3; j=$((j + 1)); [ $j -gt 60 ] && { echo "el emulador no responde" >&2; exit 1; }
done
if ! "$ADB" shell pm path "$PKG" >/dev/null 2>&1; then echo "la app $PKG no está instalada: instálala con adb install -r" >&2; exit 1; fi
"$ADB" shell am start -S -n "$PKG/com.edgarguitarist.afinador.MainActivity" --es tema "$2" --es demo "$3" --es instrumento "${5:-guitar}" >/dev/null || exit 1
sleep 3
"$ADB" exec-out screencap -p > "$4.cruda" || exit 1
python -c "import sys; from PIL import Image; Image.open(sys.argv[1]).convert('RGB').resize((540, 1200)).save(sys.argv[2])" "$4.cruda" "$4" && rm -f "$4.cruda"
