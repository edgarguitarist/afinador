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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val Fondo = Color(0xFF0B1220)
internal val Panel = Color(0xFF121A2B)
private val Borde = Color(0xFF263349)
private val Texto = Color(0xFFE2E8F0)
internal val Apagado = Color(0xFF7C8AA5)
private val Azul = Color(0xFF2563EB)
private val Verde = Color(0xFF22C55E)
internal val Ambar = Color(0xFFF5A623)
private val Rojo = Color(0xFFEF4444)

private const val CROMATICO = "chromatic"
private const val RMS_MIN = 0.0025
private const val CLARIDAD_MIN = 0.6

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val barras = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barras, barras)
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(darkColorScheme(primary = Azul, background = Fondo, surface = Panel, onSurface = Texto)) {
                Pantalla()
                AvisoActualizacion()
            }
        }
    }
}

@Composable
private fun Pantalla() {
    val prefs = LocalContext.current.let { remember { it.getSharedPreferences("afinador", Context.MODE_PRIVATE) } }
    var instId by remember { mutableStateOf(prefs.getString("instrumento", null) ?: "guitar") }
    var afinId by remember(instId) { mutableStateOf(prefs.getString("afinacion-$instId", null)) }
    var a4 by remember { mutableIntStateOf(prefs.getInt("a4", 440)) }
    var fija by remember(instId, afinId) { mutableStateOf<Int?>(null) }
    var afinadas by remember(instId, afinId) { mutableStateOf(emptySet<Int>()) }
    var activo by remember { mutableStateOf(false) }
    var lectura by remember { mutableStateOf<Lectura?>(null) }
    var aviso by remember { mutableStateOf("") }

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
            aviso = "No se pudo usar el micrófono: ${e.message}"
            activo = false
        }
    }

    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) activo = true
        else aviso = "Permiso de micrófono denegado. Habilítalo en los ajustes de la aplicación."
    }

    // Escucha desde que se abre: con el permiso ya dado no aparece ningún diálogo.
    LaunchedEffect(Unit) { permiso.launch(Manifest.permission.RECORD_AUDIO) }

    LocalView.current.keepScreenOn = activo
    val vibracion = LocalHapticFeedback.current
    LaunchedEffect(lectura?.afinada == true) {
        if (lectura?.afinada == true) vibracion.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val desvio = lectura?.let { abs(it.cents) }
    val color = when {
        desvio == null -> Color(0xFF475569)
        desvio <= CENTS_AFINADA -> Verde
        desvio <= CENTS_CERCA -> Ambar
        else -> Rojo
    }

    Column(
        Modifier.fillMaxSize().background(Fondo).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Afinador", color = Texto, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            fun calibrar(valor: Int) {
                a4 = valor.coerceIn(415, 466)
                prefs.edit().putInt("a4", a4).apply()
            }
            Pastilla("−", descripcion = "Bajar calibración") { calibrar(a4 - 1) }
            Text("A4 = $a4 Hz", Modifier.padding(horizontal = 10.dp), color = Apagado, fontSize = 14.sp)
            Pastilla("+", descripcion = "Subir calibración") { calibrar(a4 + 1) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((id, nombre) in INSTRUMENTOS.map { it.id to it.nombre } + (CROMATICO to "Cromático")) {
                Pastilla(nombre, Modifier.weight(1f), elegida = id == instId) {
                    instId = id
                    prefs.edit().putString("instrumento", id).apply()
                }
            }
        }

        Box(Modifier.fillMaxWidth()) {
            var abierto by remember { mutableStateOf(false) }
            Pastilla(
                if (afinacion != null) "${afinacion.nombre}  ▾" else "Todas las notas",
                Modifier.fillMaxWidth(), descripcion = "Afinación",
            ) { abierto = instrumento != null }
            DropdownMenu(abierto, { abierto = false }) {
                instrumento?.afinaciones?.forEach {
                    DropdownMenuItem({ Text(it.nombre) }, {
                        afinId = it.id
                        prefs.edit().putString("afinacion-$instId", it.id).apply()
                        abierto = false
                    })
                }
            }
        }

        Aguja(lectura?.aguja ?: 0.0, color)

        Text(
            buildAnnotatedString {
                val nota = lectura?.nota ?: "—"
                append(nota.trimEnd { it.isDigit() })
                withStyle(SpanStyle(fontSize = 30.sp)) { append(nota.takeLastWhile { it.isDigit() }) }
            },
            color = if (lectura == null) Texto else color, fontSize = 76.sp, fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(lectura?.let { "%+d¢".format(it.cents.roundToInt()) } ?: "·", color = Apagado, fontSize = 18.sp)
            Text(lectura?.let { "%.1f Hz".format(it.freq) } ?: "·", color = Apagado, fontSize = 18.sp)
        }
        Text(
            "✓ Afinada", Modifier.alpha(if (lectura?.afinada == true) 1f else 0f),
            color = Verde, fontSize = 18.sp, fontWeight = FontWeight.Bold,
        )

        if (afinacion != null) {
            val total = afinacion.cuerdas.size
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pastilla("AUTO", Modifier.weight(1.3f), elegida = fija == null) { fija = null }
                afinacion.cuerdas.forEachIndexed { i, cuerda ->
                    val hecha = i in afinadas
                    Pastilla(
                        "${total - i}ª\n${cuerda.nota}${if (hecha) " ✓" else ""}", Modifier.weight(1f),
                        elegida = fija == i,
                        borde = if (lectura?.cuerda == i) color else null,
                        colorTexto = if (hecha) Verde else Texto,
                        descripcion = "Cuerda ${total - i}, ${cuerda.nota}${if (hecha) ", afinada" else ""}",
                    ) { fija = if (fija == i) null else i }
                }
            }
        }

        val oida = lectura?.cuerda
        Text(
            when {
                !activo -> "En pausa. Pulsa Iniciar para volver a escuchar"
                lectura == null -> "Toca una cuerda…"
                afinacion == null || oida == null -> "Modo cromático: detecta cualquier nota"
                fija != null -> "Cuerda fijada: ${afinacion.cuerdas.size - oida}ª (${lectura?.nota}). Pulsa AUTO para liberar"
                else -> "Cuerda detectada: ${afinacion.cuerdas.size - oida}ª (${lectura?.nota})"
            },
            color = Apagado, fontSize = 14.sp, textAlign = TextAlign.Center,
        )

        Pastilla(
            if (activo) "⏹ Detener" else "🎤 Iniciar afinador", Modifier.fillMaxWidth(),
            fondo = if (activo) Color(0xFFB91C1C) else Azul, alto = 16,
        ) {
            aviso = ""
            if (activo) activo = false else permiso.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (aviso.isNotEmpty()) Text(aviso, color = Color(0xFFFCA5A5), fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

/** El único botón de la app: pestaña, cuerda, selector y acción principal. */
@Composable
private fun Pastilla(
    texto: String,
    modifier: Modifier = Modifier,
    elegida: Boolean = false,
    fondo: Color = if (elegida) Azul else Panel,
    borde: Color? = null,
    colorTexto: Color = Texto,
    alto: Int = 10,
    descripcion: String? = null,
    alPulsar: () -> Unit,
) {
    val forma = RoundedCornerShape(12.dp)
    Text(
        texto,
        modifier
            .clip(forma).background(fondo)
            .border(if (borde != null) 2.dp else 1.dp, borde ?: Borde, forma)
            .clickable(onClick = alPulsar)
            .then(if (descripcion != null) Modifier.semantics { contentDescription = descripcion } else Modifier)
            .padding(horizontal = 12.dp, vertical = alto.dp),
        color = if (elegida || fondo != Panel) Color.White else colorTexto,
        fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 19.sp,
    )
}

/** Semicírculo de ±50 cents (±55°) con la aguja; mismas proporciones que el SVG de la versión web (220×130). */
@Composable
private fun Aguja(cents: Double, color: Color) {
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(220f / 130f)
            .semantics { contentDescription = "Indicador de afinación" },
    ) {
        val u = size.width / 220f
        val centro = Offset(110 * u, 118 * u)
        fun punto(c: Int, radio: Float): Offset {
            val a = Math.toRadians(c * 1.1)
            return Offset(centro.x + radio * u * sin(a).toFloat(), centro.y - radio * u * cos(a).toFloat())
        }
        for (c in -50..50 step 5) {
            val (largo, ancho, tono) = when {
                c == 0 -> Triple(14f, 2.5f, Texto)
                c % 10 == 0 -> Triple(10f, 2f, Color(0xFF64748B))
                else -> Triple(6f, 1.5f, Color(0xFF334155))
            }
            drawLine(tono, punto(c, 96f), punto(c, 96f - largo), ancho * u, StrokeCap.Round)
        }
        rotate(cents.coerceIn(-50.0, 50.0).toFloat() * 1.1f, centro) {
            drawLine(color, centro, Offset(centro.x, 32 * u), 3.5f * u, StrokeCap.Round)
        }
        drawCircle(Color(0xFFCBD5E1), 6 * u, centro)
    }
}
