package com.edgarguitarist.afinador

import kotlin.math.log2
import kotlin.math.pow

/** [semi]: semitonos respecto a A4 (A4 = 0). */
class Cuerda(val nota: String, val semi: Int)

/** Cuerdas en el orden del instrumento, de la que queda arriba a la de abajo. */
class Afinacion(val id: String, private val es: String, private val en: String, val cuerdas: List<Cuerda>) {
    val nombre get() = t(es, en)
}

class Instrumento(val id: String, private val es: String, private val en: String, val afinaciones: List<Afinacion>) {
    val nombre get() = t(es, en)
}

private val NOTAS = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

/** "E2" → semitonos desde A4. */
fun notaASemi(nota: String): Int {
    val indice = NOTAS.indexOf(nota.dropLast(1))
    require(indice >= 0 && nota.last().isDigit()) { "Nota inválida: $nota" }
    return indice + (nota.last().digitToInt() + 1) * 12 - 69
}

/** Semitonos desde A4 → nombre de nota, p. ej. -29 → "E2". */
fun semiANota(semi: Int): String {
    val midi = semi + 69
    return NOTAS[Math.floorMod(midi, 12)] + (Math.floorDiv(midi, 12) - 1)
}

fun semiAFrecuencia(semi: Int, a4: Int): Double = a4 * 2.0.pow(semi / 12.0)

fun cents(f1: Double, f2: Double): Double = 1200 * log2(f1 / f2)

private fun afinacion(id: String, es: String, notas: String, en: String = es) =
    Afinacion(id, es, en, notas.split(' ').map { Cuerda(it, notaASemi(it)) })

val INSTRUMENTOS = listOf(
    Instrumento(
        "guitar", "Guitarra", "Guitar",
        listOf(
            afinacion("standard", "Estándar (E A D G B E)", "E2 A2 D3 G3 B3 E4", "Standard"),
            afinacion("drop-d", "Drop D (D A D G B E)", "D2 A2 D3 G3 B3 E4"),
            afinacion("eb-standard", "Medio tono abajo (E♭)", "D#2 G#2 C#3 F#3 A#3 D#4", "Half step down"),
            afinacion("d-standard", "Un tono abajo (D)", "D2 G2 C3 F3 A3 D4", "Whole step down"),
            afinacion("drop-c", "Drop C (C G C F A D)", "C2 G2 C3 F3 A3 D4"),
            afinacion("dadgad", "DADGAD", "D2 A2 D3 G3 A3 D4"),
            afinacion("open-g", "Open G (D G D G B D)", "D2 G2 D3 G3 B3 D4"),
            afinacion("open-d", "Open D (D A D F# A D)", "D2 A2 D3 F#3 A3 D4"),
            afinacion("open-e", "Open E (E B E G# B E)", "E2 B2 E3 G#3 B3 E4"),
        ),
    ),
    Instrumento(
        "bass", "Bajo", "Bass",
        listOf(
            afinacion("standard", "Estándar (E A D G)", "E1 A1 D2 G2", "Standard"),
            afinacion("five", "5 cuerdas (B E A D G)", "B0 E1 A1 D2 G2", "5 strings"),
            afinacion("six", "6 cuerdas (B E A D G C)", "B0 E1 A1 D2 G2 C3", "6 strings"),
            afinacion("drop-d", "Drop D (D A D G)", "D1 A1 D2 G2"),
            afinacion("eb-standard", "Medio tono abajo (E♭)", "D#1 G#1 C#2 F#2", "Half step down"),
        ),
    ),
    Instrumento(
        "ukulele", "Ukelele", "Ukulele",
        listOf(
            afinacion("standard", "Estándar (G C E A, sol agudo)", "G4 C4 E4 A4", "Standard"),
            afinacion("low-g", "Low G (sol grave)", "G3 C4 E4 A4", "Low G"),
            afinacion("baritone", "Barítono (D G B E)", "D3 G3 B3 E4", "Baritone"),
            afinacion("d-tuning", "Afinación en D (A D F# B)", "A4 D4 F#4 B4", "D tuning"),
        ),
    ),
    Instrumento("violin", "Violín", "Violin", listOf(afinacion("standard", "Estándar (G D A E)", "G3 D4 A4 E5", "Standard"))),
    Instrumento("viola", "Viola", "Viola", listOf(afinacion("standard", "Estándar (C G D A)", "C3 G3 D4 A4", "Standard"))),
    Instrumento("cello", "Chelo", "Cello", listOf(afinacion("standard", "Estándar (C G D A)", "C2 G2 D3 A3", "Standard"))),
    Instrumento("mandolin", "Mandolina", "Mandolin", listOf(afinacion("standard", "Estándar (G D A E)", "G3 D4 A4 E5", "Standard"))),
    Instrumento(
        "banjo", "Banjo", "Banjo",
        listOf(
            afinacion("open-g", "Open G (G D G B D)", "G4 D3 G3 B3 D4"),
            afinacion("double-c", "Doble C (G C G C D)", "G4 C3 G3 C4 D4", "Double C"),
            afinacion("tenor", "Tenor (C G D A)", "C3 G3 D4 A4"),
        ),
    ),
    Instrumento("charango", "Charango", "Charango", listOf(afinacion("standard", "Estándar (G C E A E)", "G4 C5 E4 A4 E5", "Standard"))),
)
