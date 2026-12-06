#!/bin/sh
# Dibuja un tema en la PC, sin emulador, y guarda una captura por estado (540 px de ancho).
#   uso: captura-pc.sh <tema[,tema2...]> <carpeta de salida> [estados] [idioma: es (por defecto) o en]
#   estados: lista demo:instrumento separada por comas. demo: reposo|afinando|afinada|pausa.
#            instrumento: guitar|ukulele|chromatic. Por defecto:
#            afinando:guitar,afinada:ukulele,reposo:chromatic,pausa:guitar
# Las capturas quedan en <carpeta>/<tema>-<demo>-<instrumento>.png.
cd "$(dirname "$0")/.." || exit 1
export JAVA_HOME="${JAVA_HOME:-/c/Program Files/Java/jdk-22}"
salida=$(cygpath -m "$2" 2>/dev/null || echo "$2")
./gradlew testDebugUnitTest --tests '*CapturaTema*' -q --console=plain --rerun-tasks \
    "-Pcaptura.tema=$1" "-Pcaptura.salida=$salida" ${3:+"-Pcaptura.estados=$3"} ${4:+"-Pcaptura.idioma=$4"} 2>&1 | grep -vE '^$|^WARNING|warning:' | tail -30
ls "$2" | grep -c png
