package com.edgarguitarist.afinador

import android.Manifest
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.pow

private const val CROMATICO = "chromatic"
private const val RMS_MIN = 0.0025
private const val CLARIDAD_MIN = 0.6

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val barras = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barras, barras)
        super.onCreate(savedInstanceState)
        // Para ver un tema sin micrófono (capturas, emulador):
        //   am start -n <paquete>/com.edgarguitarist.afinador.MainActivity --es tema <id> --es demo afinando
        // demo: reposo | afinando | afinada | pausa.   instrumento: guitar | ukulele | chromatic.
        val demo = intent.getStringExtra("demo")
        val abrirTemas = intent.getBooleanExtra("temas", false) // para capturar la pedalera
        setContent {
            MaterialTheme(darkColorScheme(primary = Ambar, background = Mesa, surface = Panel, onSurface = Hueso)) {
                Pantalla(intent.getStringExtra("tema"), demo, intent.getStringExtra("instrumento"), abrirTemas)
                if (demo == null) AvisoActualizacion()
            }
        }
    }
}

/** La lógica del afinador: escucha, guarda preferencias y le entrega al tema elegido una [Ui] que pintar. */
@Composable
private fun Pantalla(temaPedido: String?, demo: String?, instrumentoPedido: String?, abrirTemas: Boolean) {
    val prefs = LocalContext.current.let { remember { it.getSharedPreferences("afinador", Context.MODE_PRIVATE) } }
    var temaId by remember { mutableStateOf(temaPedido ?: prefs.getString("tema", null) ?: TEMA_DE_FABRICA) }
    var instId by remember { mutableStateOf(instrumentoPedido ?: prefs.getString("instrumento", null) ?: "guitar") }
    var afinId by remember(instId) { mutableStateOf(prefs.getString("afinacion-$instId", null)) }
    var a4 by remember { mutableIntStateOf(prefs.getInt("a4", 440)) }
    var fija by remember(instId, afinId) { mutableStateOf<Int?>(null) }
    var afinadas by remember(instId, afinId) { mutableStateOf(emptySet<Int>()) }
    var activo by remember { mutableStateOf(false) }
    var lectura by remember { mutableStateOf<Lectura?>(null) }
    var aviso by remember { mutableStateOf("") }
    var calibrando by remember { mutableStateOf(false) }
    var eligiendoTema by remember { mutableStateOf(abrirTemas) }

    val instrumento = INSTRUMENTOS.find { it.id == instId }
    val afinacion = instrumento?.run { afinaciones.find { it.id == afinId } ?: afinaciones[0] }
    val seguidor = remember { Seguidor() }

    // El bucle de escucha vive más que una recomposición: lee siempre los valores vigentes.
    val a4Vigente by rememberUpdatedState(a4)
    val cuerdasVigentes by rememberUpdatedState(afinacion?.cuerdas)
    val fijaVigente by rememberUpdatedState(fija)

    LaunchedEffect(instId, afinId) {
        seguidor.reiniciar()
        lectura = null
    }

    val ciclo = LocalLifecycleOwner.current
    LaunchedEffect(activo) {
        seguidor.reiniciar()
        lectura = null
        if (!activo) return@LaunchedEffect
        afinadas = emptySet()
        try {
            // En segundo plano Android corta el micrófono: se suelta al salir y se retoma al volver.
            ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var ultimaValida = 0L
                tonos().collect { tono ->
                    val ahora = SystemClock.elapsedRealtime()
                    val l = if (tono.rms >= RMS_MIN && tono.claridad >= CLARIDAD_MIN) {
                        seguidor.procesar(tono.freq, tono.rms, ahora, a4Vigente, cuerdasVigentes, fijaVigente)
                    } else null
                    if (l != null) {
                        ultimaValida = ahora
                        lectura = l
                        if (l.afinada && l.cuerda != null) afinadas = afinadas + l.cuerda
                    } else if (lectura != null && ahora - ultimaValida > 700) {
                        // Sin señal válida un rato: volver a la espera
                        seguidor.reiniciar()
                        lectura = null
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            aviso = t("No se pudo usar el micrófono: ${e.message}", "Could not use the microphone: ${e.message}")
            activo = false
        }
    }

    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) activo = true
        else aviso = t("Permiso de micrófono denegado. Habilítalo en los ajustes de la aplicación.", "Microphone permission denied. Enable it in the app settings.")
    }

    // Escucha desde que se abre: con el permiso ya dado no aparece ningún diálogo.
    LaunchedEffect(Unit) { if (demo == null) permiso.launch(Manifest.permission.RECORD_AUDIO) }

    LocalView.current.keepScreenOn = activo
    val vibracion = LocalHapticFeedback.current
    LaunchedEffect(lectura?.afinada == true) {
        if (lectura?.afinada == true) vibracion.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // En demo no hay micrófono: una lectura de muestra sobre la segunda cuerda (o un La suelto en LIBRE).
    val cuerdaDemo = afinacion?.cuerdas?.getOrNull(1)
    fun muestra(cents: Double, afinada: Boolean) = Lectura(
        cuerdaDemo?.nota ?: "A2", cents, cents,
        semiAFrecuencia(cuerdaDemo?.semi ?: -24, a4) * 2.0.pow(cents / 1200), if (cuerdaDemo != null) 1 else null, afinada,
    )
    val lecturaUi = when (demo) {
        null -> lectura
        "afinando" -> muestra(-12.0, false)
        "afinada" -> muestra(1.0, true)
        else -> null
    }
    val afinadasUi = if (demo == "afinando" || demo == "afinada") setOf(0) else afinadas

    val ids = INSTRUMENTOS.map { it.id } + CROMATICO
    val afinaciones = instrumento?.afinaciones.orEmpty()
    val cuerdas = afinacion?.cuerdas.orEmpty()
    val ui = Ui(
        lectura = lecturaUi,
        activo = if (demo == null) activo else demo != "pausa",
        modo = if (afinacion == null) t("LIBRE", "FREE") else fija?.let { t("FIJA · ${afinacion.cuerdas[it].nota}", "LOCK · ${afinacion.cuerdas[it].nota}") } ?: "AUTO",
        a4 = a4,
        instrumento = Selector(
            t("INSTRUMENTO", "INSTRUMENT"), INSTRUMENTOS.map { it.nombre.uppercase() } + t("LIBRE", "FREE"), ids.indexOf(instId).coerceAtLeast(0),
        ) {
            instId = ids[it]
            prefs.edit().putString("instrumento", ids[it]).apply()
        },
        afinacion = Selector(
            t("AFINACIÓN", "TUNING"),
            afinaciones.map { it.nombre.substringBefore(" (").uppercase() }.ifEmpty { listOf(t("CUALQUIER NOTA", "ANY NOTE")) },
            afinaciones.indexOf(afinacion).coerceAtLeast(0),
        ) {
            afinaciones.getOrNull(it)?.let { nueva ->
                afinId = nueva.id
                prefs.edit().putString("afinacion-$instId", nueva.id).apply()
            }
        },
        teclas = cuerdas.mapIndexed { i, c ->
            Tecla(c.nota.trimEnd { it.isDigit() }, c.nota, cuerdas.size - i, i in afinadasUi, lecturaUi?.cuerda == i, fija == i)
        },
        aviso = aviso,
        alFijar = { fija = if (fija == it) null else it },
        alPausar = {
            aviso = ""
            if (activo) activo = false else permiso.launch(Manifest.permission.RECORD_AUDIO)
        },
        alCalibrar = { calibrando = true },
        alCambiarTema = { eligiendoTema = true },
    )
    (TEMAS.find { it.id == temaId } ?: TEMAS.first { it.id == TEMA_DE_FABRICA }).contenido(ui)

    if (eligiendoTema) {
        Pedalera(
            actual = temaId,
            alElegir = {
                temaId = it
                prefs.edit().putString("tema", it).apply()
                eligiendoTema = false
            },
            alCerrar = { eligiendoTema = false },
        )
    }

    if (calibrando) {
        fun calibrar(valor: Int) {
            a4 = valor.coerceIn(415, 466)
            prefs.edit().putInt("a4", a4).apply()
        }
        AlertDialog(
            onDismissRequest = { calibrando = false },
            containerColor = Panel,
            title = { Text(t("Calibración", "Calibration"), color = Hueso) },
            text = {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    TextButton({ calibrar(a4 - 1) }) { Text("−", color = Ambar, fontSize = 30.sp) }
                    Text(t("LA = $a4 Hz", "A4 = $a4 Hz"), color = Hueso, fontFamily = Mono, fontSize = 22.sp)
                    TextButton({ calibrar(a4 + 1) }) { Text("+", color = Ambar, fontSize = 30.sp) }
                }
            },
            confirmButton = { TextButton({ calibrando = false }) { Text(t("Listo", "Done"), color = Ambar) } },
        )
    }
}
