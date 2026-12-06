package com.edgarguitarist.afinador

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * No es una prueba: dibuja temas en la PC, sin emulador, y los guarda como PNG (ver herramientas/captura-pc.sh).
 * La pantalla imita al teléfono de referencia: 411 × 914 dp y la letra un 10 % más grande.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-420dpi")
class CapturaTema {
    @get:Rule
    val regla = createComposeRule()

    @Test
    fun capturar() {
        val ids = System.getProperty("captura.tema") ?: return // sin tema pedido no hay nada que dibujar
        val carpeta = System.getProperty("captura.salida") ?: "build/capturas"
        val estados = System.getProperty("captura.estados") ?: "afinando:guitar,afinada:ukulele,reposo:chromatic,pausa:guitar"
        java.util.Locale.setDefault(java.util.Locale(System.getProperty("captura.idioma") ?: "es"))
        RuntimeEnvironment.setFontScale(1.1f)
        // Las luces parpadean sin fin: con el reloj suelto, la captura esperaría a que «terminen» y no acabaría.
        regla.mainClock.autoAdvance = false
        var vista by mutableStateOf(Triple(TEMAS.first(), "reposo", "guitar"))
        regla.setContent {
            val (tema, demo, instrumento) = vista
            key(tema.id, demo, instrumento) { tema.contenido(uiDeMuestra(demo, instrumento)) }
        }
        for (id in ids.split(',')) {
            val tema = TEMAS.first { it.id == id }
            for (estado in estados.split(',')) {
                val (demo, instrumento) = estado.split(':')
                vista = Triple(tema, demo, instrumento)
                regla.mainClock.advanceTimeBy(1500) // deja asentarse agujas y perillas animadas
                regla.onRoot().captureRoboImage(
                    "$carpeta/$id-$demo-$instrumento.png",
                    roborazziOptions = RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(resizeScale = 0.5)),
                )
            }
        }
    }
}
