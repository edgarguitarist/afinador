package com.edgarguitarist.afinador

import android.graphics.BlurMaskFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Multiefectos digital: caja de chapa pintada en azul claro metalizado, pantalla de segmentos rojos,
// perillas con tapa de metal torneado, filas de luces y dos pulsadores de pie metálicos sobre un escalón.

private val Esmalte = Color(0xFF8DB4D2)
private val EsmalteLuz = Color(0xFFD3E7F6)
private val EsmalteSombra = Color(0xFF4C7393)
private val Tinta = Color(0xFF0C131B)
private val TintaSuave = Color(0xFF1E3142)
private val RojoSegmento = Color(0xFFFF3A22)

// ── La caja ──────────────────────────────────────────────────────────────────────────────────────────────────

@Composable
fun TemaDigital(ui: Ui) {
    val grano = ImageBitmap.imageResource(R.drawable.grano_metalizado)
    val metal = metalTorneado()
    val forma = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(8.dp)) {
        Column(
            Modifier.fillMaxSize().clip(forma).drawWithContent {
                drawContent()
                biselCaja(22.dp.toPx())
            },
        ) {
            // La zona de controles: la parte alta de la chapa.
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .drawBehind { esmalte(grano, 0f) ; tornillos(metal, arriba = true) }
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Cabecera()
                PantallaSegmentos(Modifier.weight(1f).fillMaxWidth(), ui)
                FilaModo(ui)
                FilaDesvio(ui)
                Row(Modifier.fillMaxWidth()) {
                    PerillaMetal(Modifier.weight(1f), ui.instrumento, metal)
                    PerillaMetal(Modifier.weight(1f), ui.afinacion, metal)
                }
                FilaCuerdas(ui)
            }
            // El escalón y la cubierta de los pulsadores, un poco más baja y menos iluminada.
            Row(
                Modifier.fillMaxWidth().drawBehind { esmalte(grano, 1f); escalon(); tornillos(metal, arriba = false) }
                    .padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 10.dp),
            ) {
                Pulsador(Modifier.weight(1f), "ESCUCHA", ui.activo, metal,
                    if (ui.activo) "Pausar la escucha" else "Reanudar la escucha", ui.alPausar)
                Pulsador(Modifier.weight(1f), "TEMA", null, metal, "Cambiar de tema", ui.alCambiarTema)
            }
        }
    }
}

/** Pintura metalizada: azul con un brillo ancho desde arriba a la izquierda y el grano de las escamas. [abajo]=1 oscurece. */
private fun DrawScope.esmalte(grano: ImageBitmap, abajo: Float) {
    drawRect(Esmalte)
    drawRect(
        Brush.radialGradient(
            listOf(EsmalteLuz.copy(alpha = 0.85f), EsmalteLuz.copy(alpha = 0.25f), Color.Transparent),
            Offset(size.width * 0.15f, -size.height * 0.05f), size.maxDimension * 0.95f,
        ),
    )
    drawRect(
        Brush.linearGradient(
            listOf(Color.Transparent, EsmalteSombra.copy(alpha = 0.55f)),
            Offset(size.width * 0.3f, size.height * 0.3f), Offset(size.width, size.height),
        ),
    )
    if (abajo > 0f) drawRect(Color(0xFF173048).copy(alpha = 0.16f * abajo))
    drawRect(ShaderBrush(ImageShader(grano, TileMode.Repeated, TileMode.Repeated)), alpha = 0.55f)
}

/** El pliegue entre las dos zonas: el canto de arriba coge la luz, la cara del escalón y la sombra que echa. */
private fun DrawScope.escalon() {
    val d = density
    drawRect(Brush.verticalGradient(listOf(EsmalteLuz, Esmalte), 0f, 2.5f * d), size = Size(size.width, 2.5f * d))
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF3F6585), Color(0xFF2B4A66)), 2.5f * d, 9f * d),
        Offset(0f, 2.5f * d), Size(size.width, 6.5f * d),
    )
    drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, 9f * d), Size(size.width, 1f * d))
    drawRect(
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent), 10f * d, 24f * d),
        Offset(0f, 10f * d), Size(size.width, 14f * d),
    )
}

/** El canto redondeado de la chapa: claro donde mira a la luz, oscuro al lado contrario. */
private fun DrawScope.biselCaja(radio: Float) {
    val d = density
    val luz = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.55f)),
        Offset.Zero, Offset(size.width, size.height),
    )
    drawRoundRect(luz, Offset(1.5f * d, 1.5f * d), Size(size.width - 3 * d, size.height - 3 * d),
        CornerRadius(radio - 1.5f * d), style = Stroke(3 * d))
    drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(3.5f * d, 3.5f * d), Size(size.width - 7 * d, size.height - 7 * d),
        CornerRadius(radio - 3.5f * d), style = Stroke(1 * d))
}

private fun DrawScope.tornillos(metal: ImageBitmap, arriba: Boolean) {
    val m = 13 * density
    val y = if (arriba) m else size.height - m
    tornillo(metal, Offset(m, y), 6 * density, if (arriba) 20f else 65f)
    tornillo(metal, Offset(size.width - m, y), 6 * density, if (arriba) -35f else 5f)
}

/** Tornillo de cabeza en cruz: avellanado en la chapa, cabeza torneada y la cruz con su filo de luz. */
private fun DrawScope.tornillo(metal: ImageBitmap, c: Offset, r: Float, giro: Float) {
    drawCircle(Color.Black.copy(alpha = 0.3f), r * 1.18f, c + Offset(r * 0.12f, r * 0.2f))
    drawCircle(
        Brush.linearGradient(listOf(Color(0xFF2E4A63), EsmalteLuz), c - Offset(r, r), c + Offset(r, r)), r * 1.12f, c,
    )
    disco(metal, r, c)
    rotate(giro, c) {
        for (k in 0..1) rotate(90f * k, c) {
            drawLine(Color.White.copy(alpha = 0.5f), Offset(c.x - r * 0.6f, c.y + r * 0.12f), Offset(c.x + r * 0.6f, c.y + r * 0.12f), r * 0.2f)
        }
        for (k in 0..1) rotate(90f * k, c) {
            drawLine(Color(0xFF1C2026), Offset(c.x - r * 0.62f, c.y), Offset(c.x + r * 0.62f, c.y), r * 0.24f)
        }
    }
}

// ── Rótulos ──────────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun Cabecera() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("AFINADOR", color = Tinta, fontFamily = Barlow, fontSize = 25.sp, letterSpacing = 7.sp, lineHeight = 28.sp)
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text("CROMÁTICO", color = TintaSuave, fontFamily = Barlow, fontSize = 11.sp, letterSpacing = 2.sp, lineHeight = 12.sp)
            Text("DIGITAL", color = TintaSuave, fontFamily = Barlow, fontSize = 11.sp, letterSpacing = 2.sp, lineHeight = 12.sp)
        }
    }
}

/** Debajo de la pantalla: las tres luces del modo y la calibración, que se toca para cambiarla. */
@Composable
private fun FilaModo(ui: Ui) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        for (modo in listOf("AUTO", "FIJA", "LIBRE")) {
            Canvas(Modifier.size(12.dp)) { led(center, 3.5f.dp.toPx(), RojoSegmento, ui.modo.startsWith(modo)) }
            Text(
                modo, Modifier.padding(start = 3.dp, end = 10.dp),
                color = Tinta, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 1.5.sp,
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            "LA = ${ui.a4} Hz",
            Modifier.clip(RoundedCornerShape(5.dp))
                .border(1.2.dp, Tinta, RoundedCornerShape(5.dp))
                .clickable(role = Role.Button, onClickLabel = "Cambiar la calibración", onClick = ui.alCalibrar)
                .padding(horizontal = 9.dp, vertical = 3.dp),
            color = Tinta, fontFamily = Barlow, fontSize = 14.sp, letterSpacing = 1.sp, maxLines = 1,
        )
    }
}

// ── Luces ────────────────────────────────────────────────────────────────────────────────────────────────────

/** Halo difuso de verdad (desenfoque del sistema), para luces y segmentos encendidos. */
private fun DrawScope.halo(color: Color, desenfoque: Float, dibujar: (android.graphics.Canvas, android.graphics.Paint) -> Unit) {
    val pintura = android.graphics.Paint().apply {
        isAntiAlias = true
        this.color = color.toArgb()
        maskFilter = BlurMaskFilter(desenfoque, BlurMaskFilter.Blur.NORMAL)
    }
    drawIntoCanvas { dibujar(it.nativeCanvas, pintura) }
}

/** LED redondo metido en un agujero de la chapa: lente abombada, tenue apagada; encendida, con núcleo claro y halo. */
private fun DrawScope.led(c: Offset, r: Float, color: Color, encendido: Boolean, intensidad: Float = 1f) {
    // El agujero: su borde de arriba queda en sombra y el de abajo coge la luz.
    drawCircle(Brush.linearGradient(listOf(Color(0xFF16283A), EsmalteLuz), c - Offset(r, r), c + Offset(r, r)), r * 1.45f, c)
    drawCircle(Color(0xFF07090B), r * 1.22f, c)
    if (encendido) {
        halo(color.copy(alpha = 0.75f * intensidad), r * 1.6f) { lienzo, p -> lienzo.drawCircle(c.x, c.y, r * 1.9f, p) }
        drawCircle(
            Brush.radialGradient(
                listOf(lerp(color, Color.White, 0.65f), color, lerp(color, Color.Black, 0.3f)),
                c - Offset(r * 0.15f, r * 0.15f), r * 1.1f,
            ),
            r, c, alpha = 0.35f + 0.65f * intensidad,
        )
    } else {
        drawCircle(
            Brush.radialGradient(listOf(lerp(color, Color.Black, 0.6f), lerp(color, Color.Black, 0.86f)), c - Offset(r * 0.2f, r * 0.2f), r),
            r, c,
        )
    }
    drawCircle(Color.White.copy(alpha = 0.55f), r * 0.28f, c - Offset(r * 0.36f, r * 0.4f))
}

/** Once luces de 10 cents con su escala serigrafiada: rojas en los extremos, ámbar cerca y verde en el centro. */
@Composable
private fun FilaDesvio(ui: Ui) {
    val medidor = rememberTextMeasurer()
    val encendido = ui.led
    val estilo = TextStyle(color = Tinta, fontFamily = Barlow, fontSize = 12.sp)
    Canvas(
        Modifier.fillMaxWidth().height(40.dp).semantics {
            contentDescription = ui.desvio?.let { "Desvío de ${it.roundToInt()} cents" } ?: "Sin señal"
        },
    ) {
        val r = 4.5f.dp.toPx()
        val x0 = 14.dp.toPx()
        val paso = (size.width - 2 * x0) / 10
        val yLed = size.height - r * 1.6f
        // La escala: una raya fina de punta a punta con marcas, y los números encima.
        val yRaya = yLed - r * 1.45f - 5.dp.toPx()
        drawLine(Tinta, Offset(x0, yRaya), Offset(size.width - x0, yRaya), 1.dp.toPx())
        for (i in 0..10) {
            val x = x0 + paso * i
            val alta = i % 5 == 0
            drawLine(Tinta, Offset(x, yRaya - (if (alta) 4f else 2.5f).dp.toPx()), Offset(x, yRaya), (if (alta) 1.4f else 1f).dp.toPx())
        }
        for ((i, rotulo) in listOf(0 to "−50", 5 to "0", 10 to "+50", 2 to "♭", 8 to "♯")) {
            val m = medidor.measure(rotulo, estilo)
            drawText(m, topLeft = Offset(x0 + paso * i - m.size.width / 2f, yRaya - 4.5f.dp.toPx() - m.size.height))
        }
        for (i in 0..10) {
            val color = when {
                i == 5 -> Verde
                i <= 2 || i >= 8 -> Rojo
                else -> Ambar
            }
            led(Offset(x0 + paso * i, yLed), r, color, i == encendido)
        }
    }
}

// ── Pantalla de segmentos ────────────────────────────────────────────────────────────────────────────────────

private val TRAMOS = listOf("a1", "a2", "b", "c", "d1", "d2", "e", "f", "g1", "g2", "h", "i", "j", "k", "l", "m")

/** Letras de 16 tramos: a arriba, d abajo, b-c a la derecha, e-f a la izquierda, g en medio, h-m las diagonales y el eje. */
private val FUENTE: Map<Char, Int> = mapOf(
    '0' to "a1 a2 b c d1 d2 e f j k", '1' to "b c j", '2' to "a1 a2 b g1 g2 e d1 d2", '3' to "a1 a2 b c d1 d2 g2",
    '4' to "f g1 g2 b c", '5' to "a1 a2 f g1 g2 c d1 d2", '6' to "a1 a2 f e d1 d2 c g1 g2", '7' to "a1 a2 b c",
    '8' to "a1 a2 b c d1 d2 e f g1 g2", '9' to "a1 a2 b c d1 d2 f g1 g2",
    'A' to "a1 a2 b c e f g1 g2", 'B' to "a1 a2 b c d1 d2 g2 i l", 'C' to "a1 a2 f e d1 d2", 'D' to "a1 a2 b c d1 d2 i l",
    'E' to "a1 a2 f e d1 d2 g1", 'F' to "a1 a2 f e g1", 'G' to "a1 a2 f e d1 d2 c g2", 'H' to "f e b c g1 g2",
    'I' to "a1 a2 i l d1 d2", 'J' to "b c d1 d2 e", 'K' to "f e g1 j m", 'L' to "f e d1 d2", 'M' to "f e h j b c",
    'N' to "f e h m c b", 'O' to "a1 a2 b c d1 d2 e f", 'P' to "a1 a2 b f e g1 g2", 'Q' to "a1 a2 b c d1 d2 e f m",
    'R' to "a1 a2 b f e g1 g2 m", 'S' to "a1 a2 f g1 g2 c d1 d2", 'T' to "a1 a2 i l", 'U' to "f e d1 d2 c b",
    'V' to "f e k j", 'W' to "f e k m c b", 'X' to "h j k m", 'Y' to "h j l", 'Z' to "a1 a2 j k d1 d2",
    '-' to "g1 g2", '+' to "g1 g2 i l", '¢' to "g1 g2 e d1 d2", '=' to "g1 g2 d1 d2", '/' to "j k",
).mapValues { (_, tramos) -> tramos.split(' ').fold(0) { m, t -> m or (1 shl TRAMOS.indexOf(t)) } }

/** Un tramo de segmento: hexágono alargado de [a] a [b], recortado [recorte] en cada punta. */
private fun Path.tramo(a: Offset, b: Offset, s: Float, recorte: Float) {
    val d = b - a
    val largo = d.getDistance()
    if (largo <= 2 * (recorte + s)) return
    val u = d / largo
    val n = Offset(-u.y, u.x)
    val p0 = a + u * recorte
    val p1 = b - u * recorte
    for ((k, p) in listOf(p0, p0 + (u + n) * s, p1 + (n - u) * s, p1, p1 - (u + n) * s, p0 + (u - n) * s).withIndex()) {
        if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

/** Las capas de la pantalla: tramos encendidos (grandes y chicos, por el tamaño del halo) y los apagados. */
private class Capas(val umbral: Float) {
    val grande = Path()
    val chica = Path()
    val apagada = Path()
}

private const val INCLINACION = 0.09f

/** Una celda de 16 tramos de alto [h] con la esquina en (x, y). */
private fun Capas.celda(c: Char, x: Float, y: Float, h: Float, encendida: Boolean = true) {
    val w = h * 0.54f
    val mascara = if (encendida) FUENTE[c.uppercaseChar()] ?: 0 else 0
    val t = w * 0.17f
    val s = t / 2
    val x0 = x + s; val x1 = x + w - s; val xm = x + w / 2
    val y0 = y + s; val ym = y + h / 2; val y1 = y + h - s
    fun p(px: Float, py: Float) = Offset(px + (y + h - py) * INCLINACION, py)
    val extremos = listOf(
        x0 to y0 to (xm to y0), xm to y0 to (x1 to y0), x1 to y0 to (x1 to ym), x1 to ym to (x1 to y1),
        x0 to y1 to (xm to y1), xm to y1 to (x1 to y1), x0 to ym to (x0 to y1), x0 to y0 to (x0 to ym),
        x0 to ym to (xm to ym), xm to ym to (x1 to ym), x0 to y0 to (xm to ym), xm to y0 to (xm to ym),
        x1 to y0 to (xm to ym), x0 to y1 to (xm to ym), xm to ym to (xm to y1), x1 to y1 to (xm to ym),
    )
    val destino = if (h > umbral) grande else chica
    extremos.forEachIndexed { k, (a, b) ->
        val diagonal = k == 10 || k == 12 || k == 13 || k == 15
        val camino = if (mascara and (1 shl k) != 0) destino else apagada
        camino.tramo(p(a.first, a.second), p(b.first, b.second), if (diagonal) s * 0.8f else s, if (diagonal) t * 1.15f else t * 0.2f)
    }
}

private fun pasoDe(h: Float) = h * 0.71f

/** Escribe [texto] desde (x, y); el punto decimal va en el hueco tras la celda anterior. Devuelve el ancho. */
private fun Capas.texto(texto: String, x: Float, y: Float, h: Float, encendido: Boolean = true): Float {
    var cx = x
    for (c in texto) {
        if (c == '.') {
            val t = h * 0.1f
            val px = cx - pasoDe(h) * 0.2f
            (if (encendido) chica else apagada).addRect(Rect(px - t / 2, y + h - t, px + t / 2, y + h))
            continue
        }
        celda(c, cx, y, h, encendido)
        cx += pasoDe(h)
    }
    return cx - x
}

/** Ancho de [n] celdas de alto [h]. */
private fun anchoDe(n: Int, h: Float) = pasoDe(h) * n - pasoDe(h) * 0.24f

/** Quita lo que la pantalla no sabe dibujar: tildes y el punto medio. */
private fun paraSegmentos(s: String) = s.uppercase()
    .replace('Á', 'A').replace('É', 'E').replace('Í', 'I').replace('Ó', 'O').replace('Ú', 'U').replace('Ñ', 'N')
    .replace(" · ", " ").replace("·", " ")

/** Pinta las capas: los apagados casi invisibles, el halo de los encendidos y los tramos encendidos encima. */
private fun DrawScope.pintar(capas: Capas, color: Color = RojoSegmento) {
    drawPath(capas.apagada, color.copy(alpha = 0.075f))
    halo(color.copy(alpha = 0.85f), 9.dp.toPx()) { lienzo, p -> lienzo.drawPath(capas.grande.asAndroidPath(), p) }
    halo(color.copy(alpha = 0.8f), 3.5f.dp.toPx()) { lienzo, p -> lienzo.drawPath(capas.chica.asAndroidPath(), p) }
    drawPath(capas.grande, color)
    drawPath(capas.chica, color)
    // Núcleo más caliente: los segmentos encendidos tiran a naranja claro en el centro.
    drawPath(capas.grande, Color(0xFFFFB199).copy(alpha = 0.25f))
}

/** El marco de una ventana de pantalla hundida en la chapa, y el cristal negro. Devuelve el rectángulo del cristal. */
private fun DrawScope.ventana(radio: Float, marco: Float): Rect {
    val d = density
    // Labio del hueco: sombra arriba a la izquierda, luz abajo a la derecha.
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFF14273A), Color(0xFF345575), EsmalteLuz), Offset.Zero, Offset(size.width, size.height)),
        cornerRadius = CornerRadius(radio),
    )
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFF1B1F24), Color(0xFF0A0C0E)), Offset.Zero, Offset(size.width, size.height)),
        Offset(1.5f * d, 1.5f * d), Size(size.width - 3 * d, size.height - 3 * d), CornerRadius(radio - 1.5f * d),
    )
    val cristal = Rect(marco, marco, size.width - marco, size.height - marco)
    drawRoundRect(Color(0xFF040303), cristal.topLeft, cristal.size, CornerRadius(radio * 0.4f))
    drawRoundRect(
        Brush.radialGradient(listOf(Color(0xFF1E0604), Color.Transparent), cristal.center, cristal.maxDimension * 0.6f),
        cristal.topLeft, cristal.size, CornerRadius(radio * 0.4f),
    )
    return cristal
}

/** Reflejo del cristal y la sombra del marco sobre él: va encima de los segmentos. */
private fun DrawScope.reflejo(cristal: Rect, radio: Float) {
    val camino = Path().apply {
        moveTo(cristal.left, cristal.top)
        lineTo(cristal.left + cristal.width * 0.62f, cristal.top)
        lineTo(cristal.left + cristal.width * 0.34f, cristal.bottom)
        lineTo(cristal.left, cristal.bottom)
        close()
    }
    drawPath(
        camino,
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.015f)),
            cristal.topLeft, Offset(cristal.left + cristal.width * 0.5f, cristal.bottom),
        ),
    )
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent), cristal.top, cristal.top + 6 * density),
        cristal.topLeft, Size(cristal.width, 6 * density), CornerRadius(radio * 0.4f),
    )
}

/** La pantalla principal: modo y frecuencia arriba, la nota grande con su sostenido y octava, los cents, y el mensaje. */
@Composable
private fun PantallaSegmentos(modifier: Modifier, ui: Ui) {
    val lectura = ui.lectura
    Box(
        modifier.semantics {
            contentDescription = lectura?.let { "Nota ${it.nota}, ${ui.mensaje}" } ?: ui.mensaje
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radio = 10.dp.toPx()
            val cristal = ventana(radio, 8.dp.toPx())
            val capas = Capas(40.dp.toPx())
            val margen = 11.dp.toPx()
            val izq = cristal.left + margen
            val der = cristal.right - margen
            val hChica = 12.dp.toPx()

            // Arriba: el modo a la izquierda y la frecuencia a la derecha, en campos fijos de celdas.
            val arriba = cristal.top + margen
            capas.texto(paraSegmentos(ui.modo).padEnd(8), izq, arriba, hChica)
            val hz = lectura?.let { "%.1fHZ".format(java.util.Locale.ROOT, it.freq) } ?: ""
            val celdasHz = 7
            capas.texto(hz.padStart(celdasHz + if (hz.contains('.')) 1 else 0), der - anchoDe(celdasHz, hChica), arriba, hChica)

            // Abajo: el mensaje, centrado en un campo de 16 celdas.
            val abajo = cristal.bottom - margen - hChica
            val mensaje = if (ui.aviso.isNotEmpty()) "" else paraSegmentos(ui.mensaje)
            val n = 16
            val relleno = (n - mensaje.length).coerceAtLeast(0)
            capas.texto(" ".repeat(relleno / 2) + mensaje + " ".repeat(relleno - relleno / 2), (izq + der - anchoDe(n, hChica)) / 2, abajo, hChica)

            // En medio: nota, sostenido y octava a la izquierda; los cents y las flechas a la derecha.
            val hueco = 12.dp.toPx()
            val zonaArriba = arriba + hChica + hueco
            val zonaAlto = abajo - hueco - zonaArriba
            // Ancho que pide todo en unidades de alto de la nota: nota 0,54 + columna 0,3 + cents 3 × 0,46 × 0,71 + huecos.
            val hNota = minOf(zonaAlto, (der - izq) / (0.54f + 0.3f + 3 * 0.46f * 0.71f + 0.2f))
            val y = zonaArriba + (zonaAlto - hNota) / 2
            val nota = lectura?.nota
            capas.celda(nota?.first() ?: '-', izq, y, hNota, encendida = ui.activo)
            val xCol = izq + hNota * 0.54f + hNota * 0.12f
            sostenido(capas, xCol, y, hNota * 0.26f, nota?.contains('#') == true)
            val hOct = hNota * 0.38f
            capas.texto(nota?.takeLastWhile { it.isDigit() }?.take(1) ?: " ", xCol, y + hNota - hOct, hOct)

            val hCents = hNota * 0.46f
            val cents = lectura?.cents?.roundToInt()?.coerceIn(-99, 99)
            val textoCents = cents?.let { (if (it < 0) "-" else "+") + abs(it) } ?: ""
            capas.texto(textoCents.padStart(3), der - anchoDe(3, hCents), y, hCents)
            flechas(capas, der - anchoDe(3, hCents), y + hNota - hNota * 0.22f, anchoDe(3, hCents), hNota * 0.22f, ui)

            pintar(capas)
            // El círculo de afinada es el único segmento verde de la pantalla.
            val circulo = Offset(der - anchoDe(3, hCents) / 2, y + hNota - hNota * 0.11f)
            val rc = hNota * 0.075f
            if (ui.afinada) {
                halo(Verde.copy(alpha = 0.85f), 6.dp.toPx()) { lienzo, p -> lienzo.drawCircle(circulo.x, circulo.y, rc, p) }
                drawCircle(Verde, rc, circulo)
                drawCircle(Color.White.copy(alpha = 0.3f), rc * 0.55f, circulo)
            } else {
                drawCircle(Verde.copy(alpha = 0.08f), rc, circulo)
            }
            reflejo(cristal, radio)
        }
        if (ui.aviso.isNotEmpty()) {
            Text(
                ui.aviso,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                color = RojoSegmento, fontFamily = Mono, fontSize = 13.sp, lineHeight = 16.sp,
                textAlign = TextAlign.Center, maxLines = 3,
            )
        }
    }
}

/** El sostenido como icono de segmentos: dos barras verticales y dos travesaños inclinados. */
private fun sostenido(capas: Capas, x: Float, y: Float, h: Float, encendido: Boolean) {
    val camino = if (encendido) capas.grande else capas.apagada
    val s = h * 0.075f
    val w = h * 0.85f
    fun p(px: Float, py: Float) = Offset(px + (y + h - py) * INCLINACION, py)
    camino.tramo(p(x + w * 0.35f, y), p(x + w * 0.3f, y + h), s, 0f)
    camino.tramo(p(x + w * 0.72f, y - h * 0.04f), p(x + w * 0.67f, y + h * 0.96f), s, 0f)
    camino.tramo(p(x, y + h * 0.4f), p(x + w, y + h * 0.28f), s, 0f)
    camino.tramo(p(x, y + h * 0.76f), p(x + w, y + h * 0.64f), s, 0f)
}

/** Flechas de dirección: ▶ a la izquierda si está grave (sube), ◀ a la derecha si está aguda (baja). El centro es el círculo verde. */
private fun flechas(capas: Capas, x: Float, y: Float, ancho: Float, h: Float, ui: Ui) {
    val d = ui.desvio
    val grave = d != null && d < -CENTS_AFINADA
    val aguda = d != null && d > CENTS_AFINADA
    val w = h * 0.9f
    fun triangulo(camino: Path, x0: Float, haciaDerecha: Boolean) {
        val punta = if (haciaDerecha) x0 + w else x0
        val base = if (haciaDerecha) x0 else x0 + w
        camino.moveTo(base, y); camino.lineTo(punta, y + h / 2); camino.lineTo(base, y + h); camino.close()
    }
    triangulo(if (grave) capas.chica else capas.apagada, x, true)
    triangulo(if (aguda) capas.chica else capas.apagada, x + ancho - w, false)
}

// ── Perillas ─────────────────────────────────────────────────────────────────────────────────────────────────

/** Una perilla de falda negra estriada y tapa de metal torneado, con su ventanita de segmentos para el valor. */
@Composable
private fun PerillaMetal(modifier: Modifier, selector: Selector, metal: ImageBitmap) {
    val giro = rememberGiro(selector)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(selector.titulo, color = Tinta, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 3.sp, lineHeight = 15.sp)
        Canvas(Modifier.size(104.dp).then(giro.gestos)) {
            val u = size.width / 104f
            for (i in 0 until giro.posiciones) {
                val a = Math.toRadians(giro.anguloDe(i).toDouble())
                val elegida = i == selector.elegida
                val dentro = 45.5f * u
                val fuera = (if (elegida) 51.5f else 49.5f) * u
                drawLine(
                    Tinta,
                    Offset(center.x + dentro * sin(a).toFloat(), center.y - dentro * cos(a).toFloat()),
                    Offset(center.x + fuera * sin(a).toFloat(), center.y - fuera * cos(a).toFloat()),
                    (if (elegida) 2.4f else 1.4f) * u, StrokeCap.Round,
                )
            }
            perilla(giro.grados, u, metal)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(26.dp)) {
            val texto = paraSegmentos(selector.etiqueta)
            Canvas(Modifier.fillMaxSize()) {
                val cristal = ventana(5.dp.toPx(), 4.dp.toPx())
                val n = 16
                val h = minOf(12.dp.toPx(), (cristal.height - 7.dp.toPx()), (cristal.width - 8.dp.toPx()) / (n * 0.71f))
                val capas = Capas(40.dp.toPx())
                val relleno = (n - texto.length).coerceAtLeast(0)
                val linea = " ".repeat(relleno / 2) + texto.take(n) + " ".repeat(relleno - relleno / 2)
                capas.texto(linea, cristal.center.x - anchoDe(n, h) / 2, cristal.center.y - h / 2, h)
                pintar(capas)
                reflejo(cristal, 5.dp.toPx())
            }
        }
    }
}

/** [u]: el lienzo mide 104 u. La falda y la raya giran; los brillos no, porque la luz no se mueve. */
private fun DrawScope.perilla(grados: Float, u: Float, metal: ImageBitmap) {
    val c = center
    drawCircle(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), c + Offset(4 * u, 6 * u), 45 * u),
        45 * u, c + Offset(4 * u, 6 * u),
    )
    drawCircle(Color(0xFF070809), 41 * u)
    rotate(grados, c) {
        for (k in 0 until 64) {
            rotate(k * 360f / 64, c) {
                drawLine(Color(0xFF2A2D31), Offset(c.x, c.y - 40.5f * u), Offset(c.x, c.y - 33.5f * u), 1.1f * u)
            }
        }
    }
    drawCircle(
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.3f), Color.Transparent, Color.Black.copy(alpha = 0.5f)),
            c - Offset(36 * u, 36 * u), c + Offset(36 * u, 36 * u),
        ),
        41 * u,
    )
    drawCircle(Color.White.copy(alpha = 0.18f), 40.5f * u, style = Stroke(0.8f * u))
    rotate(grados, c) {
        drawLine(Hueso, Offset(c.x, c.y - 40 * u), Offset(c.x, c.y - 33.5f * u), 2.6f * u, StrokeCap.Round)
    }
    // Ranura entre la falda y la tapa, y la tapa torneada con su sombra.
    drawCircle(Color.Black, 31.5f * u)
    drawCircle(Color.Black.copy(alpha = 0.5f), 30 * u, c + Offset(0.8f * u, 1.2f * u))
    disco(metal, 29.5f * u, c)
    // La raya grabada en la tapa: el filo claro siempre abajo a la derecha del surco.
    translate(0.7f * u, 0.9f * u) {
        rotate(grados, c) { drawLine(Color.White.copy(alpha = 0.6f), Offset(c.x, c.y - 26 * u), Offset(c.x, c.y - 11 * u), 2 * u, StrokeCap.Round) }
    }
    rotate(grados, c) { drawLine(Color(0xFF15181B), Offset(c.x, c.y - 26 * u), Offset(c.x, c.y - 11 * u), 2 * u, StrokeCap.Round) }
}

// ── Cuerdas ──────────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun FilaCuerdas(ui: Ui) {
    // Siempre ocupa su sitio (en LIBRE queda vacía) y cada botón mide lo que con seis cuerdas.
    BoxWithConstraints(Modifier.fillMaxWidth().height(66.dp)) {
        val ancho = (maxWidth - 8.dp * 5) / 6
        val luz = parpadeo(450)
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            ui.teclas.forEachIndexed { i, tecla -> BotonCuerda(Modifier.width(ancho), tecla, luz) { ui.alFijar(i) } }
        }
    }
}

/** Botón de goma negra con su LED encima y la nota serigrafiada debajo. Fijado, la goma queda hundida. */
@Composable
private fun BotonCuerda(modifier: Modifier, tecla: Tecla, luz: Float, alPulsar: () -> Unit) {
    val toque = remember { MutableInteractionSource() }
    val apretado by toque.collectIsPressedAsState()
    Column(
        modifier.clickable(toque, indication = null, role = Role.Button, onClick = alPulsar).semantics {
            contentDescription = "Cuerda ${tecla.numero}, ${tecla.completa}" +
                (if (tecla.afinada) ", afinada" else "") + (if (tecla.fijada) ", fijada" else "")
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val encendida = tecla.afinada || tecla.sonando || tecla.fijada
        Canvas(Modifier.size(14.dp)) {
            led(
                center, 3.5f.dp.toPx(), if (tecla.afinada) Verde else RojoSegmento, encendida,
                if (tecla.fijada && !tecla.afinada && !tecla.sonando) luz else 1f,
            )
        }
        Spacer(Modifier.height(3.dp))
        Canvas(Modifier.fillMaxWidth(0.84f).height(28.dp)) { goma(tecla.fijada || apretado) }
        Text(tecla.nota, color = Tinta, fontFamily = Barlow, fontSize = 14.sp, lineHeight = 17.sp, letterSpacing = 1.sp)
    }
}

/** Goma mate: sombra abajo a la derecha, el hueco en la chapa y la cara con un brillo apagado arriba. */
private fun DrawScope.goma(hundida: Boolean) {
    val d = density
    val radio = CornerRadius(7 * d)
    // El hueco de la chapa (siempre igual) y la sombra que echa la goma cuando sobresale.
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFF1A2F44), EsmalteLuz), Offset.Zero, Offset(size.width, size.height)),
        cornerRadius = radio,
    )
    drawRoundRect(Color(0xFF07090B), Offset(1.2f * d, 1.2f * d), Size(size.width - 2.4f * d, size.height - 2.4f * d), radio)
    val baja = if (hundida) 1.2f * d else 0f
    val cara = RoundRect(
        Rect(2.2f * d, 2f * d + baja, size.width - 2.2f * d, size.height - 2.6f * d + baja), radio,
    )
    if (!hundida) {
        drawRoundRect(Color.Black.copy(alpha = 0.6f), Offset(cara.left + 0.8f * d, cara.top + 1.5f * d), Size(cara.width, cara.height), radio)
    }
    val tono = if (hundida) listOf(Color(0xFF1C1E21), Color(0xFF111214)) else listOf(Color(0xFF3A3D42), Color(0xFF17181B))
    drawRoundRect(Brush.verticalGradient(tono, cara.top, cara.bottom), Offset(cara.left, cara.top), Size(cara.width, cara.height), radio)
    drawRoundRect(
        Brush.radialGradient(
            listOf(Color.White.copy(alpha = if (hundida) 0.03f else 0.09f), Color.Transparent),
            Offset(cara.left + cara.width * 0.3f, cara.top), cara.width * 0.7f,
        ),
        Offset(cara.left, cara.top), Size(cara.width, cara.height), radio,
    )
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = if (hundida) 0.06f else 0.22f), Color.Transparent), cara.top, cara.top + 6 * d),
        Offset(cara.left, cara.top), Size(cara.width, cara.height), radio, style = Stroke(1 * d),
    )
}

// ── Pulsadores de pie ────────────────────────────────────────────────────────────────────────────────────────

/** Pulsador de pie metálico: barra de luz roja encima, tuerca hexagonal, tapa torneada y el rótulo debajo. */
@Composable
private fun Pulsador(
    modifier: Modifier, rotulo: String, encendido: Boolean?, metal: ImageBitmap, descripcion: String, alPisar: () -> Unit,
) {
    val toque = remember { MutableInteractionSource() }
    val apretado by toque.collectIsPressedAsState()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // Sin estado propio (TEMA), la luz solo se enciende mientras se pisa.
        Canvas(Modifier.size(44.dp, 14.dp)) { barraDeLuz(encendido ?: apretado) }
        Spacer(Modifier.height(4.dp))
        Canvas(
            Modifier.size(88.dp)
                .clickable(toque, indication = null, role = Role.Button, onClick = alPisar)
                .semantics { contentDescription = descripcion },
        ) { pulsador(metal, apretado) }
        Text(rotulo, color = Tinta, fontFamily = Barlow, fontSize = 14.sp, letterSpacing = 4.sp, lineHeight = 17.sp)
    }
}

private fun DrawScope.barraDeLuz(encendida: Boolean) {
    val d = density
    val hueco = Rect(4 * d, 3 * d, size.width - 4 * d, size.height - 3 * d)
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFF16283A), EsmalteLuz), hueco.topLeft, hueco.bottomRight),
        hueco.topLeft, hueco.size, CornerRadius(2.5f * d),
    )
    val lente = hueco.deflate(1.3f * d)
    drawRoundRect(Color(0xFF07090B), lente.topLeft, lente.size, CornerRadius(1.5f * d))
    val vidrio = lente.deflate(0.8f * d)
    if (encendida) {
        halo(RojoSegmento.copy(alpha = 0.8f), 5 * d) { lienzo, p ->
            lienzo.drawRoundRect(vidrio.left, vidrio.top, vidrio.right, vidrio.bottom, 2 * d, 2 * d, p)
        }
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFFFFB3A3), RojoSegmento, Color(0xFFB81808)), vidrio.top, vidrio.bottom),
            vidrio.topLeft, vidrio.size, CornerRadius(1.2f * d),
        )
    } else {
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF5A1A12), Color(0xFF240805)), vidrio.top, vidrio.bottom),
            vidrio.topLeft, vidrio.size, CornerRadius(1.2f * d),
        )
    }
    drawLine(Color.White.copy(alpha = 0.45f), Offset(vidrio.left + 2 * d, vidrio.top + 1 * d), Offset(vidrio.left + vidrio.width * 0.45f, vidrio.top + 1 * d), 0.8f * d)
}

/** Tuerca hexagonal con caras que cogen más o menos luz según hacia dónde miran, arandela y tapa torneada. */
private fun DrawScope.pulsador(metal: ImageBitmap, apretado: Boolean) {
    val u = size.width / 88f
    val c = center
    drawCircle(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), c + Offset(4 * u, 6 * u), 42 * u),
        42 * u, c + Offset(4 * u, 6 * u),
    )
    fun vertice(k: Int, r: Float): Offset {
        val a = Math.toRadians(60.0 * k + 30)
        return c + Offset((r * cos(a)).toFloat(), (r * sin(a)).toFloat())
    }
    val exterior = 37 * u
    val interior = 32 * u
    // La cara plana de arriba de la tuerca.
    val cara = Path().apply {
        for (k in 0..5) vertice(k, interior).let { if (k == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) }
        close()
    }
    // Los chaflanes: cada uno mira a un lado, y la luz viene de arriba a la izquierda.
    for (k in 0..5) {
        val normal = Math.toRadians(60.0 * k + 60)
        val luz = (cos(normal - Math.toRadians(225.0)) * 0.5 + 0.5).toFloat()
        val chaflan = Path().apply {
            vertice(k, exterior).let { moveTo(it.x, it.y) }
            vertice(k + 1, exterior).let { lineTo(it.x, it.y) }
            vertice(k + 1, interior).let { lineTo(it.x, it.y) }
            vertice(k, interior).let { lineTo(it.x, it.y) }
            close()
        }
        drawPath(chaflan, lerp(Color(0xFF3B4046), Color(0xFFF2F5F8), luz))
    }
    drawPath(
        cara,
        Brush.linearGradient(listOf(Color(0xFFE4E8EC), Color(0xFF9DA4AC), Color(0xFF6B737C)), c - Offset(32 * u, 32 * u), c + Offset(32 * u, 32 * u)),
    )
    // Cepillado fino de la cara de la tuerca.
    for (k in -16..16) {
        val y = c.y + k * 2 * u
        drawLine(Color.White.copy(alpha = if (k % 2 == 0) 0.06f else 0.0f), Offset(c.x - 30 * u, y), Offset(c.x + 30 * u, y), 0.6f * u)
    }
    drawPath(cara, Color.Black.copy(alpha = 0.25f), style = Stroke(0.8f * u))
    // Arandela y vástago, y la tapa encima (más baja y oscura mientras se pisa).
    drawCircle(Color.Black.copy(alpha = 0.45f), 27.5f * u, c + Offset(1.2f * u, 2 * u))
    drawCircle(Brush.linearGradient(listOf(Color(0xFFF0F3F6), Color(0xFF545B63)), c - Offset(26 * u, 26 * u), c + Offset(26 * u, 26 * u)), 26.5f * u, c)
    drawCircle(Color(0xFF1B1E22), 24 * u, c)
    val r = if (apretado) 21.5f * u else 23 * u
    val tapa = if (apretado) c + Offset(0.5f * u, 0.8f * u) else c
    disco(metal, r, tapa)
    if (apretado) drawCircle(Color.Black.copy(alpha = 0.18f), r, tapa)
}
