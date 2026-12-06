package com.edgarguitarist.afinador

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** [claridad] 0..1: qué tan periódica es la señal (1 = tono limpio). [rms]: nivel de la ventana. */
class Tono(val freq: Double, val claridad: Double, val rms: Double)

/**
 * Detector de pitch YIN (de Cheveigné & Kawahara, 2002) con interpolación parabólica del mínimo
 * (~1 cent). Trabaja en el dominio del tiempo: no le afectan los armónicos fuertes de las cuerdas.
 */
class Yin(
    private val fs: Int,
    fMin: Double = 29.0, // por debajo del Si grave (B0, 30,9 Hz) de un bajo de 5 cuerdas
    fMax: Double = 1600.0, // por encima del Mi agudo (E5) de violín y charango, con margen
    private val ventana: Int = 2048,
    private val umbral: Float = 0.12f,
) {
    private val tauMin = maxOf(2, (fs / fMax).toInt())
    private val tauMax = ceil(fs / fMin).toInt()
    private val dif = FloatArray(tauMax + 1)
    private val cmnd = FloatArray(tauMax + 1)

    /** Muestras que necesita el buffer de [analizar]. */
    val muestras get() = ventana + tauMax

    fun analizar(buf: FloatArray): Tono {
        require(buf.size >= muestras)
        var sumaCuad = 0.0
        for (i in 0 until ventana) sumaCuad += buf[i] * buf[i]

        // Función de diferencia d(τ)
        for (tau in 1..tauMax) {
            var suma = 0f
            for (i in 0 until ventana) {
                val d = buf[i] - buf[i + tau]
                suma += d * d
            }
            dif[tau] = suma
        }

        // Diferencia media acumulada normalizada d'(τ)
        cmnd[0] = 1f
        var acumulado = 0f
        for (tau in 1..tauMax) {
            acumulado += dif[tau]
            cmnd[tau] = if (acumulado > 0) dif[tau] * tau / acumulado else 1f
        }

        // Primer mínimo local bajo el umbral (evita saltar a la octava); si no hay, el mínimo global.
        var tau = tauMin
        while (tau <= tauMax && cmnd[tau] >= umbral) tau++
        if (tau <= tauMax) {
            while (tau + 1 <= tauMax && cmnd[tau + 1] < cmnd[tau]) tau++
        } else {
            tau = (tauMin..tauMax).minBy { cmnd[it] }
        }

        // Interpolación parabólica alrededor del mínimo → precisión sub-muestra
        var fino = tau.toDouble()
        if (tau > tauMin && tau < tauMax) {
            val s0 = cmnd[tau - 1].toDouble()
            val s1 = cmnd[tau].toDouble()
            val s2 = cmnd[tau + 1].toDouble()
            val den = 2 * (s0 - 2 * s1 + s2)
            if (abs(den) > 1e-12) fino = tau + (s0 - s2) / den
        }
        return Tono(fs / fino, 1.0 - cmnd[tau], sqrt(sumaCuad / ventana))
    }
}

/** Lo que se muestra: [cents] es la desviación real, [aguja] la suavizada. [cuerda] es null en cromático. */
class Lectura(
    val nota: String,
    val cents: Double,
    val aguja: Double,
    val freq: Double,
    val cuerda: Int?,
    val afinada: Boolean,
)

const val CENTS_AFINADA = 5
const val CENTS_CERCA = 15
private const val SALTOS_SEGUIDOS = 4 // ~85 ms

/** Estabiliza las lecturas de YIN (mediana de 5 + suavizado de la aguja) y decide nota objetivo y «afinada». */
class Seguidor {
    private val historial = ArrayDeque<Double>()
    private var objetivo = ""
    private var aguja = 0.0
    private var afinadaDesde: Long? = null
    private val candidatas = ArrayDeque<Double>()
    private var nivel = 0.0

    fun reiniciar() {
        historial.clear()
        candidatas.clear()
        objetivo = ""
        afinadaDesde = null
    }

    private fun mediana() = historial.sorted()[historial.size / 2]

    /**
     * [cuerdas] null = modo cromático; [fija] = cuerda elegida a mano (null = automática).
     * Devuelve null si la lectura se descarta por ser un salto todavía sin confirmar.
     */
    fun procesar(freqCruda: Double, rms: Double, ahoraMs: Long, a4: Int, cuerdas: List<Cuerda>?, fija: Int?): Lectura? {
        if (historial.isNotEmpty() && abs(cents(freqCruda, mediana())) > 80) {
            // Un salto grande es otra cuerda... o YIN enganchando un armónico mientras la nota se apaga.
            // Otra cuerda llega con más nivel que la cola de la anterior y se repite; el error no.
            if (candidatas.isNotEmpty() && abs(cents(freqCruda, candidatas.last())) > 80) candidatas.clear()
            candidatas.addLast(freqCruda)
            if (rms < nivel * 1.2 || candidatas.size < SALTOS_SEGUIDOS) return null
            historial.clear()
        }
        candidatas.clear()
        nivel = rms
        historial.addLast(freqCruda)
        if (historial.size > 5) historial.removeFirst()
        val freq = mediana()

        val cuerda = cuerdas?.let { fija ?: it.indices.minBy { i -> abs(cents(freq, semiAFrecuencia(it[i].semi, a4))) } }
        val elegida = cuerda?.let { cuerdas?.get(it) }
        val semi = elegida?.semi ?: (12 * log2(freq / a4)).roundToInt()
        val desvio = cents(freq, semiAFrecuencia(semi, a4))

        val clave = "$cuerda:$semi"
        if (clave != objetivo) {
            objetivo = clave
            aguja = desvio
            afinadaDesde = null
        } else {
            aguja += (desvio - aguja) * 0.4
        }

        // «Afinada»: dentro de ±5¢ sostenido 600 ms
        afinadaDesde = if (abs(desvio) <= CENTS_AFINADA) afinadaDesde ?: ahoraMs else null
        val afinada = afinadaDesde?.let { ahoraMs - it > 600 } ?: false
        return Lectura(elegida?.nota ?: semiANota(semi), desvio, aguja, freq, cuerda, afinada)
    }
}
