package com.edgarguitarist.afinador

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Una casetera de bolsillo de los 80: plástico negro, frente brillante con serigrafía blanca y teclas cromadas arriba.
private val Carcasa = Color(0xFF2B2B2F)
private val Frente = Color(0xFF0C0C0E)
private val Serigrafia = Color(0xFFECEAE4)
private val SerigrafiaTenue = Color(0xFF9A9994)
private val Azul = Color(0xFF5468D4)
private val Aguja = Color(0xFFFF5A2A)
private val RojoLed = Color(0xFFFF2E1C)
private val Papel = Color(0xFFECE4CF)
private val TintaPapel = Color(0xFF1F1B16)
private val Boli = Color(0xFF27357A)

/**
 * Una casetera con radio: el dial de la radio es el medidor (la aguja naranja marca el desvío en cents), las flechas
 * dicen hacia dónde girar la clavija, la nota va escrita en la etiqueta del casete (que gira mientras escucha) y en la
 * matriz de puntos rojos. Arriba, como en la tapa del aparato, los selectores deslizantes y una tecla por cuerda.
 */
@Composable
fun TemaCasetera(ui: Ui) {
    val grano = pincelAbs()
    val texto = rememberTextMeasurer()
    Column(
        Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(10.dp)
            .drawBehind { carcasa(grano, 16.dp.toPx()) },
    ) {
        // La tapa de arriba: mandos deslizantes y teclas.
        Column(
            Modifier.fillMaxWidth().drawBehind { tapa() }.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
                Deslizante(Modifier.weight(3f), ui.instrumento)
                Deslizante(Modifier.weight(4f), ui.afinacion)
                Deslizante(
                    Modifier.weight(2.2f),
                    Selector(t("MICRÓFONO", "MICROPHONE"), listOf(t("PAUSA", "PAUSE"), t("ESCUCHA", "LISTEN")), if (ui.activo) 1 else 0) { ui.alPausar() },
                )
            }
            // La fila de teclas ocupa siempre su sitio: en LIBRE queda vacía, para que nada se recoloque.
            BoxWithConstraints(Modifier.fillMaxWidth().height(54.dp)) {
                val ancho = (maxWidth - 8.dp * 5) / 6
                val luz = parpadeo(450)
                Row(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    ui.teclas.forEachIndexed { i, tecla -> TeclaCromada(Modifier.width(ancho), tecla, luz) { ui.alFijar(i) } }
                }
            }
        }

        // El frente brillante: dial, flechas y la ventana del casete.
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).padding(top = 10.dp)
                .drawBehind { frente(10.dp.toPx()) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    val late = if (ui.activo) parpadeo(700, 0.3f) else 0f
                    Canvas(Modifier.size(9.dp)) { led(center, size.minDimension / 2, RojoLed, late) }
                    Text(ui.modo, color = Serigrafia, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.sp, maxLines = 1)
                }
                Text(
                    t("LA = ${ui.a4} Hz", "A4 = ${ui.a4} Hz"),
                    Modifier.clip(RoundedCornerShape(50))
                        .clickable(onClickLabel = t("Cambiar la calibración", "Change the calibration"), role = Role.Button, onClick = ui.alCalibrar)
                        .border(1.dp, SerigrafiaTenue.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    color = Serigrafia, fontFamily = Mono, fontSize = 12.sp, maxLines = 1, softWrap = false,
                )
            }
            Dial(Modifier.fillMaxWidth().height(70.dp), ui, texto)
            Flechas(ui)
            Ventana(Modifier.weight(1f).fillMaxWidth(), ui, texto)
        }

        // La franja de la marca: toca para cambiar de tema.
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = t("Cambiar de tema", "Change theme"), role = Role.Button, onClick = ui.alCambiarTema)
                .padding(top = 6.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("CROMÁTICO", "CHROMATIC"), Modifier.padding(bottom = 3.dp), color = Azul, fontFamily = Barlow, fontSize = 17.sp, letterSpacing = 1.sp)
                Text(t("AFINADOR", "TUNER"), color = Serigrafia, fontFamily = Bungee, fontSize = 28.sp, lineHeight = 30.sp)
            }
            PistaTemas(SerigrafiaTenue)
        }
    }
}

/** El cuerpo de plástico negro granulado, con su sombra sobre la mesa y el canto con luz arriba a la izquierda. */
private fun DrawScope.carcasa(grano: ShaderBrush, radio: Float) {
    val r = CornerRadius(radio)
    for (k in 1..5) drawRoundRect(Color.Black.copy(alpha = 0.10f), Offset(k * 1.2f, k * 2.4f), size, r)
    drawRoundRect(Carcasa, cornerRadius = r)
    drawRoundRect(grano, cornerRadius = r, blendMode = BlendMode.Multiply)
    drawRoundRect(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.30f)), Offset.Zero, Offset(size.width * 0.7f, size.height)),
        cornerRadius = r,
    )
    val canto = 3.dp.toPx()
    drawRoundRect(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent, Color.Black.copy(alpha = 0.6f)), Offset.Zero, Offset(size.width, size.height)),
        Offset(canto / 2, canto / 2), Size(size.width - canto, size.height - canto), CornerRadius(radio - canto / 2), style = Stroke(canto),
    )
    drawRoundRect(Color.Black, cornerRadius = r, style = Stroke(1.dp.toPx()))
}

/** La tapa: recibe más luz que el frente y termina en la arista donde dobla el plástico. */
private fun DrawScope.tapa() {
    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.03f), Color.White.copy(alpha = 0.10f))))
    drawLine(Color.White.copy(alpha = 0.30f), Offset(3.dp.toPx(), size.height - 1.dp.toPx()), Offset(size.width - 3.dp.toPx(), size.height - 1.dp.toPx()), 1.dp.toPx())
    drawLine(Color.Black.copy(alpha = 0.8f), Offset(3.dp.toPx(), size.height), Offset(size.width - 3.dp.toPx(), size.height), 1.5f.dp.toPx())
}

/** La placa brillante del frente: negro pulido, hundida un pelo, con el reflejo de una ventana cruzándola. */
private fun DrawScope.frente(radio: Float) {
    val r = CornerRadius(radio)
    drawRoundRect(Brush.verticalGradient(listOf(Color.Black, Color.White.copy(alpha = 0.22f))), Offset(-1.dp.toPx(), -1.dp.toPx()), Size(size.width + 2.dp.toPx(), size.height + 2.dp.toPx()), CornerRadius(radio + 1.dp.toPx()))
    drawRoundRect(Frente, cornerRadius = r)
    clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, r)) }) {
        val reflejo = Path().apply {
            moveTo(size.width * 0.30f, 0f); lineTo(size.width * 0.72f, 0f)
            lineTo(size.width * 0.22f, size.height); lineTo(-size.width * 0.20f, size.height); close()
        }
        drawPath(reflejo, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.075f), Color.White.copy(alpha = 0.015f))))
    }
}

/** LED redondo; [encendido] de 0 a 1. */
private fun DrawScope.led(c: Offset, r: Float, color: Color, encendido: Float) {
    if (encendido > 0) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f * encendido), Color.Transparent), c, r * 3f), r * 3f, c)
    drawCircle(Color.Black, r * 1.2f, c)
    val base = androidx.compose.ui.graphics.lerp(Color(0xFF3A0D08), color, encendido)
    drawCircle(Brush.radialGradient(listOf(androidx.compose.ui.graphics.lerp(base, Color.White, 0.2f + 0.4f * encendido), base), c + Offset(-r * 0.3f, -r * 0.3f), r * 1.2f), r, c)
}

/** Escribe [s] de [alto] con el centro vertical en [p]; centrado o arrancando en p.x. Medidas en píxeles, sin escala de letra. */
private fun DrawScope.rotulo(
    texto: TextMeasurer, s: String, p: Offset, alto: Float, color: Color,
    fuente: FontFamily = Barlow, centrado: Boolean = true, anchoMax: Float = Float.MAX_VALUE,
): Float {
    fun medir(a: Float) = texto.measure(s, TextStyle(color = color, fontFamily = fuente, fontSize = a.toSp(), letterSpacing = if (fuente == Barlow) (a * 0.08f).toSp() else 0.sp), softWrap = false, maxLines = 1)
    var medida = medir(alto)
    if (medida.size.width > anchoMax) medida = medir(alto * anchoMax / medida.size.width)
    drawText(medida, topLeft = Offset(if (centrado) p.x - medida.size.width / 2f else p.x, p.y - medida.size.height / 2f))
    return medida.size.width.toFloat()
}

/**
 * El dial de la radio hace de medidor: arriba los cents de −50 a +50, abajo la regla con la zona afinada en verde, y la
 * aguja naranja que se desliza. A la izquierda, como los rótulos de banda, «CENTS» y los hercios que suenan.
 */
@Composable
private fun Dial(modifier: Modifier, ui: Ui, texto: TextMeasurer) {
    val destino = ui.lectura?.aguja?.toFloat()?.coerceIn(-50f, 50f)
    val aguja by animateFloatAsState(destino ?: -50f, label = "aguja del dial")
    val hz = ui.lectura?.let { "%.1f Hz".format(it.freq) } ?: "– Hz"
    Canvas(modifier.semantics { contentDescription = ui.desvio?.let { t("Desvío de ${it.roundToInt()} cents", "${it.roundToInt()} cents off") } ?: t("Sin señal", "No signal") }) {
        val u = size.height / 60f
        drawLine(Serigrafia, Offset(0f, u), Offset(size.width, u), 1.3f * u)
        val x0 = size.width * 0.36f
        val x1 = size.width - 14 * u
        fun x(c: Float) = x0 + (x1 - x0) * (c + 50) / 100
        val y1 = 19 * u
        val y2 = 43 * u
        for ((y, s, color) in listOf(Triple(y1, "CENTS", Serigrafia), Triple(y2, hz, if (destino != null) Aguja else SerigrafiaTenue))) {
            val fin = 2 * u + rotulo(texto, s, Offset(2 * u, y), 13 * u, color, centrado = false)
            var px = fin + 6 * u
            while (px < x0 - 12 * u) { drawCircle(SerigrafiaTenue, 0.8f * u, Offset(px, y + 3 * u)); px += 4 * u }
        }
        for (c in -50..50 step 10) {
            rotulo(texto, if (c == 0) "0" else abs(c).toString(), Offset(x(c.toFloat()), y1), (if (c == 0) 16 else 13) * u, Serigrafia, fuente = Mono)
        }
        rotulo(texto, "♭", Offset(x0 - 3 * u, y2), 15 * u, Serigrafia, fuente = FontFamily.Default)
        rotulo(texto, "♯", Offset(x1 + 9 * u, y2), 15 * u, Serigrafia, fuente = FontFamily.Default)
        drawRoundRect(Verde.copy(alpha = 0.85f), Offset(x(-CENTS_AFINADA.toFloat()), y2 - 5 * u), Size(x(CENTS_AFINADA.toFloat()) - x(-CENTS_AFINADA.toFloat()), 10 * u), CornerRadius(1.5f * u))
        for (c in -50..50 step 5) {
            val largo = (if (c % 10 == 0) 5f else 2.8f) * u
            drawLine(if (abs(c) <= CENTS_AFINADA) Frente else Serigrafia.copy(alpha = if (c % 10 == 0) 0.95f else 0.6f), Offset(x(c.toFloat()), y2 - largo), Offset(x(c.toFloat()), y2 + largo), 1.2f * u)
        }
        // La aguja: sin señal descansa a la izquierda, apagada.
        val xa = x(aguja)
        if (destino != null) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Aguja.copy(alpha = 0.45f), Color.Transparent), xa - 8 * u, xa + 8 * u), Offset(xa - 8 * u, 6 * u), Size(16 * u, 50 * u))
        drawLine(if (destino != null) Aguja else Aguja.copy(alpha = 0.3f), Offset(xa, 6 * u), Offset(xa, 56 * u), 2.2f * u, StrokeCap.Round)
    }
}

/** «◁ mensaje ▷»: la flecha del lado hacia el que hay que corregir se enciende; las dos en verde cuando está afinada. */
@Composable
private fun Flechas(ui: Ui) {
    val d = ui.desvio
    val color = if (ui.afinada) Verde else Serigrafia
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Canvas(Modifier.size(26.dp, 13.dp)) { flecha(true, if (ui.afinada) Verde else if (d != null && d > CENTS_AFINADA) Aguja else null) }
        Text(ui.mensaje, color = color, fontFamily = Barlow, fontSize = 17.sp, letterSpacing = 3.sp, maxLines = 1, softWrap = false)
        Canvas(Modifier.size(26.dp, 13.dp)) { flecha(false, if (ui.afinada) Verde else if (d != null && d < -CENTS_AFINADA) Aguja else null) }
    }
}

/** Triángulo serigrafiado en contorno; [encendida] lo rellena de ese color. Apunta a la izquierda o a la derecha. */
private fun DrawScope.flecha(izquierda: Boolean, encendida: Color?) {
    val t = Path().apply {
        if (izquierda) { moveTo(0f, size.height / 2); lineTo(size.width, 0f); lineTo(size.width, size.height) }
        else { moveTo(size.width, size.height / 2); lineTo(0f, 0f); lineTo(0f, size.height) }
        close()
    }
    if (encendida != null) drawPath(t, encendida)
    drawPath(t, encendida ?: Serigrafia, style = Stroke(1.4f.dp.toPx()))
}

/** Grados que llevan girados los carretes: avanzan solo mientras escucha y se quedan donde estaban al pausar. */
@Composable
private fun rememberCarretes(girando: Boolean): Float {
    val grados = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(girando) {
        if (!girando) return@LaunchedEffect
        var antes = withFrameNanos { it }
        while (true) withFrameNanos { t ->
            grados.floatValue = (grados.floatValue + 140f * (t - antes) / 1e9f) % 360f
            antes = t
        }
    }
    return grados.floatValue
}

/**
 * La ventana ahumada con el casete dentro. En la etiqueta, la nota en grande y, a boli, el instrumento y la afinación;
 * abajo a la derecha, la matriz de puntos rojos repite la letra de la nota.
 */
@Composable
private fun Ventana(modifier: Modifier, ui: Ui, texto: TextMeasurer) {
    val giro = rememberCarretes(ui.activo)
    val nota = ui.lectura?.nota
    fun aBoli(s: String) = s.lowercase().replaceFirstChar { it.uppercase() }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize()
                .semantics { contentDescription = nota?.let { t("Nota $it", "Note $it") } ?: t("Sin nota", "No note") },
        ) {
            val w = size.width
            val h = size.height
            val r = CornerRadius(6.dp.toPx())
            drawRoundRect(Brush.verticalGradient(listOf(Color.Black, Color.White.copy(alpha = 0.25f))), Offset(-1.5f.dp.toPx(), -1.5f.dp.toPx()), Size(w + 3.dp.toPx(), h + 3.dp.toPx()), CornerRadius(7.5f.dp.toPx()))
            clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, r)) }) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF1B1A1A), Color(0xFF0B0A0A))))

                // El casete: 100 × 63 unidades, arriba, con el mismo margen a los tres lados.
                val v = minOf(w * 0.93f / 100f, h * 0.62f / 63f)
                val margen = minOf((w - 100 * v) / 2, 14.dp.toPx())
                translate((w - 100 * v) / 2, margen) { casete(v, giro, nota, aBoli(ui.instrumento.etiqueta), aBoli(ui.afinacion.etiqueta), texto) }
                val yc = margen + 63 * v
                val libre = h - yc

                // Debajo, a la derecha, la matriz de puntos rojos: la letra en grande y, a media altura, ♯ y octava.
                val paso = minOf(libre * 0.70f / 7, w * 0.42f / 8.5f)
                val origen = Offset(w - (w - 100 * v) / 2 - 9.1f * paso, yc + (libre - 7 * paso) / 2)
                drawRoundRect(Color(0xF0070303), origen - Offset(paso * 0.6f, paso * 0.6f), Size(9.7f * paso, 8.2f * paso), CornerRadius(paso * 0.5f))
                if (nota != null) {
                    val c = origen + Offset(4.2f * paso, 3.5f * paso)
                    drawCircle(Brush.radialGradient(listOf(RojoLed.copy(alpha = 0.30f), Color.Transparent), c, 7 * paso), 7 * paso, c)
                }
                fun puntos(c: Char?, o: Offset, d: Float) {
                    val filas = c?.let { FUENTE_5X7[it] }
                    for (f in 0..6) for (k in 0..4) {
                        val luce = filas != null && filas[f][k] == '1'
                        drawCircle(if (luce) RojoLed else Color(0xFF3B0E0A), d * 0.37f, o + Offset((k + 0.5f) * d, (f + 0.5f) * d))
                    }
                }
                puntos(nota?.get(0), origen, paso)
                puntos(if (nota != null && '#' in nota) '#' else null, origen + Offset(6 * paso, 0f), paso / 2)
                puntos(nota?.lastOrNull()?.takeIf { it.isDigit() }, origen + Offset(6 * paso, 3.5f * paso), paso / 2)

                // Tres rayas serigrafiadas en el cristal, a la izquierda de la matriz.
                for (k in 0..2) {
                    val a = Offset((w - 100 * v) / 2 + w * (0.06f + 0.12f * k), yc + libre * 0.90f)
                    val b = Offset(a.x + libre * 0.26f, yc + libre * 0.12f)
                    drawLine(Serigrafia.copy(alpha = 0.55f), a, b, 1.dp.toPx())
                    drawCircle(Serigrafia.copy(alpha = 0.85f), 1.7f.dp.toPx(), a + (b - a) * 0.3f)
                }
                val brillo = Path().apply { moveTo(w * 0.55f, 0f); lineTo(w * 0.80f, 0f); lineTo(w * 0.50f, h); lineTo(w * 0.25f, h); close() }
                drawPath(brillo, Color.White.copy(alpha = 0.045f))
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), 0f, 10.dp.toPx()))
                drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent), 0f, 7.dp.toPx()))
            }
        }
        if (ui.aviso.isNotEmpty()) {
            Text(
                ui.aviso,
                Modifier.padding(horizontal = 20.dp).background(Color(0xF00B0B0D), RoundedCornerShape(6.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                color = Hueso, fontFamily = Barlow, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

/** El casete, en unidades [v] (100 de ancho por 63 de alto), con los carretes girados [giro] grados. */
private fun DrawScope.casete(v: Float, giro: Float, nota: String?, instrumento: String, afinacion: String, texto: TextMeasurer) {
    fun rr(x: Float, y: Float, x2: Float, y2: Float, radio: Float) = RoundRect(x * v, y * v, x2 * v, y2 * v, CornerRadius(radio * v))
    fun caja(c: RoundRect, brush: Brush) = drawRoundRect(brush, Offset(c.left, c.top), Size(c.width, c.height), c.topLeftCornerRadius)

    // Carcasa de plástico gris humo, con su canto.
    caja(rr(0f, 0f, 100f, 63f, 3f), Brush.verticalGradient(listOf(Color(0xFF4A4744), Color(0xFF2E2C2A)), 0f, 63 * v))
    drawRoundRect(Color.White.copy(alpha = 0.22f), size = Size(100 * v, 63 * v), cornerRadius = CornerRadius(3 * v), style = Stroke(0.5f * v))
    for (p in listOf(Offset(3.5f, 3.5f), Offset(96.5f, 3.5f), Offset(3.5f, 59.5f), Offset(96.5f, 59.5f), Offset(50f, 48f))) {
        drawCircle(Color(0xFF151413), 1.3f * v, p * v)
        drawLine(Color(0xFF8A8782), (p + Offset(-0.8f, 0f)) * v, (p + Offset(0.8f, 0f)) * v, 0.35f * v)
    }

    // La etiqueta de papel, con dos franjas de color abajo.
    caja(rr(6f, 5f, 94f, 45.5f, 1.6f), Brush.verticalGradient(listOf(Papel, Color(0xFFDDD3BB)), 5 * v, 45.5f * v))
    drawRect(Aguja, Offset(6 * v, 41.2f * v), Size(88 * v, 1.5f * v))
    drawRect(Azul, Offset(6 * v, 43.2f * v), Size(88 * v, 1.2f * v))

    // La nota, a rotulador grueso; a su derecha, dos renglones escritos a boli.
    if (nota != null) {
        val letras = nota.trimEnd { it.isDigit() }.replace('#', '♯')
        val octava = nota.takeLastWhile { it.isDigit() }
        val ancho = rotulo(texto, letras, Offset(9 * v, 14.5f * v), 14.5f * v, TintaPapel, fuente = Bungee, centrado = false, anchoMax = 21 * v)
        rotulo(texto, octava, Offset(9.6f * v + ancho, 18.5f * v), 8.5f * v, TintaPapel, fuente = Bungee, centrado = false)
    } else {
        drawLine(TintaPapel.copy(alpha = 0.35f), Offset(10 * v, 15 * v), Offset(30 * v, 15 * v), 1.6f * v, StrokeCap.Round)
    }
    for ((y, s) in listOf(11.5f to instrumento, 20f to afinacion)) {
        drawLine(Color(0xFFA9A08A), Offset(41 * v, (y + 3.6f) * v), Offset(91 * v, (y + 3.6f) * v), 0.3f * v)
        rotulo(texto, s, Offset(42.5f * v, y * v), 6.6f * v, Boli, fuente = Damion, centrado = false, anchoMax = 47 * v)
    }

    // La ventanita con la cinta y los dos carretes.
    val ventana = rr(21f, 27f, 79f, 39.5f, 2.2f)
    caja(rr(20.4f, 26.4f, 79.6f, 40.1f, 2.6f), Brush.verticalGradient(listOf(Color(0xFF6E685B), Color(0xFFF5EFDD)), 26 * v, 40 * v))
    clipPath(Path().apply { addRoundRect(ventana) }) {
        drawRect(Color(0xFF12100F), Offset(ventana.left, ventana.top), Size(ventana.width, ventana.height))
        drawCircle(Color(0xFF3A2A1E), 14.5f * v, Offset(31 * v, 33.2f * v))
        drawCircle(Color(0xFF3A2A1E), 9f * v, Offset(69 * v, 33.2f * v))
        for (cx in listOf(31f, 69f)) {
            val c = Offset(cx * v, 33.2f * v)
            drawCircle(Color(0xFFE9E5DA), 5.6f * v, c)
            drawCircle(Color(0xFF12100F), 3.7f * v, c)
            rotate(giro, c) {
                for (k in 0 until 6) {
                    val a = Math.toRadians(k * 60.0)
                    val d = Offset(sin(a).toFloat(), -cos(a).toFloat())
                    drawLine(Color(0xFFE9E5DA), c + d * (2.3f * v), c + d * (4.2f * v), 1.1f * v)
                }
            }
        }
        for (k in 0..4) drawLine(Color(0xFF8A857A), Offset((44 + 3 * k) * v, 37.2f * v), Offset((44 + 3 * k) * v, 39.5f * v), 0.3f * v)
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), ventana.top, ventana.top + 5 * v), Offset(ventana.left, ventana.top), Size(ventana.width, 5 * v))
    }

    // El trapecio de abajo, por donde asoma la cinta.
    val trapecio = Path().apply { moveTo(19 * v, 63 * v); lineTo(23.5f * v, 50.5f * v); lineTo(76.5f * v, 50.5f * v); lineTo(81 * v, 63 * v); close() }
    drawPath(trapecio, Brush.verticalGradient(listOf(Color(0xFF55524E), Color(0xFF3A3835)), 50 * v, 63 * v))
    drawPath(trapecio, Color.Black.copy(alpha = 0.5f), style = Stroke(0.4f * v))
    for (cx in listOf(32f, 68f)) drawCircle(Color(0xFF0E0D0C), 1.9f * v, Offset(cx * v, 57 * v))
    for (cx in listOf(41f, 59f)) drawRect(Color(0xFF0E0D0C), Offset((cx - 1.4f) * v, 58.5f * v), Size(2.8f * v, 2.6f * v))
}

/**
 * Un mando deslizante con su ranura, las muescas de cada posición y el valor serigrafiado debajo. Arrastrar lo lleva
 * a la posición más cercana; un toque pasa a la siguiente.
 */
@Composable
private fun Deslizante(modifier: Modifier, selector: Selector) {
    val n = maxOf(1, selector.opciones.size)
    val posicion by animateFloatAsState(if (n < 2) 0.5f else selector.elegida / (n - 1f), label = "deslizante")
    val vigente by rememberUpdatedState(selector)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(selector.titulo, color = SerigrafiaTenue, fontFamily = Barlow, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 2.sp, maxLines = 1, softWrap = false)
        Canvas(
            Modifier.fillMaxWidth().height(28.dp)
                .semantics { contentDescription = "${selector.titulo}: ${selector.etiqueta}" }
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = t("Siguiente", "Next"), role = Role.Button) {
                    val i = (vigente.elegida + 1) % n
                    if (i != vigente.elegida) vigente.alElegir(i)
                }
                .pointerInput(n) {
                    detectHorizontalDragGestures { cambio, _ ->
                        val m = 16.dp.toPx()
                        val i = ((cambio.position.x - m) / (size.width - 2 * m) * (n - 1)).roundToInt().coerceIn(0, n - 1)
                        if (i != vigente.elegida) vigente.alElegir(i)
                    }
                },
        ) {
            val pomo = Size(26.dp.toPx(), 18.dp.toPx())
            val m = 3.dp.toPx()
            val ranura = Rect(0f, 3.dp.toPx(), size.width, 21.dp.toPx())
            val r = CornerRadius(4.dp.toPx())
            drawRoundRect(Brush.verticalGradient(listOf(Color.Black, Color.White.copy(alpha = 0.28f)), ranura.top - 1.dp.toPx(), ranura.bottom + 1.dp.toPx()), Offset(-1.dp.toPx(), ranura.top - 1.dp.toPx()), Size(size.width + 2.dp.toPx(), ranura.height + 2.dp.toPx()), CornerRadius(5.dp.toPx()))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF050505), Color(0xFF161618)), ranura.top, ranura.bottom), ranura.topLeft, ranura.size, r)
            val recorrido = size.width - 2 * m - pomo.width
            for (i in 0 until n) {
                val x = m + pomo.width / 2 + if (n < 2) recorrido / 2 else recorrido * i / (n - 1)
                drawLine(if (i == selector.elegida) Aguja else SerigrafiaTenue, Offset(x, 23.5f.dp.toPx()), Offset(x, 27.5f.dp.toPx()), 1.5f.dp.toPx(), StrokeCap.Round)
            }
            val x = m + recorrido * posicion
            val y = ranura.top + (ranura.height - pomo.height) / 2
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF5A5A5F), Color(0xFF2A2A2D), Color(0xFF18181A)), y, y + pomo.height), Offset(x, y), pomo, CornerRadius(2.5f.dp.toPx()))
            drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(x, y), pomo, CornerRadius(2.5f.dp.toPx()), style = Stroke(0.8f.dp.toPx()))
            for (k in -2..2) {
                val xs = x + pomo.width / 2 + k * 3.6f.dp.toPx()
                drawLine(Color.Black.copy(alpha = 0.7f), Offset(xs, y + 3.dp.toPx()), Offset(xs, y + pomo.height - 3.dp.toPx()), 1.2f.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.22f), Offset(xs + 1.1f.dp.toPx(), y + 3.dp.toPx()), Offset(xs + 1.1f.dp.toPx(), y + pomo.height - 3.dp.toPx()), 0.7f.dp.toPx())
            }
        }
        Text(selector.etiqueta, color = Serigrafia, fontFamily = Mono, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Una tecla cromada de las de la tapa, con la nota serigrafiada debajo y su piloto: verde si ya está afinada, ámbar si
 * suena. Fijada, la tecla queda hundida y el piloto late.
 */
@Composable
private fun TeclaCromada(modifier: Modifier, tecla: Tecla, luz: Float, alPulsar: () -> Unit) {
    val encendida = tecla.afinada || tecla.sonando || tecla.fijada
    val color = if (tecla.afinada) Verde else Ambar
    Column(
        modifier.fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = alPulsar)
            .semantics {
                contentDescription = t("Cuerda ${tecla.numero}, ${tecla.completa}", "String ${tecla.numero}, ${tecla.completa}") +
                    (if (tecla.afinada) t(", afinada", ", in tune") else "") + (if (tecla.fijada) t(", fijada", ", locked") else "")
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Canvas(Modifier.fillMaxWidth().height(30.dp)) {
            val baja = if (tecla.fijada) 3.dp.toPx() else 0f
            val r = CornerRadius(3.dp.toPx())
            // El hueco donde entra la tecla y la sombra que proyecta.
            drawRoundRect(Color.Black, Offset(-1.dp.toPx(), 3.dp.toPx()), Size(size.width + 2.dp.toPx(), size.height - 2.dp.toPx()), r)
            val alto = size.height - 5.dp.toPx()
            translate(0f, baja) {
                drawRoundRect(Color(0xFF55555A), size = Size(size.width, alto + 2.dp.toPx()), cornerRadius = r)
                drawRoundRect(
                    Brush.verticalGradient(
                        if (tecla.fijada) listOf(Color(0xFFB9B9B6), Color(0xFF8E8E8C), Color(0xFF6F6F6E), Color(0xFF9A9A98))
                        else listOf(Color(0xFFFAFAF8), Color(0xFFC6C6C3), Color(0xFF8F8F8D), Color(0xFFD8D8D5)),
                        0f, alto,
                    ),
                    size = Size(size.width, alto), cornerRadius = r,
                )
                // Cepillado fino del aluminio y el filo con luz.
                for (k in 1..6) drawLine(Color.White.copy(alpha = 0.10f), Offset(2.dp.toPx(), alto * k / 7f), Offset(size.width - 2.dp.toPx(), alto * k / 7f), 0.6f.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.9f), Offset(r.x, 0.6f.dp.toPx()), Offset(size.width - r.x, 0.6f.dp.toPx()), 1.dp.toPx())
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Canvas(Modifier.size(7.dp)) {
                val brillo = if (!encendida) 0f else if (tecla.fijada) luz else 1f
                if (brillo > 0) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f * brillo), Color.Transparent), center, size.width * 1.4f), size.width * 1.4f)
                drawCircle(Color.Black, size.width / 2 * 1.2f)
                drawCircle(androidx.compose.ui.graphics.lerp(Color(0xFF3A3A3A), color, brillo), size.width / 2)
            }
            Text(tecla.nota, color = Serigrafia, fontFamily = Barlow, fontSize = 15.sp, lineHeight = 16.sp, maxLines = 1, softWrap = false)
        }
    }
}
