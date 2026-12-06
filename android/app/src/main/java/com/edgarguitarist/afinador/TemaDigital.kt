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
                Pulsador(Modifier.weight(1f), t("ESCUCHA", "LISTEN"), ui.activo, metal,
                    if (ui.activo) t("Pausar la escucha", "Pause listening") else t("Reanudar la escucha", "Resume listening"), ui.alPausar)
                Pulsador(Modifier.weight(1f), t("TEMA", "THEME"), null, metal, t("Cambiar de tema", "Change theme"), ui.alCambiarTema)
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
        Text(t("AFINADOR", "TUNER"), color = Tinta, fontFamily = Barlow, fontSize = 25.sp, letterSpacing = 7.sp, lineHeight = 28.sp)
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(t("CROMÁTICO", "CHROMATIC"), color = TintaSuave, fontFamily = Barlow, fontSize = 11.sp, letterSpacing = 2.sp, lineHeight = 12.sp)
            Text("DIGITAL", color = TintaSuave, fontFamily = Barlow, fontSize = 11.sp, letterSpacing = 2.sp, lineHeight = 12.sp)
        }
    }
}

/** Debajo de la pantalla: las tres luces del modo y la calibración, que se toca para cambiarla. */
@Composable
private fun FilaModo(ui: Ui) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        for (modo in listOf("AUTO", t("FIJA", "LOCK"), t("LIBRE", "FREE"))) {
            Canvas(Modifier.size(12.dp)) { led(center, 3.5f.dp.toPx(), RojoSegmento, ui.modo.startsWith(modo)) }
            Text(
                modo, Modifier.padding(start = 3.dp, end = 10.dp),
                color = Tinta, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 1.5.sp,
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            t("LA = ${ui.a4} Hz", "A4 = ${ui.a4} Hz"),
            Modifier.clip(RoundedCornerShape(5.dp))
                .border(1.2.dp, Tinta, RoundedCornerShape(5.dp))
                .clickable(role = Role.Button, onClickLabel = t("Cambiar la calibración", "Change the calibration"), onClick = ui.alCalibrar)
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
            contentDescription = ui.desvio?.let { t("Desvío de ${it.roundToInt()} cents", "${it.roundToInt()} cents off") } ?: t("Sin señal", "No signal")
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

// ── Pantalla de matriz de puntos ─────────────────────────────────────────────────────────────────────────────

/** Letras de 5 × 7 puntos: legibles a cualquier tamaño, de la nota grande a las ventanitas de las perillas. */
private val MATRIZ: Map<Char, List<String>> = mapOf(
    // Con tilde: el acento arriba, una fila libre y la letra apretada en las cinco restantes.
    'Á' to "...#. ..... .###. #...# ##### #...# #...#", 'É' to "...#. ..... ##### #.... ####. #.... #####",
    'Í' to "...#. ..... .###. ..#.. ..#.. ..#.. .###.", 'Ó' to "...#. ..... .###. #...# #...# #...# .###.",
    'Ú' to "...#. ..... #...# #...# #...# #...# .###.", 'Ñ' to ".###. ..... #...# ##..# #.#.# #..## #...#",
    'A' to ".###. #...# #...# ##### #...# #...# #...#", 'B' to "####. #...# #...# ####. #...# #...# ####.",
    'C' to ".###. #...# #.... #.... #.... #...# .###.", 'D' to "###.. #..#. #...# #...# #...# #..#. ###..",
    'E' to "##### #.... #.... ####. #.... #.... #####", 'F' to "##### #.... #.... ####. #.... #.... #....",
    'G' to ".###. #...# #.... #.### #...# #...# .####", 'H' to "#...# #...# #...# ##### #...# #...# #...#",
    'I' to ".###. ..#.. ..#.. ..#.. ..#.. ..#.. .###.", 'J' to "..### ...#. ...#. ...#. ...#. #..#. .##..",
    'K' to "#...# #..#. #.#.. ##... #.#.. #..#. #...#", 'L' to "#.... #.... #.... #.... #.... #.... #####",
    'M' to "#...# ##.## #.#.# #.#.# #...# #...# #...#", 'N' to "#...# #...# ##..# #.#.# #..## #...# #...#",
    'O' to ".###. #...# #...# #...# #...# #...# .###.", 'P' to "####. #...# #...# ####. #.... #.... #....",
    'Q' to ".###. #...# #...# #...# #.#.# #..#. .##.#", 'R' to "####. #...# #...# ####. #.#.. #..#. #...#",
    'S' to ".#### #.... #.... .###. ....# ....# ####.", 'T' to "##### ..#.. ..#.. ..#.. ..#.. ..#.. ..#..",
    'U' to "#...# #...# #...# #...# #...# #...# .###.", 'V' to "#...# #...# #...# #...# #...# .#.#. ..#..",
    'W' to "#...# #...# #...# #.#.# #.#.# #.#.# .#.#.", 'X' to "#...# #...# .#.#. ..#.. .#.#. #...# #...#",
    'Y' to "#...# #...# .#.#. ..#.. ..#.. ..#.. ..#..", 'Z' to "##### ....# ...#. ..#.. .#... #.... #####",
    '0' to ".###. #...# #..## #.#.# ##..# #...# .###.", '1' to "..#.. .##.. ..#.. ..#.. ..#.. ..#.. .###.",
    '2' to ".###. #...# ....# ...#. ..#.. .#... #####", '3' to "##### ...#. ..#.. ...#. ....# #...# .###.",
    '4' to "...#. ..##. .#.#. #..#. ##### ...#. ...#.", '5' to "##### #.... ####. ....# ....# #...# .###.",
    '6' to "..##. .#... #.... ####. #...# #...# .###.", '7' to "##### ....# ...#. ..#.. .#... .#... .#...",
    '8' to ".###. #...# #...# .###. #...# #...# .###.", '9' to ".###. #...# #...# .#### ....# ...#. .##..",
    '-' to "..... ..... ..... ##### ..... ..... .....", '+' to "..... ..#.. ..#.. ##### ..#.. ..#.. .....",
    '#' to ".#.#. .#.#. ##### .#.#. ##### .#.#. .#.#.", '=' to "..... ..... ##### ..... ##### ..... .....",
    '¢' to "..... ..#.. .#### #.#.. #.#.. .#### ..#..", '/' to "....# ...#. ...#. ..#.. .#... .#... #....",
    '♭' to "#.... #.... #.... ####. #...# #..#. ###..", '▶' to "#.... ##... ###.. ####. ###.. ##... #....",
    '◀' to "....# ...## ..### .#### ..### ...## ....#", '●' to "..... .###. ##### ##### ##### .###. .....",
).mapValues { (_, filas) -> filas.split(' ') }

/** Las capas de la pantalla: puntos encendidos grandes y chicos (por el tamaño del halo), verdes y apagados. */
private class Capas(val umbral: Float) {
    val grande = Path()
    val chica = Path()
    val verde = Path()
    val apagada = Path()
}

/** Un carácter de 5 × 7 con la esquina en (x, y) y [paso] entre puntos; los puntos apagados se ven tenues. */
private fun Capas.caracter(c: Char, x: Float, y: Float, paso: Float, encendido: Boolean = true, color: Path? = null) {
    val filas = MATRIZ[c]
    val lado = paso * 0.84f
    val esquina = CornerRadius(lado * 0.32f)
    val luz = color ?: if (paso > umbral) grande else chica
    for (f in 0..6) for (k in 0..4) {
        val prendido = encendido && filas != null && filas[f][k] == '#'
        val x0 = x + k * paso + (paso - lado) / 2
        val y0 = y + f * paso + (paso - lado) / 2
        (if (prendido) luz else apagada).addRoundRect(RoundRect(x0, y0, x0 + lado, y0 + lado, esquina))
    }
}

/** Escribe [texto] desde (x, y): seis pasos por letra; el punto decimal ocupa solo dos. Devuelve el ancho. */
private fun Capas.texto(texto: String, x: Float, y: Float, paso: Float, encendido: Boolean = true): Float {
    var cx = x
    for (c in texto) {
        if (c == '.') {
            val lado = paso * 0.84f
            val x0 = cx + (paso - lado) / 2 - paso * 0.5f
            val y0 = y + 6 * paso + (paso - lado) / 2
            (if (encendido) (if (paso > umbral) grande else chica) else apagada)
                .addRoundRect(RoundRect(x0, y0, x0 + lado, y0 + lado, CornerRadius(lado * 0.32f)))
            cx += paso * 1.5f
            continue
        }
        caracter(c, cx, y, paso, encendido)
        cx += paso * 6
    }
    return cx - x - paso
}

/** Ancho de [n] letras con [paso] entre puntos. */
private fun anchoDe(n: Int, paso: Float) = paso * (6 * n - 1)

/** [texto] centrado en un campo fijo de [n] letras (los puntos apagados marcan el campo entero). */
private fun Capas.campo(texto: String, n: Int, centroX: Float, y: Float, paso: Float) {
    val t = texto.take(n)
    val relleno = n - t.length
    texto(" ".repeat(relleno / 2) + t + " ".repeat(relleno - relleno / 2), centroX - anchoDe(n, paso) / 2, y, paso)
}

/** Quita lo que la pantalla no sabe dibujar: tildes y el punto medio. */
private fun paraMatriz(s: String) = s.uppercase()
    .replace(" · ", " ").replace("·", " ")

/** Pinta las capas: los apagados casi invisibles, el halo de los encendidos y los puntos encendidos encima. */
private fun DrawScope.pintar(capas: Capas, color: Color = RojoSegmento) {
    drawPath(capas.apagada, color.copy(alpha = 0.085f))
    halo(color.copy(alpha = 0.8f), 8.dp.toPx()) { lienzo, p -> lienzo.drawPath(capas.grande.asAndroidPath(), p) }
    halo(color.copy(alpha = 0.7f), 2.5f.dp.toPx()) { lienzo, p -> lienzo.drawPath(capas.chica.asAndroidPath(), p) }
    halo(Verde.copy(alpha = 0.85f), 5.dp.toPx()) { lienzo, p -> lienzo.drawPath(capas.verde.asAndroidPath(), p) }
    drawPath(capas.grande, color)
    drawPath(capas.chica, color)
    drawPath(capas.verde, Verde)
    // Núcleo más caliente en los puntos grandes: el LED tira a naranja claro en el centro.
    drawPath(capas.grande, Color(0xFFFFB199).copy(alpha = 0.22f))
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

/** Reflejo del cristal y la sombra del marco sobre él: va encima de los puntos. */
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
            listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.012f)),
            cristal.topLeft, Offset(cristal.left + cristal.width * 0.5f, cristal.bottom),
        ),
    )
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent), cristal.top, cristal.top + 6 * density),
        cristal.topLeft, Size(cristal.width, 6 * density), CornerRadius(radio * 0.4f),
    )
}

/**
 * La pantalla principal. Arriba, el modo y la frecuencia; en medio, la nota grande con el sostenido y la octava al lado
 * y, a la derecha, los cents con su indicador (♭▶ grave · ● afinada · ◀♯ aguda); abajo, qué hacer con la clavija.
 */
@Composable
private fun PantallaSegmentos(modifier: Modifier, ui: Ui) {
    val lectura = ui.lectura
    Box(
        modifier.semantics {
            contentDescription = lectura?.let { t("Nota ${it.nota}, ${ui.mensaje}", "Note ${it.nota}, ${ui.mensaje}") } ?: ui.mensaje
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radio = 10.dp.toPx()
            val cristal = ventana(radio, 8.dp.toPx())
            val capas = Capas(5.dp.toPx())
            val margen = 12.dp.toPx()
            val izq = cristal.left + margen
            val der = cristal.right - margen
            // Las filas de texto: 16 letras de ancho como mucho, sin pasar de 2,4 dp entre puntos.
            val pChico = minOf(2.4f.dp.toPx(), (der - izq) / (6 * 16 - 1))
            val alto = 7 * pChico

            // Arriba: el modo a la izquierda y la frecuencia a la derecha, en campos fijos.
            val arriba = cristal.top + margen
            capas.texto(paraMatriz(ui.modo).padEnd(7), izq, arriba, pChico)
            val hz = lectura?.let { "%.1fHZ".format(java.util.Locale.ROOT, it.freq) } ?: ""
            // Siete letras y el punto decimal; sin lectura, las siete celdas apagadas pegadas a la derecha.
            if (hz.isEmpty()) capas.texto(" ".repeat(7), der - anchoDe(7, pChico), arriba, pChico)
            else capas.texto(hz.padStart(8), der - (anchoDe(7, pChico) + pChico * 1.5f), arriba, pChico)

            // Abajo: el mensaje, centrado en 16 letras.
            val abajo = cristal.bottom - margen - alto
            if (ui.aviso.isEmpty()) capas.campo(paraMatriz(ui.mensaje), 16, (izq + der) / 2, abajo, pChico)

            // En medio. En pasos de la nota: nota 5, hueco 1,2, columna 2,1, hueco 1,5, cents 8,5 = 18,3 de ancho y 7 de alto.
            val hueco = 14.dp.toPx()
            val zonaArriba = arriba + alto + hueco
            val zonaAlto = abajo - hueco - zonaArriba
            val p = minOf(zonaAlto / 7, (der - izq) / 18.3f)
            val y = zonaArriba + (zonaAlto - 7 * p) / 2
            val x = (izq + der) / 2 - 18.3f * p / 2
            val nota = lectura?.nota
            if (nota != null) capas.caracter(nota.first(), x, y, p) else capas.caracter('-', x, y, p, encendido = ui.activo)
            // Sostenido arriba y octava abajo, en letra de 0,42 de la nota.
            val pCol = p * 0.42f
            val xCol = x + 6.2f * p
            capas.caracter('#', xCol, y, pCol, encendido = nota?.contains('#') == true)
            capas.caracter(nota?.lastOrNull()?.takeIf { it.isDigit() } ?: ' ', xCol, y + 7 * p - 7 * pCol, pCol)

            // Los cents, con su signo, en letra de media nota; debajo, el indicador.
            val pCents = p * 0.5f
            val xCents = x + 9.8f * p
            val cents = lectura?.cents?.roundToInt()?.coerceIn(-99, 99)
            val textoCents = cents?.let { (if (it < 0) "-" else "+") + abs(it) } ?: ""
            capas.texto(textoCents.padStart(3), xCents, y, pCents)
            val d = ui.desvio
            val grave = d != null && d < -CENTS_AFINADA
            val aguda = d != null && d > CENTS_AFINADA
            val pFlecha = anchoDe(3, pCents) / 29
            val yFlecha = y + 7 * p - 7 * pFlecha
            capas.caracter('♭', xCents, yFlecha, pFlecha, encendido = grave)
            capas.caracter('▶', xCents + 6 * pFlecha, yFlecha, pFlecha, encendido = grave)
            capas.caracter('●', xCents + 12 * pFlecha, yFlecha, pFlecha, encendido = ui.afinada, color = capas.verde)
            capas.caracter('◀', xCents + 18 * pFlecha, yFlecha, pFlecha, encendido = aguda)
            capas.caracter('#', xCents + 24 * pFlecha, yFlecha, pFlecha, encendido = aguda)

            pintar(capas)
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
            val texto = paraMatriz(selector.etiqueta)
            Canvas(Modifier.fillMaxSize()) {
                val cristal = ventana(5.dp.toPx(), 4.dp.toPx())
                val paso = minOf(2.2f.dp.toPx(), (cristal.height - 6.dp.toPx()) / 7, (cristal.width - 8.dp.toPx()) / (6 * 16 - 1))
                val capas = Capas(5.dp.toPx())
                capas.campo(texto, 16, cristal.center.x, cristal.center.y - 3.5f * paso, paso)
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
            contentDescription = t("Cuerda ${tecla.numero}, ${tecla.completa}", "String ${tecla.numero}, ${tecla.completa}") +
                (if (tecla.afinada) t(", afinada", ", in tune") else "") + (if (tecla.fijada) t(", fijada", ", locked") else "")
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
