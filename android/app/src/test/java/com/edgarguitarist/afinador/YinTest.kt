package com.edgarguitarist.afinador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class YinTest {
    private val fs = 48000

    /** Cuerda sintética: fundamental débil y armónicos fuertes, que es lo que confunde a un detector. */
    private fun cuerda(f: Double, n: Int) = FloatArray(n) { i ->
        val t = 2 * PI * f * i / fs
        (0.1 * sin(t) + 0.2 * sin(2 * t) + 0.1 * sin(3 * t)).toFloat()
    }

    @Test
    fun `detecta cada cuerda con menos de 2 cents de error`() {
        val yin = Yin(fs)
        for (f in listOf(30.87, 41.2, 65.41, 82.41, 110.0, 146.83, 196.0, 246.94, 329.63, 440.0, 493.88, 659.26)) {
            val tono = yin.analizar(cuerda(f, yin.muestras))
            assertTrue("$f Hz → ${tono.freq}", abs(cents(tono.freq, f)) < 2)
            assertTrue("claridad ${tono.claridad}", tono.claridad > 0.9)
        }
    }

    @Test
    fun `las versiones se comparan numero a numero`() {
        assertTrue(Actualizador.comparar("0.1.10", "0.1.9") > 0)
        assertTrue(Actualizador.comparar("0.2", "0.1.9") > 0)
        assertEquals(0, Actualizador.comparar("0.1.0", "0.1"))
        assertTrue(Actualizador.comparar("0.1.0", "0.1.1") < 0)
    }

    @Test
    fun `notas y semitonos`() {
        assertEquals(-29, notaASemi("E2"))
        assertEquals("E2", semiANota(-29))
        assertEquals("D#2", semiANota(notaASemi("D#2")))
        assertEquals(440.0, semiAFrecuencia(0, 440), 1e-9)
    }

    private val estandar = INSTRUMENTOS[0].afinaciones[0].cuerdas

    @Test
    fun `elige la cuerda mas cercana y la da por afinada tras 600 ms`() {
        val s = Seguidor()
        val primera = s.procesar(110.2, 0.1, 1000, 440, estandar, null)!!
        assertEquals(1, primera.cuerda)
        assertEquals("A2", primera.nota)
        assertFalse(primera.afinada)
        assertTrue(s.procesar(110.2, 0.1, 1700, 440, estandar, null)!!.afinada)
        // Cuerda fijada a mano: mide contra esa aunque quede lejos.
        val fija = s.procesar(110.2, 0.1, 1800, 440, estandar, 0)!!
        assertEquals(0, fija.cuerda)
        assertFalse(fija.afinada)
        // Cromático: la nota más cercana.
        assertEquals("A2", s.procesar(110.2, 0.1, 1900, 440, null, null)!!.nota)
    }

    @Test
    fun `al apagarse la nota no salta a otra cuerda pero una cuerda nueva si entra`() {
        val s = Seguidor()
        var t = 0L
        fun oye(f: Double, rms: Double) = s.procesar(f, rms, t.also { t += 21 }, 440, estandar, null)
        repeat(5) { assertEquals(1, oye(110.0, 0.05)!!.cuerda) }
        // La cola: cada vez más floja y YIN enganchado en armónicos (octava, quinta), aunque se repitan.
        repeat(10) { assertNull(oye(220.0, 0.01)) }
        repeat(10) { assertNull(oye(330.0, 0.008)) }
        assertEquals(1, oye(110.0, 0.007)!!.cuerda)
        // Otra cuerda pulsada: más nivel y lecturas que coinciden → entra en 4 lecturas (~85 ms).
        repeat(3) { assertNull(oye(329.63, 0.05)) }
        assertEquals(5, oye(329.63, 0.05)!!.cuerda)
    }
}
