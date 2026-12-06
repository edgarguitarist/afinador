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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// Un pedal de piso: caja mostaza, visor ámbar, perillas negras e interruptor cromado.
private val Mesa = Color(0xFF17150F)
private val Mostaza = Color(0xFFE2A61F)
private val Sombra = Color(0xFF7A560A)
private val Tinta = Color(0xFF1C1403)
private val TintaSuave = Color(0xFF4A3505)
private val Negro = Color(0xFF1A1A1A)
private val Hueso = Color(0xFFF6F1E4)
private val AmbarApagado = Color(0xFF4D3600)
private val Rojo = Color(0xFFFF3B30)
private val RojoApagado = Color(0xFF3B0D06)
private val Verde = Color(0xFF2EE05A)
internal val Ambar = Color(0xFFFFB300)
internal val Panel = Negro
internal val Apagado = Color(0xFFB8B2A0)

private val Bungee = FontFamily(Font(R.font.bungee))
private val Mono = FontFamily(Font(R.font.share_tech_mono))
private val Barlow = FontFamily(Font(R.font.barlow_condensed_bold))

private const val CROMATICO = "chromatic"
private const val RMS_MIN = 0.0025
private const val CLARIDAD_MIN = 0.6

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val barras = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barras, barras)
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(darkColorScheme(primary = Ambar, background = Mesa, surface = Panel, onSurface = Hueso)) {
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
    var calibrando by remember { mutableStateOf(false) }
    // Temporal: mientras se elige interruptor, tocar el título pasa al siguiente de los seis candidatos.
    var boton by remember { mutableIntStateOf(prefs.getInt("boton", 1)) }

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

    Column(
        Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(10.dp)
            .clip(RoundedCornerShape(30.dp)).background(Mostaza)
            .border(3.dp, Color(0xFFF4C552), RoundedCornerShape(30.dp))
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Tornillo(35f)
            Text(
                "LA = $a4 Hz",
                Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = "Cambiar la calibración") { calibrando = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                color = TintaSuave, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 2.sp,
            )
            Tornillo(-50f)
        }

        Visor(
            Modifier.weight(1f).fillMaxWidth(), lectura, activo,
            if (afinacion == null) "LIBRE" else fija?.let { "FIJA · ${afinacion.cuerdas[it].nota}" } ?: "AUTO",
        )

        Column(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Probar el siguiente interruptor") {
                boton = boton % 6 + 1
                prefs.edit().putInt("boton", boton).apply()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("AFINADOR", color = Tinta, fontFamily = Bungee, fontSize = 34.sp, lineHeight = 36.sp)
            Text("BOTÓN $boton DE 6 · TOCA PARA CAMBIAR", color = Tinta, fontFamily = Barlow, fontSize = 14.sp, letterSpacing = 2.sp, maxLines = 1)
        }

        Row(Modifier.fillMaxWidth()) {
            val ids = INSTRUMENTOS.map { it.id } + CROMATICO
            Perilla(
                Modifier.weight(1f), "INSTRUMENTO", ids.size, ids.indexOf(instId).coerceAtLeast(0),
                instrumento?.nombre?.uppercase() ?: "LIBRE",
            ) {
                instId = ids[it]
                prefs.edit().putString("instrumento", ids[it]).apply()
            }
            val afinaciones = instrumento?.afinaciones.orEmpty()
            Perilla(
                Modifier.weight(1f), "AFINACIÓN", maxOf(1, afinaciones.size), afinaciones.indexOf(afinacion).coerceAtLeast(0),
                afinacion?.nombre?.substringBefore(" (")?.uppercase() ?: "CUALQUIER NOTA",
            ) {
                afinaciones.getOrNull(it)?.let { nueva ->
                    afinId = nueva.id
                    prefs.edit().putString("afinacion-$instId", nueva.id).apply()
                }
            }
        }

        if (afinacion != null) {
            val total = afinacion.cuerdas.size
            val parpadeo by rememberInfiniteTransition(label = "fijada")
                .animateFloat(1f, 0.15f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "fijada")
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                afinacion.cuerdas.forEachIndexed { i, cuerda ->
                    val hecha = i in afinadas
                    val sonando = lectura?.cuerda == i
                    val forma = RoundedCornerShape(10.dp)
                    Row(
                        Modifier.weight(1f).height(48.dp).clip(forma).background(Negro)
                            .border(2.dp, if (fija == i) Hueso else Negro, forma)
                            .clickable(role = Role.Button) { fija = if (fija == i) null else i }
                            .semantics {
                                contentDescription = "Cuerda ${total - i}, ${cuerda.nota}" +
                                    (if (hecha) ", afinada" else "") + (if (fija == i) ", fijada" else "")
                            },
                        Arrangement.Center, Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(8.dp).alpha(if (fija == i) parpadeo else 1f)
                                .then(if (hecha || sonando || fija == i) Modifier.resplandor(if (hecha) Verde else Ambar, 8.dp) else Modifier)
                                .clip(CircleShape)
                                .background(if (hecha) Verde else if (sonando || fija == i) Ambar else Color(0xFF3A3A3A)),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(cuerda.nota.trimEnd { it.isDigit() }, color = Hueso, fontFamily = Bungee, fontSize = 15.sp)
                    }
                }
            }
        }

        if (afinacion == null) {
            val sonando = lectura?.nota?.trimEnd { it.isDigit() }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                for (nota in listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")) {
                    val luce = nota == sonando
                    Box(
                        Modifier.weight(1f).height(48.dp)
                            .then(if (luce) Modifier.resplandor(Ambar, 8.dp) else Modifier)
                            .clip(RoundedCornerShape(8.dp)).background(if (luce) Ambar else Negro),
                        Alignment.Center,
                    ) { Text(nota, color = if (luce) Tinta else Hueso, fontFamily = Bungee, fontSize = 10.sp, maxLines = 1) }
                }
            }
        }

        Interruptor(boton, activo) {
            aviso = ""
            if (activo) activo = false else permiso.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (aviso.isNotEmpty()) {
            Text(aviso, color = Tinta, fontFamily = Barlow, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }

    if (calibrando) {
        fun calibrar(valor: Int) {
            a4 = valor.coerceIn(415, 466)
            prefs.edit().putInt("a4", a4).apply()
        }
        AlertDialog(
            onDismissRequest = { calibrando = false },
            containerColor = Panel,
            title = { Text("Calibración", color = Hueso) },
            text = {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    TextButton({ calibrar(a4 - 1) }) { Text("−", color = Ambar, fontSize = 30.sp) }
                    Text("LA = $a4 Hz", color = Hueso, fontFamily = Mono, fontSize = 22.sp)
                    TextButton({ calibrar(a4 + 1) }) { Text("+", color = Ambar, fontSize = 30.sp) }
                }
            },
            confirmButton = { TextButton({ calibrando = false }) { Text("Listo", color = Ambar) } },
        )
    }
}

/** El visor ámbar: cuerda y frecuencia, la nota, la fila de LEDs del desvío y qué hacer con la clavija. */
@Composable
private fun Visor(modifier: Modifier, lectura: Lectura?, activo: Boolean, modo: String) {
    val desvio = lectura?.cents
    val afinada = desvio != null && abs(desvio) <= CENTS_AFINADA
    val forma = RoundedCornerShape(12.dp)
    BoxWithConstraints(modifier.clip(forma).background(Color(0xFF120D02)).border(5.dp, Color(0xFF241A04), forma)) {
    // Lo fijo (dos filas de texto, LEDs y márgenes) pide ~112 dp; el resto es para la nota, cuyo renglón
    // mide ~1,32 veces su tamaño (medido en una captura real). En dp, para que la escala de letra del
    // sistema no la saque del cristal.
    val notaSp = with(LocalDensity.current) { ((maxHeight.value - 112) / 1.32f).coerceIn(32f, 110f).dp.toSp() }
    val brillo = with(LocalDensity.current) { 18.dp.toPx() }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(modo, color = Ambar, fontFamily = Mono, fontSize = 14.sp)
            Text(lectura?.let { "%.1f Hz".format(it.freq) } ?: "", color = Ambar, fontFamily = Mono, fontSize = 14.sp)
        }

        Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
            Text("♭", color = if (desvio != null && desvio < -CENTS_AFINADA) Ambar else AmbarApagado, fontSize = 30.sp)
            Text(
                buildAnnotatedString {
                    val nota = lectura?.nota ?: "--"
                    append(nota.trimEnd { it.isDigit() })
                    withStyle(SpanStyle(fontSize = notaSp * 0.42f)) { append(nota.takeLastWhile { it.isDigit() }) }
                },
                Modifier.padding(horizontal = 14.dp),
                color = if (lectura == null) AmbarApagado else if (afinada) Verde else Ambar,
                fontFamily = Mono, fontSize = notaSp, lineHeight = notaSp,
                style = if (lectura == null) TextStyle.Default else TextStyle(shadow = Shadow(if (afinada) Verde else Ambar, Offset.Zero, brillo)),
            )
            Text("♯", color = if (desvio != null && desvio > CENTS_AFINADA) Ambar else AmbarApagado, fontSize = 30.sp)
        }

        // Once LEDs de 10 cents: rojos en los extremos, ámbar cerca y el verde del centro.
        val encendido = lectura?.let { (it.aguja / 10).roundToInt().coerceIn(-5, 5) + 5 }
        Row(
            Modifier.fillMaxWidth().height(28.dp).semantics {
                contentDescription = desvio?.let { "Desvío de ${it.roundToInt()} cents" } ?: "Sin señal"
            },
            Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
        ) {
            for (i in 0..10) {
                val centro = i == 5
                val extremo = i <= 2 || i >= 8
                val luce = i == encendido
                val color = when {
                    luce && centro -> Verde
                    luce && extremo -> Rojo
                    luce -> Ambar
                    centro -> Color(0xFF0F3A16)
                    extremo -> RojoApagado
                    else -> AmbarApagado
                }
                Box(
                    Modifier.weight(if (centro) 1.3f else 1f).height(if (centro) 28.dp else if (luce) 22.dp else 16.dp)
                        .then(if (luce) Modifier.resplandor(color, 14.dp) else Modifier)
                        .background(color)
                        .then(if (centro) Modifier.border(2.dp, Verde) else Modifier),
                )
            }
        }

        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text("−50", color = Ambar, fontFamily = Mono, fontSize = 14.sp)
            Text(
                when {
                    !activo -> "EN PAUSA"
                    desvio == null -> "TOCA UNA CUERDA"
                    afinada -> "AFINADA"
                    desvio < 0 -> "%+d¢ · APRIETA".format(desvio.roundToInt())
                    else -> "%+d¢ · AFLOJA".format(desvio.roundToInt())
                },
                color = if (afinada) Verde else Ambar, fontFamily = Mono, fontSize = 14.sp,
            )
            Text("+50", color = Ambar, fontFamily = Mono, fontSize = 14.sp)
        }
    }
    }
}

/**
 * Selector giratorio: se gira llevando el dedo alrededor (la marca sigue al dedo y encaja en la posición
 * más cercana); un toque pasa a la siguiente.
 */
@Composable
private fun Perilla(
    modifier: Modifier, titulo: String, posiciones: Int, elegida: Int, etiqueta: String, alElegir: (Int) -> Unit,
) {
    val abanico = minOf(240f, 60f * (posiciones - 1))
    fun angulo(i: Int) = if (posiciones < 2) 0f else -abanico / 2 + abanico * i / (posiciones - 1)
    val giro by animateFloatAsState(angulo(elegida), label = "perilla")
    val vigente by rememberUpdatedState(elegida)
    val vibracion = LocalHapticFeedback.current
    val elegir by rememberUpdatedState { i: Int ->
        if (i != elegida) {
            vibracion.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            alElegir(i)
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(titulo, color = Tinta, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 3.sp)
        Canvas(
            Modifier.size(116.dp)
                .semantics { contentDescription = "$titulo: $etiqueta" }
                .clickable(
                    remember { MutableInteractionSource() }, indication = null,
                    onClickLabel = "Siguiente", role = Role.Button,
                ) { elegir((vigente + 1) % posiciones) }
                .pointerInput(posiciones) {
                    detectDragGestures { cambio, _ ->
                        val dx = cambio.position.x - size.width / 2f
                        val dy = cambio.position.y - size.height / 2f
                        val a = Math.toDegrees(atan2(dx, -dy).toDouble()).toFloat()
                        // Muy cerca del eje el ángulo baila, y por debajo del abanico saltaría de punta a punta.
                        if (posiciones < 2 || dx * dx + dy * dy < 14.dp.toPx() * 14.dp.toPx() || abs(a) > abanico / 2 + 30) {
                            return@detectDragGestures
                        }
                        elegir(((a.coerceIn(-abanico / 2, abanico / 2) + abanico / 2) / abanico * (posiciones - 1)).roundToInt())
                    }
                },
        ) {
            val u = size.width / 116f
            for (i in 0 until posiciones) {
                val a = Math.toRadians(angulo(i).toDouble())
                drawCircle(
                    if (i == elegida) Tinta else Color(0xFF9A7212), (if (i == elegida) 4f else 3f) * u,
                    Offset(center.x + 53 * u * sin(a).toFloat(), center.y - 53 * u * cos(a).toFloat()),
                )
            }
            dibujarPerilla(giro, u)
        }
        Text(
            etiqueta,
            Modifier.background(Negro, RoundedCornerShape(3.dp)).padding(horizontal = 10.dp, vertical = 3.dp),
            color = Hueso, fontFamily = Mono, fontSize = 13.sp, maxLines = 1, softWrap = false,
        )
    }
}

/** El interruptor de pie, de metal: arandela, tuerca hexagonal y botón. Pausa o reanuda la escucha. */
@Composable
private fun Interruptor(estilo: Int, activo: Boolean, alPisar: () -> Unit) {
    Canvas(
        Modifier.size(96.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = alPisar)
            .semantics { contentDescription = if (activo) "Pausar la escucha" else "Reanudar la escucha" },
    ) {
        dibujarInterruptor(estilo, activo)
    }
    val parpadeo by rememberInfiniteTransition(label = "escucha")
        .animateFloat(1f, 0.2f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "escucha")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ESCUCHANDO", color = Tinta, fontFamily = Barlow, fontSize = 14.sp, letterSpacing = 3.sp)
        Box(
            Modifier.size(10.dp)
                .then(if (activo) Modifier.resplandor(Color(0xFFFF2A2A).copy(alpha = parpadeo), 10.dp) else Modifier)
                .clip(CircleShape).background(Color(0xFF5A1010))
                .background(if (activo) Color(0xFFFF2A2A).copy(alpha = parpadeo) else Color.Transparent),
        )
    }
}

private fun DrawScope.lobulos(n: Int, radio: Float, hondo: Float, filo: Int) = Path().apply {
    for (k in 0 until 180) {
        val t = Math.toRadians(k * 2.0)
        val r = radio * (1 - hondo * abs(sin(n / 2.0 * t)).pow(filo).toFloat())
        val x = center.x + r * sin(t).toFloat()
        val y = center.y - r * cos(t).toFloat()
        if (k == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/**
 * La perilla: una base redonda y lisa pegada al pedal y, encima, el cuerpo de ocho muescas, que es lo que gira.
 * [u] es la unidad de dibujo: el lienzo mide 116 u de lado.
 */
private fun DrawScope.dibujarPerilla(giro: Float, u: Float) {
    drawCircle(Sombra, 46 * u, center + Offset(0f, 3.5f * u))
    drawCircle(Color(0xFF080808), 46 * u)
    drawCircle(Color(0xFF191919), 44 * u)
    drawCircle(Color.White.copy(alpha = 0.09f), 44 * u, style = Stroke(u))
    val cuerpo = lobulos(8, 38 * u, 0.1f, 4)
    translate(0f, 2.5f * u) { rotate(giro, center) { drawPath(cuerpo, Color.Black.copy(alpha = 0.6f)) } }
    rotate(giro) {
        drawPath(cuerpo, Color(0xFF0B0B0B))
        drawPath(lobulos(8, 35 * u, 0.1f, 4), Color(0xFF262626))
    }
    // El brillo no gira con la perilla: la luz viene de arriba a la izquierda.
    drawCircle(
        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.3f), Color.Transparent), center + Offset(-14 * u, -18 * u), 30 * u),
        32 * u,
    )
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFF4A4A4A), Color(0xFF0E0E0E)), center + Offset(-8 * u, -10 * u), 38 * u),
        26 * u,
    )
    drawCircle(Color.White.copy(alpha = 0.12f), 26 * u, style = Stroke(1.2f * u))
    rotate(giro) {
        drawLine(Hueso, Offset(center.x, center.y - 36.5f * u), Offset(center.x, center.y - 9 * u), 4 * u, StrokeCap.Round)
    }
}

private val CROMO = listOf(0xFFF6F6F4, 0xFF8A8A86, 0xFFEDEDEA, 0xFF74746F, 0xFFDFDFDC, 0xFF8E8E8A).map { Color(it) }
private val LATON = listOf(0xFFF9E7B0, 0xFFA8843C, 0xFFF1D992, 0xFF8E6C2A, 0xFFE6C777, 0xFFA98A45).map { Color(it) }

/** Metal pulido: bandas claras y oscuras atravesando la pieza, con la inclinación dada. */
private fun DrawScope.metal(grados: Double, colores: List<Color> = CROMO): Brush {
    val d = Offset(cos(Math.toRadians(grados)).toFloat(), sin(Math.toRadians(grados)).toFloat()) * (size.minDimension / 2)
    return Brush.linearGradient(
        *listOf(0f, 0.22f, 0.42f, 0.62f, 0.82f, 1f).zip(colores).toTypedArray(), start = center - d, end = center + d,
    )
}

/** Los seis interruptores candidatos. */
private fun DrawScope.dibujarInterruptor(estilo: Int, activo: Boolean) {
    val r = size.minDimension / 2
    val pulido = listOf(Color.White, Color(0xFFDCDCD9), Color(0xFF9B9B97), Color(0xFF6A6A66))
    fun domo(radio: Float, colores: List<Color> = pulido, filo: Float = 0.55f) {
        drawCircle(Brush.radialGradient(colores, center + Offset(-radio * 0.32f, -radio * 0.38f), radio * 1.35f), radio)
        drawCircle(Color.White.copy(alpha = filo), radio, style = Stroke(r * 0.02f))
    }
    fun arandela(colores: List<Color> = CROMO) {
        drawCircle(Color(0xFF3B2A06), r)
        drawCircle(metal(50.0, colores), r * 0.95f)
        drawCircle(Color(0xFF4A4A46), r * 0.95f, style = Stroke(r * 0.03f))
    }
    when (estilo) {
        1, 4 -> { // arandela, tuerca hexagonal y botón: en cromo (1) o en latón (4)
            val m = if (estilo == 1) CROMO else LATON
            arandela(m)
            val tuerca = Path().apply {
                for (k in 0 until 6) {
                    val a = Math.toRadians(60.0 * k + 30)
                    val x = center.x + r * 0.78f * cos(a).toFloat()
                    val y = center.y + r * 0.78f * sin(a).toFloat()
                    if (k == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(tuerca, metal(140.0, m))
            drawPath(tuerca, Color(0xFF3F3F3B), style = Stroke(r * 0.03f))
            drawCircle(Color(0xFF2B2B28), r * 0.56f)
            drawCircle(metal(20.0, m), r * 0.52f)
            if (estilo == 1) domo(r * 0.44f)
            else domo(r * 0.44f, listOf(Color(0xFFFFF6D8), Color(0xFFEBD396), Color(0xFFB58E45), Color(0xFF7A5E24)))
        }
        2 -> { // domo grande y liso
            arandela()
            drawCircle(Color(0xFF2B2B28), r * 0.8f)
            domo(r * 0.74f)
        }
        3 -> { // tapa de goma negra con aro cromado
            arandela()
            drawCircle(Color(0xFF151513), r * 0.8f)
            domo(r * 0.72f, listOf(Color(0xFF5A5A5A), Color(0xFF2A2A2A), Color(0xFF121212), Color(0xFF060606)), 0.12f)
            for (k in 1..3) drawCircle(Color.White.copy(alpha = 0.07f), r * 0.72f * k / 4f, style = Stroke(r * 0.025f))
        }
        5 -> { // aro de luz: rojo encendido mientras escucha
            arandela()
            drawCircle(Color(0xFF1A1210), r * 0.82f)
            if (activo) drawCircle(Color(0xFFFF2A2A).copy(alpha = 0.35f), r * 0.82f)
            drawCircle(if (activo) Color(0xFFFF3B30) else Color(0xFF5A1010), r * 0.73f, style = Stroke(r * 0.09f))
            drawCircle(Color(0xFF2B2B28), r * 0.64f)
            domo(r * 0.6f)
        }
        else -> { // corona moleteada alrededor del botón
            arandela()
            drawCircle(Color(0xFF55554F), r * 0.82f)
            for (k in 0 until 48) rotate(k * 7.5f) {
                drawLine(Color(0xFFEDEDEA), Offset(center.x, center.y - r * 0.81f), Offset(center.x, center.y - r * 0.64f), r * 0.035f)
            }
            drawCircle(Color(0xFF2B2B28), r * 0.62f)
            domo(r * 0.56f)
        }
    }
}

/** Halo de luz alrededor de un LED encendido. */
private fun Modifier.resplandor(color: Color, alcance: Dp) = drawBehind {
    val radio = size.maxDimension / 2 + alcance.toPx()
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = color.alpha * 0.6f), Color.Transparent), center, radio), radio)
}

@Composable
private fun Tornillo(giro: Float) {
    Canvas(Modifier.size(16.dp)) {
        drawCircle(Color(0xFF5B584F))
        drawCircle(Color(0xFF8D8A80), size.minDimension / 2 - 2.dp.toPx())
        rotate(giro) {
            drawLine(Color(0xFF3A382F), Offset(3.dp.toPx(), center.y), Offset(size.width - 3.dp.toPx(), center.y), 2.dp.toPx())
        }
    }
}
