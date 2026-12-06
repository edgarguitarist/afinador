package com.edgarguitarist.afinador

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * El texto en el idioma del dispositivo: español si está en español; si no, inglés.
 * shortcut: los dos idiomas van escritos en cada sitio; con un tercero, pasarlos a strings.xml.
 */
fun t(es: String, en: String) = if (Locale.getDefault().language == "es") es else en

/** Un selector de varias posiciones (instrumento, afinación). */
class Selector(val titulo: String, val opciones: List<String>, val elegida: Int, val alElegir: (Int) -> Unit) {
    val etiqueta get() = opciones.getOrElse(elegida) { "" }
}

/** Una cuerda de la afinación elegida. [nota] va sin octava ("A"); [completa], con ella ("A2"). [numero]: 6 = la más grave. */
class Tecla(
    val nota: String, val completa: String, val numero: Int,
    val afinada: Boolean, val sonando: Boolean, val fijada: Boolean,
)

/**
 * Todo lo que un tema necesita para dibujarse, y los gestos que devuelve. Los temas no tocan el micrófono
 * ni las preferencias: solo pintan esto y llaman a estas funciones.
 */
class Ui(
    /** Lo que suena ahora; null si no hay señal o está en pausa. */
    val lectura: Lectura?,
    /** Si está escuchando. */
    val activo: Boolean,
    /** "AUTO", "FIJA · A2" o "LIBRE". */
    val modo: String,
    /** Calibración: hercios del La 4. */
    val a4: Int,
    val instrumento: Selector,
    val afinacion: Selector,
    /** De la más grave a la más aguda; vacía en modo LIBRE. */
    val teclas: List<Tecla>,
    /** Error que mostrar (permiso denegado, micrófono ocupado); vacío si no hay. */
    val aviso: String,
    /** Fija una cuerda por su posición en [teclas]; tocar la ya fijada la suelta. */
    val alFijar: (Int) -> Unit,
    /** Pausa o reanuda la escucha. */
    val alPausar: () -> Unit,
    /** Abre el diálogo de calibración. */
    val alCalibrar: () -> Unit,
    /** Abre el selector de temas. */
    val alCambiarTema: () -> Unit,
) {
    /** Desvío en cents (negativo = grave); null sin señal. */
    val desvio get() = lectura?.cents

    val afinada get() = desvio?.let { abs(it) <= CENTS_AFINADA } ?: false

    /** Cuál de once LEDs de 10 cents toca encender (0 = −50, 5 = centro, 10 = +50); null sin señal. */
    val led get() = lectura?.let { (it.aguja / 10).roundToInt().coerceIn(-5, 5) + 5 }

    /** El texto de estado: qué hacer con la clavija o cómo está la escucha. */
    val mensaje: String
        get() {
            val d = desvio
            return when {
                !activo -> t("EN PAUSA", "PAUSED")
                d == null -> t("TOCA UNA CUERDA", "PLAY A STRING")
                afinada -> t("AFINADA", "IN TUNE")
                d < 0 -> t("%+d¢ · APRIETA", "%+d¢ · TUNE UP").format(d.roundToInt())
                else -> t("%+d¢ · AFLOJA", "%+d¢ · TUNE DOWN").format(d.roundToInt())
            }
        }
}
