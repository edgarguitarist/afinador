package com.edgarguitarist.afinador

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Tema «Amplificador»: el frontal de un amplificador de válvulas. Mueble de tolex negro con cantoneras, rejilla de
// tela trigo con la placa del rótulo, medidor de aguja retroiluminado con su ventanilla de nota, y un panel de
// aluminio cepillado con perillas de pico de pollo, piloto de joya, pulsadores de cuerda y palanca de escucha.
// La luz viene siempre de arriba a la izquierda: las sombras caen abajo a la derecha y los brillos no giran.

/** Caligráfica de la placa (Damion, licencia OFL). */
private val Damion = FontFamily(Font(R.font.damion))

/** Serigrafía negra sobre el aluminio. */
private val Tinta = Color(0xFF17140F)
private val TintaRoja = Color(0xFFB3261E)

/** Cromo: claro arriba a la izquierda, con la banda oscura del reflejo del horizonte y un rebote abajo. */
private val CROMO = listOf(Color(0xFFFDFDFB), Color(0xFFC9CBCD), Color(0xFF5E6266), Color(0xFFA9ADB1), Color(0xFF3A3D40))

/** Aguja en reposo: un poco más allá del −50, contra su tope, como un medidor apagado. */
private const val REPOSO = -58f

/** Media apertura de la escala del medidor, en grados, para ±50 cents. */
private const val ARCO = 46f

@Composable
fun TemaAmpli(ui: Ui) {
    val tolex = ImageBitmap.imageResource(R.drawable.ampli_tolex)
    val piel = remember(tolex) { ShaderBrush(ImageShader(tolex, TileMode.Repeated, TileMode.Repeated)) }
    Box(Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(6.dp)) {
        Box(Modifier.fillMaxSize().drawBehind { mueble(piel) })
        Column(
            Modifier.fillMaxSize().padding(horizontal = 15.dp, vertical = 17.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Rejilla(Modifier.weight(1f).fillMaxWidth(), ui)
            PanelDeControl(Modifier.fillMaxWidth(), ui)
        }
        for ((alineado, sx, sy) in listOf(
            Triple(Alignment.TopStart, 1f, 1f), Triple(Alignment.TopEnd, -1f, 1f),
            Triple(Alignment.BottomStart, 1f, -1f), Triple(Alignment.BottomEnd, -1f, -1f),
        )) {
            Canvas(Modifier.size(36.dp).align(alineado)) { cantonera(sx, sy) }
        }
    }
}

/** El mueble: tolex en mosaico, cantos redondeados (claros hacia la luz, oscuros al otro lado) y una leve viñeta. */
private fun DrawScope.mueble(piel: Brush) {
    val r = CornerRadius(18.dp.toPx())
    drawRoundRect(Color.Black, topLeft = Offset(2.dp.toPx(), 4.dp.toPx()), cornerRadius = r, alpha = 0.6f)
    drawRoundRect(piel, cornerRadius = r)
    drawRoundRect(
        Brush.radialGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)),
            center + Offset(-size.width * 0.15f, -size.height * 0.2f), size.maxDimension * 0.75f,
        ),
        cornerRadius = r,
    )
    // El canto curvo del mueble: varias pasadas finas que se apagan hacia dentro
    for (k in 0 until 5) {
        val d = (k * 1.4f + 0.7f).dp.toPx()
        val a = 0.22f * (1 - k / 5f)
        drawRoundRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = a), Color.White.copy(alpha = a * 0.2f), Color.Black.copy(alpha = a * 2.2f)),
                Offset.Zero, Offset(size.width, size.height),
            ),
            topLeft = Offset(d, d), size = Size(size.width - 2 * d, size.height - 2 * d),
            cornerRadius = CornerRadius(r.x - d), style = Stroke(1.4f.dp.toPx()),
        )
    }
}

/**
 * Cantonera cromada para la esquina indicada por [sx], [sy] (1 = izquierda/arriba, −1 = derecha/abajo): un cuarto
 * de disco abombado que abraza el canto, con su remache. Los degradados son de pantalla, no de la pieza, para que
 * la luz caiga igual en las cuatro.
 */
private fun DrawScope.cantonera(sx: Float, sy: Float) {
    val l = size.width
    val rc = 18.dp.toPx()
    val ox = if (sx > 0) 0f else l
    val oy = if (sy > 0) 0f else l
    fun p(x: Float, y: Float) = Offset(ox + sx * x, oy + sy * y)
    val forma = Path().apply {
        p(0f, l).let { moveTo(it.x, it.y) }
        p(0f, rc).let { lineTo(it.x, it.y) }
        val c1 = p(0f, rc * 0.45f); val c2 = p(rc * 0.45f, 0f); val f = p(rc, 0f)
        cubicTo(c1.x, c1.y, c2.x, c2.y, f.x, f.y)
        p(l, 0f).let { lineTo(it.x, it.y) }
        val d1 = p(l, l * 0.56f); val d2 = p(l * 0.56f, l); val g = p(0f, l)
        cubicTo(d1.x, d1.y, d2.x, d2.y, g.x, g.y)
        close()
    }
    translate(1.5f.dp.toPx(), 2.5f.dp.toPx()) { drawPath(forma, Color.Black.copy(alpha = 0.55f)) }
    drawPath(forma, Brush.linearGradient(CROMO, Offset.Zero, Offset(l, l)))
    // Abombado: un brillo amplio cerca de la esquina iluminada y oscuro hacia el borde curvo
    drawPath(
        forma,
        Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.55f), Color.Transparent, Color.Black.copy(alpha = 0.35f)),
            p(l * 0.3f, l * 0.3f) + Offset(-l * 0.08f, -l * 0.08f), l * 0.8f,
        ),
    )
    drawPath(forma, Color.Black.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
    // Remache
    val c = p(l * 0.36f, l * 0.36f)
    val rr = 3.6f.dp.toPx()
    drawCircle(Color.Black.copy(alpha = 0.45f), rr, c + Offset(0.8f.dp.toPx(), 1.2f.dp.toPx()))
    drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF9EA2A6), Color(0xFF34373A)), c + Offset(-rr * 0.4f, -rr * 0.45f), rr * 1.6f), rr, c)
}

/** La rejilla: tela en mosaico hundida tras el marco, con su ribete, la placa, el medidor y la ventanilla. */
@Composable
private fun Rejilla(modifier: Modifier, ui: Ui) {
    val tela = ImageBitmap.imageResource(R.drawable.ampli_rejilla)
    val trama = remember(tela) { ShaderBrush(ImageShader(tela, TileMode.Repeated, TileMode.Repeated)) }
    Column(
        modifier.drawBehind { telaDeRejilla(trama) }.padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Placa(ui.alCambiarTema)
        Medidor(Modifier.fillMaxWidth().aspectRatio(1.95f), ui)
        Ventanilla(Modifier.weight(1f).fillMaxWidth(), ui)
        if (ui.aviso.isNotEmpty()) {
            Text(
                ui.aviso,
                Modifier.fillMaxWidth().background(Color(0xFF8E1A14), RoundedCornerShape(3.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                color = Hueso, fontFamily = Barlow, fontSize = 13.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

private fun DrawScope.telaDeRejilla(trama: Brush) {
    val r = CornerRadius(12.dp.toPx())
    val marco = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }
    clipPath(marco) {
        drawRect(trama)
        // La tela está tensada sobre el bafle: un poco más clara arriba a la izquierda
        drawRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.07f), Color.Transparent, Color.Black.copy(alpha = 0.3f)),
                Offset.Zero, Offset(size.width, size.height),
            ),
        )
        // Sombra del marco del mueble sobre la tela, arriba y a la izquierda
        val s = 14.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), 0f, s))
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), 0f, s * 0.8f))
    }
    // Ribete: un cordón crema redondo entre el tolex y la tela
    val g = 3.dp.toPx()
    drawRoundRect(Color.Black.copy(alpha = 0.7f), cornerRadius = r, style = Stroke(g * 2))
    drawRoundRect(
        Brush.linearGradient(
            listOf(Color(0xFFFFF6DC), Color(0xFFD8C79F), Color(0xFF8A7650), Color(0xFF4D3F24)),
            Offset.Zero, Offset(size.width, size.height),
        ),
        topLeft = Offset(g * 0.1f, g * 0.1f), size = Size(size.width - g * 0.2f, size.height - g * 0.2f),
        cornerRadius = r, style = Stroke(g),
    )
    drawRoundRect(
        Color.White.copy(alpha = 0.45f), topLeft = Offset(-g * 0.25f, -g * 0.25f), size = Size(size.width, size.height),
        cornerRadius = r, style = Stroke(g * 0.35f),
    )
}

/** La placa del rótulo: chapa negra con marco cromado, dos remaches y la palabra en letra cromada en relieve. */
@Composable
private fun Placa(alTocar: () -> Unit) {
    val metal = metalTorneado()
    val letra = with(LocalDensity.current) { 42.dp.toSp() }
    val sombra = with(LocalDensity.current) { 3.dp.toPx() }
    val forma = RoundedCornerShape(30.dp)
    Box(
        Modifier.size(236.dp, 60.dp)
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(Color.Black.copy(alpha = 0.5f), topLeft = Offset(2.dp.toPx(), 4.dp.toPx()), cornerRadius = r)
                drawRoundRect(Brush.linearGradient(CROMO, Offset(0f, 0f), Offset(size.height * 1.2f, size.height * 1.6f), TileMode.Mirror), cornerRadius = r)
                val b = 4.dp.toPx()
                val cara = Size(size.width - 2 * b, size.height - 2 * b)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF2E2A26), Color(0xFF0C0B0A), Color(0xFF17140F))),
                    topLeft = Offset(b, b), size = cara, cornerRadius = CornerRadius(r.x - b),
                )
                // Canto interior: la cara está un poco hundida en el marco
                drawRoundRect(
                    Brush.linearGradient(listOf(Color.Black, Color.Transparent, Color.White.copy(alpha = 0.35f)), Offset.Zero, Offset(size.width, size.height)),
                    topLeft = Offset(b, b), size = cara, cornerRadius = CornerRadius(r.x - b), style = Stroke(1.5f.dp.toPx()),
                )
                // Filete dorado interior
                val f = b + 4.dp.toPx()
                drawRoundRect(
                    Color(0xFFB8975A), topLeft = Offset(f, f), size = Size(size.width - 2 * f, size.height - 2 * f),
                    cornerRadius = CornerRadius(r.x - f), style = Stroke(0.8f.dp.toPx()), alpha = 0.7f,
                )
                for (x in listOf(19.dp.toPx(), size.width - 19.dp.toPx())) {
                    drawCircle(Color.Black.copy(alpha = 0.6f), 4.dp.toPx(), Offset(x + 0.6f.dp.toPx(), center.y + 1.dp.toPx()))
                    disco(metal, 3.6f.dp.toPx(), Offset(x, center.y))
                }
            }
            .clip(forma)
            .clickable(role = Role.Button, onClickLabel = "Cambiar de tema", onClick = alTocar)
            .semantics { contentDescription = "Afinador. Cambiar de tema" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Afinador",
            Modifier.offset(y = (-3).dp),
            style = TextStyle(
                fontFamily = Damion, fontSize = letra, lineHeight = letra,
                brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFE9E4D8), Color(0xFF8D8F93), Color(0xFFDADCDE), Color(0xFFFFFFFF))),
                shadow = Shadow(Color.Black, Offset(sombra * 0.5f, sombra * 0.8f), sombra),
            ),
        )
    }
}

/** El medidor de aguja: bisel cromado, cara crema retroiluminada, escala de ±50 cents y aguja con su sombra. */
@Composable
private fun Medidor(modifier: Modifier, ui: Ui) {
    val objetivo = ui.lectura?.aguja?.toFloat()?.coerceIn(-50f, 50f) ?: REPOSO
    val aguja by animateFloatAsState(objetivo, spring(dampingRatio = 0.62f, stiffness = 220f), label = "aguja")
    val lampara by animateFloatAsState(if (ui.activo) 1f else 0f, tween(700), label = "lampara")
    val letras = rememberTextMeasurer()
    Canvas(
        modifier.semantics {
            contentDescription = ui.desvio?.let { "Medidor: desvío de ${it.roundToInt()} cents" } ?: "Medidor sin señal"
        },
    ) { dibujarMedidor(aguja, lampara, letras) }
}

private fun DrawScope.dibujarMedidor(aguja: Float, lampara: Float, letras: TextMeasurer) {
    val r = CornerRadius(12.dp.toPx())
    drawRoundRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(4.dp.toPx(), 7.dp.toPx()), cornerRadius = r)
    drawRoundRect(Color.Black.copy(alpha = 0.45f), topLeft = Offset(2.dp.toPx(), 3.5f.dp.toPx()), cornerRadius = r)
    drawRoundRect(Brush.linearGradient(CROMO, Offset.Zero, Offset(size.width * 0.35f, size.height * 1.1f), TileMode.Mirror), cornerRadius = r)
    drawRoundRect(Color.Black.copy(alpha = 0.55f), cornerRadius = r, style = Stroke(1.dp.toPx()))
    val b = 8.dp.toPx()
    val cara = Rect(b, b, size.width - b, size.height - b)
    // Labio del bisel: hunde la cara (oscuro arriba a la izquierda, claro abajo a la derecha)
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFF1A1B1C), Color(0xFF6A6D70), Color(0xFFE8E9EA)), cara.topLeft, cara.bottomRight),
        topLeft = cara.topLeft - Offset(2.dp.toPx(), 2.dp.toPx()), size = Size(cara.width + 4.dp.toPx(), cara.height + 4.dp.toPx()),
        cornerRadius = CornerRadius(7.dp.toPx()),
    )
    val recorte = Path().apply { addRoundRect(RoundRect(cara, CornerRadius(5.dp.toPx()))) }
    clipPath(recorte) {
        // Cara crema con la lámpara detrás, abajo al centro; sin escucha, la lámpara se apaga
        val pivote = Offset(cara.center.x, cara.bottom + cara.height * 0.42f)
        drawRect(
            Brush.radialGradient(
                listOf(
                    lerp(Color(0xFFADA48F), Color(0xFFFFF6DE), lampara),
                    lerp(Color(0xFF999079), Color(0xFFF3E2B8), lampara),
                    lerp(Color(0xFF7B735F), Color(0xFFD2B57A), lampara),
                ),
                Offset(cara.center.x, cara.bottom - cara.height * 0.15f), cara.width * 0.72f,
            ),
            cara.topLeft, cara.size,
        )
        val radio = cara.height * 1.17f
        fun punto(cents: Float, rr: Float): Offset {
            val a = Math.toRadians((cents / 50f * ARCO).toDouble())
            return Offset(pivote.x + rr * sin(a).toFloat(), pivote.y - rr * cos(a).toFloat())
        }
        fun arco(desde: Float, hasta: Float, rr: Float, color: Color, grosor: Float) = drawArc(
            color, -90f + desde / 50f * ARCO, (hasta - desde) / 50f * ARCO, false,
            pivote - Offset(rr, rr), Size(rr * 2, rr * 2), style = Stroke(grosor),
        )
        // Zonas impresas: verde de afinada en el centro, rojo en los extremos
        arco(-CENTS_AFINADA.toFloat(), CENTS_AFINADA.toFloat(), radio - 4.dp.toPx(), Color(0xFF1F8F45), 8.dp.toPx())
        arco(-50f, -25f, radio + 3.5f.dp.toPx(), TintaRoja, 3.dp.toPx())
        arco(25f, 50f, radio + 3.5f.dp.toPx(), TintaRoja, 3.dp.toPx())
        arco(-50f, 50f, radio, Tinta, 1.2f.dp.toPx())
        for (c in -50..50 step 2) {
            val mayor = c % 10 == 0
            val largo = if (c == 0) 15.dp.toPx() else if (mayor) 11.dp.toPx() else 6.dp.toPx()
            drawLine(Tinta, punto(c.toFloat(), radio - largo), punto(c.toFloat(), radio), (if (mayor) 1.6f else 1f).dp.toPx())
        }
        val estilo = TextStyle(color = Tinta, fontFamily = Barlow, fontSize = 12.dp.toSp())
        for (c in -50..50 step 10) {
            val t = letras.measure(abs(c).toString(), if (abs(c) >= 30) estilo.copy(color = TintaRoja) else estilo)
            drawText(t, topLeft = punto(c.toFloat(), radio + 12.dp.toPx()) - Offset(t.size.width / 2f, t.size.height / 2f))
        }
        val signos = TextStyle(color = Tinta, fontSize = 22.dp.toSp())
        letras.measure("♭", signos).let { drawText(it, topLeft = Offset(cara.left + 12.dp.toPx(), cara.top + 6.dp.toPx())) }
        letras.measure("♯", signos).let { drawText(it, topLeft = Offset(cara.right - 12.dp.toPx() - it.size.width, cara.top + 6.dp.toPx())) }
        letras.measure("CENTS", estilo.copy(fontSize = 11.dp.toSp(), letterSpacing = 3.dp.toSp())).let {
            drawText(it, topLeft = Offset(cara.center.x - it.size.width / 2f, punto(0f, radio * 0.66f).y))
        }
        // Tope de la aguja
        drawCircle(Color(0xFF3A3530), 2.dp.toPx(), punto(-56f, radio - 8.dp.toPx()))

        // Aguja: sombra sobre la cara (abajo a la derecha) y la aguja fina con su punta roja
        val punta = punto(aguja, radio + 5.dp.toPx())
        val sombra = Offset(2.5f.dp.toPx(), 4.dp.toPx())
        drawLine(Color.Black.copy(alpha = 0.18f), pivote + sombra, punta + sombra, 3.dp.toPx(), StrokeCap.Round)
        drawLine(Color(0xFF15110D), pivote, punta, 1.7f.dp.toPx(), StrokeCap.Round)
        drawLine(Color(0xFFD02A1E), punto(aguja, radio - 16.dp.toPx()), punta, 1.9f.dp.toPx(), StrokeCap.Round)

        // Tapa de baquelita que oculta el eje
        val tapa = cara.height * 0.62f
        drawCircle(Color.Black.copy(alpha = 0.35f), tapa + 3.dp.toPx(), pivote + Offset(0f, -1.dp.toPx()))
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF4A4440), Color(0xFF1A1715), Color(0xFF0A0908)), pivote - Offset(tapa * 0.3f, tapa * 0.8f), tapa * 1.3f),
            tapa, pivote,
        )
        drawCircle(Color.White.copy(alpha = 0.25f), tapa, pivote, style = Stroke(1.dp.toPx()))

        // Sombra del bisel sobre la cara y reflejo del cristal
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), cara.top, cara.top + 12.dp.toPx()))
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.3f), Color.Transparent), cara.left, cara.left + 10.dp.toPx()))
        drawRect(
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.32f), 0.38f to Color.White.copy(alpha = 0.06f), 0.381f to Color.Transparent,
                start = cara.topLeft, end = Offset(cara.left + cara.width * 0.55f, cara.bottom),
            ),
            cara.topLeft, cara.size,
        )
    }
}

/** La ventanilla de la nota: cristal ahumado con bisel cromado; dentro, modo y frecuencia, la nota y el consejo. */
@Composable
private fun Ventanilla(modifier: Modifier, ui: Ui) {
    val lectura = ui.lectura
    val luz = if (ui.afinada) Verde else Ambar
    val apagada = AmbarApagado.copy(alpha = 0.9f)
    val brillo = with(LocalDensity.current) { 16.dp.toPx() }
    BoxWithConstraints(
        modifier
            .drawBehind {
                val r = CornerRadius(10.dp.toPx())
                drawRoundRect(Color.Black.copy(alpha = 0.45f), topLeft = Offset(2.dp.toPx(), 4.dp.toPx()), cornerRadius = r)
                drawRoundRect(Brush.linearGradient(CROMO, Offset.Zero, Offset(size.width * 0.3f, size.height * 1.2f), TileMode.Mirror), cornerRadius = r)
                drawRoundRect(Color.Black.copy(alpha = 0.55f), cornerRadius = r, style = Stroke(1.dp.toPx()))
                val b = 6.dp.toPx()
                drawRoundRect(
                    Brush.radialGradient(
                        listOf(if (ui.activo) Color(0xFF2B1A05) else Color(0xFF15100A), Color(0xFF0B0704)),
                        center, size.maxDimension * 0.6f,
                    ),
                    topLeft = Offset(b, b), size = Size(size.width - 2 * b, size.height - 2 * b), cornerRadius = CornerRadius(5.dp.toPx()),
                )
            }
            .drawWithContent {
                drawContent()
                val b = 6.dp.toPx()
                val cara = Rect(b, b, size.width - b, size.height - b)
                clipPath(Path().apply { addRoundRect(RoundRect(cara, CornerRadius(5.dp.toPx()))) }) {
                    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), cara.top, cara.top + 12.dp.toPx()))
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.White.copy(alpha = 0.13f), 0.42f to Color.White.copy(alpha = 0.03f), 0.421f to Color.Transparent,
                            start = cara.topLeft, end = Offset(cara.left + cara.width * 0.6f, cara.bottom),
                        ),
                    )
                }
            }
            .padding(6.dp),
    ) {
        // Lo fijo: dos renglones de 14 sp (con la letra del sistema al 110 %) y los márgenes; el resto es la nota.
        val densidad = LocalDensity.current
        val notaDp = minOf((maxHeight.value - 66) / 1.32f, (maxWidth.value - 30) / 1.9f).coerceIn(30f, 118f)
        val notaSp = with(densidad) { notaDp.dp.toSp() }
        val texto = if (ui.activo) Ambar else apagada
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(ui.modo, color = texto, fontFamily = Mono, fontSize = 14.sp, letterSpacing = 1.sp)
                Text(lectura?.let { "%.1f Hz".format(it.freq) } ?: "", color = texto, fontFamily = Mono, fontSize = 14.sp)
            }
            Text(
                buildAnnotatedString {
                    val nota = lectura?.nota ?: "--"
                    append(nota.trimEnd { it.isDigit() })
                    withStyle(SpanStyle(fontSize = notaSp * 0.4f)) { append(nota.takeLastWhile { it.isDigit() }) }
                },
                Modifier.fillMaxWidth(),
                color = if (lectura == null) apagada else luz,
                fontFamily = Bungee, fontSize = notaSp, lineHeight = notaSp, textAlign = TextAlign.Center, maxLines = 1,
                style = if (lectura == null) TextStyle.Default else TextStyle(shadow = Shadow(luz, Offset.Zero, brillo)),
            )
            Text(
                ui.mensaje, Modifier.fillMaxWidth(),
                color = if (!ui.activo) Ambar.copy(alpha = 0.55f) else if (ui.afinada) Verde else Ambar,
                fontFamily = Mono, fontSize = 14.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow((if (ui.afinada) Verde else Ambar).copy(alpha = if (ui.activo) 0.8f else 0f), Offset.Zero, brillo * 0.5f)),
            )
        }
    }
}

/** El panel de aluminio cepillado atornillado al mueble: perillas, piloto, palanca, pulsadores y calibración. */
@Composable
private fun PanelDeControl(modifier: Modifier, ui: Ui) {
    val aluminio = ImageBitmap.imageResource(R.drawable.ampli_aluminio)
    val metal = metalTorneado()
    Column(
        modifier.drawBehind { chapa(aluminio, metal) }.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            PerillaAmpli(Modifier.weight(1f), ui.instrumento)
            PerillaAmpli(Modifier.weight(1f), ui.afinacion)
            Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Piloto(ui.activo)
                Palanca(ui.activo, ui.alPausar)
            }
        }
        // La fila de pulsadores ocupa siempre su sitio: en LIBRE queda vacía y nada se recoloca.
        BoxWithConstraints(Modifier.fillMaxWidth().height(62.dp)) {
            val ancho = (maxWidth - 7.dp * 5) / 6
            val luz = parpadeo(450)
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
                ui.teclas.forEachIndexed { i, tecla -> Pulsador(Modifier.width(ancho), tecla, luz) { ui.alFijar(i) } }
            }
        }
        Row(
            Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(4.dp))
                .clickable(role = Role.Button, onClickLabel = "Cambiar la calibración", onClick = ui.alCalibrar)
                .semantics { contentDescription = "Calibración: LA = ${ui.a4} hercios" }
                .padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("CALIBRACIÓN", color = Tinta, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 2.sp)
            Text(
                "LA = ${ui.a4} Hz",
                Modifier.background(Color(0xFF15130F), RoundedCornerShape(3.dp)).padding(horizontal = 8.dp, vertical = 1.dp),
                color = Hueso, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.sp,
            )
        }
    }
}

private fun DrawScope.chapa(aluminio: ImageBitmap, metal: ImageBitmap) {
    val r = CornerRadius(7.dp.toPx())
    drawRoundRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(4.dp.toPx(), 7.dp.toPx()), cornerRadius = r)
    drawRoundRect(Color.Black.copy(alpha = 0.5f), topLeft = Offset(1.5f.dp.toPx(), 3.dp.toPx()), cornerRadius = r)
    clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }) {
        drawImage(aluminio, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.High)
        drawRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.22f)),
                Offset.Zero, Offset(size.width, size.height),
            ),
        )
    }
    // Canto biselado: claro arriba a la izquierda, oscuro abajo a la derecha
    drawRoundRect(
        Brush.linearGradient(listOf(Color.White, Color(0xFF9A9DA0), Color(0xFF2E3033)), Offset.Zero, Offset(size.width * 0.25f, size.height)),
        cornerRadius = r, style = Stroke(1.6f.dp.toPx()),
    )
    val m = 9.dp.toPx()
    for ((x, y, giro) in listOf(Triple(m, m, 30f), Triple(size.width - m, m, -55f), Triple(m, size.height - m, 80f), Triple(size.width - m, size.height - m, 10f))) {
        tornillo(metal, Offset(x, y), giro)
    }
}

/** Tornillo de cabeza ranurada embutido en el panel. */
private fun DrawScope.tornillo(metal: ImageBitmap, c: Offset, giro: Float) {
    val rr = 4.5f.dp.toPx()
    drawCircle(Color.Black.copy(alpha = 0.5f), rr + 0.8f.dp.toPx(), c + Offset(0.4f.dp.toPx(), 0.8f.dp.toPx()))
    disco(metal, rr, c)
    rotate(giro, c) {
        val x0 = rr * 0.8f
        drawLine(Color.White.copy(alpha = 0.6f), c + Offset(-x0, 0.9f.dp.toPx()), c + Offset(x0, 0.9f.dp.toPx()), 1.dp.toPx())
        drawLine(Color(0xFF1C1C1A), c + Offset(-x0, 0f), c + Offset(x0, 0f), 1.5f.dp.toPx())
    }
}

/** Perilla de pico de pollo con su escala numerada serigrafiada y el valor elegido en una plaquita. */
@Composable
private fun PerillaAmpli(modifier: Modifier, selector: Selector) {
    val giro = rememberGiro(selector)
    val letras = rememberTextMeasurer()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(selector.titulo, color = Tinta, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 2.sp)
        Canvas(Modifier.size(106.dp).then(giro.gestos)) {
            val u = size.width / 106f
            val estilo = TextStyle(color = Tinta, fontFamily = Barlow, fontSize = (11 * u).toSp())
            for (i in 0 until giro.posiciones) {
                val a = Math.toRadians(giro.anguloDe(i).toDouble())
                val s = sin(a).toFloat()
                val c = cos(a).toFloat()
                val elegida = i == selector.elegida
                val tinta = if (elegida) TintaRoja else Tinta
                drawLine(tinta, center + Offset(37 * u * s, -37 * u * c), center + Offset(41.5f * u * s, -41.5f * u * c), (if (elegida) 2.2f else 1.4f) * u)
                val t = letras.measure("${i + 1}", estilo.copy(color = tinta))
                drawText(t, topLeft = center + Offset(47.5f * u * s, -47.5f * u * c) - Offset(t.size.width / 2f, t.size.height / 2f))
            }
            picoDePollo(giro.grados, u)
        }
        Text(
            selector.etiqueta,
            Modifier.fillMaxWidth().padding(horizontal = 3.dp)
                .background(Color(0xFF15130F), RoundedCornerShape(3.dp)).padding(vertical = 2.dp),
            color = Hueso, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 0.5.sp,
            textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
        )
    }
}

/**
 * La perilla: una falda redonda de baquelita y encima el pico, que es lo que gira, con su filete blanco. El contorno
 * se calcula ya girado (en vez de girar el lienzo) para que brillos y sombras sigan viniendo de arriba a la izquierda.
 */
private fun DrawScope.picoDePollo(grados: Float, u: Float) {
    val a = Math.toRadians(grados.toDouble())
    val ca = cos(a).toFloat()
    val sa = sin(a).toFloat()
    fun q(x: Float, y: Float) = Offset(center.x + (x * ca - y * sa) * u, center.y + (x * sa + y * ca) * u)
    fun pico(escala: Float) = Path().apply {
        fun m(x: Float, y: Float) = q(x * escala, y * escala)
        m(0f, -36f).let { moveTo(it.x, it.y) }
        listOf(
            listOf(5f, -30f, 13f, -8f, 13f, 5f), listOf(13f, 19f, 7f, 25f, 0f, 25f),
            listOf(-7f, 25f, -13f, 19f, -13f, 5f), listOf(-13f, -8f, -5f, -30f, 0f, -36f),
        ).forEach { k ->
            val p1 = m(k[0], k[1]); val p2 = m(k[2], k[3]); val p3 = m(k[4], k[5])
            cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
        }
        close()
    }
    val luz = center + Offset(-10 * u, -14 * u)
    // Falda
    drawCircle(Color.Black.copy(alpha = 0.4f), 24 * u, center + Offset(2.5f * u, 4 * u))
    drawCircle(Brush.radialGradient(listOf(Color(0xFF3C3835), Color(0xFF121110), Color(0xFF050505)), luz, 34 * u), 23 * u)
    drawCircle(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.6f)), center - Offset(23 * u, 23 * u), center + Offset(23 * u, 23 * u)),
        22.5f * u, style = Stroke(1.2f * u),
    )
    // Pico: sombra suave en dos pasadas, cuerpo, lomo y canto iluminado
    val cuerpo = pico(1f)
    translate(3.5f * u, 5 * u) { drawPath(cuerpo, Color.Black.copy(alpha = 0.22f)) }
    translate(1.8f * u, 2.8f * u) { drawPath(cuerpo, Color.Black.copy(alpha = 0.4f)) }
    drawPath(cuerpo, Brush.radialGradient(listOf(Color(0xFF5A5450), Color(0xFF1C1A18), Color(0xFF070707)), luz, 40 * u))
    drawPath(pico(0.62f), Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), luz, 22 * u))
    drawPath(
        cuerpo,
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), Color.Transparent, Color.Black.copy(alpha = 0.7f)), center - Offset(30 * u, 30 * u), center + Offset(30 * u, 30 * u)),
        style = Stroke(1.1f * u),
    )
    // Filete blanco incrustado
    drawLine(Color.Black.copy(alpha = 0.5f), q(0f, -8f) + Offset(0.5f * u, 0.8f * u), q(0f, -32f) + Offset(0.5f * u, 0.8f * u), 2.6f * u, StrokeCap.Round)
    drawLine(Hueso, q(0f, -8f), q(0f, -32f), 2.2f * u, StrokeCap.Round)
    // Cubo central abombado con su brillo fijo
    drawCircle(Brush.radialGradient(listOf(Color(0xFF4E4844), Color(0xFF0E0D0C)), center + Offset(-3 * u, -4 * u), 11 * u), 8.5f * u)
    drawCircle(Color.White.copy(alpha = 0.6f), 1.8f * u, center + Offset(-3 * u, -3.5f * u))
}

/** Piloto de joya roja tallada en su aro cromado; luce y late mientras escucha. */
@Composable
private fun Piloto(activo: Boolean) {
    val latido = parpadeo(900, 0.45f)
    val encendido by animateFloatAsState(if (activo) 1f else 0f, tween(300), label = "piloto")
    val luz = encendido * latido
    Canvas(
        Modifier.padding(top = 2.dp).size(40.dp)
            .semantics { contentDescription = if (activo) "Piloto encendido: escuchando" else "Piloto apagado: en pausa" },
    ) {
        val r = size.minDimension / 2
        // Resplandor sobre el panel
        if (luz > 0.01f) {
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFF2A1A).copy(alpha = 0.55f * luz), Color.Transparent), center, r * 1.9f), r * 1.9f)
        }
        drawCircle(Color.Black.copy(alpha = 0.45f), r * 0.98f, center + Offset(1.5f.dp.toPx(), 2.5f.dp.toPx()))
        // Aro cromado moleteado
        drawCircle(Brush.linearGradient(CROMO, Offset.Zero, Offset(size.width, size.height)), r * 0.98f)
        for (k in 0 until 36) {
            val t = Math.toRadians(k * 10.0)
            val d = Offset(sin(t).toFloat(), -cos(t).toFloat())
            drawLine(Color.Black.copy(alpha = 0.25f), center + d * (r * 0.82f), center + d * (r * 0.96f), 0.8f.dp.toPx())
        }
        drawCircle(Color(0xFF120404), r * 0.74f)
        // Joya: ocho facetas alrededor de una tabla; cada faceta brilla según mire hacia la luz
        val ext = r * 0.70f
        val tab = r * 0.40f
        val base = lerp(Color(0xFF5A0B08), Color(0xFFFF2E1C), luz)
        for (k in 0 until 8) {
            val a0 = Math.toRadians(k * 45.0 + 22.5)
            val a1 = Math.toRadians(k * 45.0 + 67.5)
            val am = Math.toRadians(k * 45.0 + 45.0)
            fun v(a: Double, rr: Float) = center + Offset(sin(a).toFloat() * rr, -cos(a).toFloat() * rr)
            val haciaLuz = (-sin(am) * 0.6 + cos(am) * 0.8).toFloat() // 1 = faceta mirando arriba a la izquierda
            val faceta = Path().apply {
                v(a0, ext).let { moveTo(it.x, it.y) }
                v(a1, ext).let { lineTo(it.x, it.y) }
                v(a1, tab).let { lineTo(it.x, it.y) }
                v(a0, tab).let { lineTo(it.x, it.y) }
                close()
            }
            drawPath(faceta, lerp(base, if (haciaLuz > 0) Color(0xFFFFB0A0) else Color(0xFF1A0000), abs(haciaLuz) * 0.45f))
            drawPath(faceta, Color.Black.copy(alpha = 0.35f), style = Stroke(0.6f.dp.toPx()))
        }
        val tabla = Path().apply {
            for (k in 0 until 8) {
                val a = Math.toRadians(k * 45.0 + 22.5)
                val p = center + Offset(sin(a).toFloat() * tab, -cos(a).toFloat() * tab)
                if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(tabla, Brush.radialGradient(listOf(lerp(Color(0xFF8A1A12), Color(0xFFFFC2A8), luz), base), center, tab * 1.2f))
        drawCircle(Color.White.copy(alpha = 0.9f), r * 0.09f, center + Offset(-r * 0.3f, -r * 0.34f))
        drawCircle(Color.White.copy(alpha = 0.5f), r * 0.05f, center + Offset(r * 0.2f, r * 0.3f))
    }
}

/** Palanca metálica de escucha: arriba escucha, abajo pausa; con tuerca hexagonal y arandela. */
@Composable
private fun Palanca(activo: Boolean, alPulsar: () -> Unit) {
    val metal = metalTorneado()
    val dir by animateFloatAsState(if (activo) -1f else 1f, tween(160), label = "palanca")
    Column(
        Modifier.padding(top = 4.dp).clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = alPulsar)
            .semantics { contentDescription = if (activo) "Escucha encendida. Pausar" else "En pausa. Reanudar la escucha" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ESCUCHA", color = Tinta, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 1.5.sp)
        Canvas(Modifier.size(58.dp, 64.dp)) {
            val c = center
            // Tuerca hexagonal
            val hx = 15.dp.toPx()
            val tuerca = Path().apply {
                for (k in 0 until 6) {
                    val a = Math.toRadians(k * 60.0 + 30)
                    val p = c + Offset(sin(a).toFloat() * hx, -cos(a).toFloat() * hx)
                    if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            translate(1.5f.dp.toPx(), 2.5f.dp.toPx()) { drawPath(tuerca, Color.Black.copy(alpha = 0.45f)) }
            drawPath(tuerca, Brush.linearGradient(CROMO, c - Offset(hx, hx), c + Offset(hx, hx)))
            drawPath(tuerca, Color.Black.copy(alpha = 0.5f), style = Stroke(0.8f.dp.toPx()))
            disco(metal, 9.dp.toPx(), c)
            drawCircle(Color(0xFF151515), 4.5f.dp.toPx(), c)
            // Palanca: cilindro cónico que sale hacia el que mira, con bola en la punta
            val largo = 24.dp.toPx() * dir
            val punta = c + Offset(0f, largo)
            val ancho0 = 4.2f.dp.toPx()
            val ancho1 = 2.6f.dp.toPx()
            fun cuerpo(o: Offset) = Path().apply {
                moveTo(c.x - ancho0 + o.x, c.y + o.y); lineTo(punta.x - ancho1 + o.x, punta.y + o.y)
                lineTo(punta.x + ancho1 + o.x, punta.y + o.y); lineTo(c.x + ancho0 + o.x, c.y + o.y); close()
            }
            val sombra = Offset(4.dp.toPx(), 6.dp.toPx())
            drawPath(cuerpo(sombra), Color.Black.copy(alpha = 0.3f))
            drawCircle(Color.Black.copy(alpha = 0.3f), 5.5f.dp.toPx(), punta + sombra)
            drawPath(
                cuerpo(Offset.Zero),
                Brush.horizontalGradient(
                    listOf(Color(0xFF55595D), Color.White, Color(0xFFB5B9BD), Color(0xFF3A3D40)), c.x - ancho0, c.x + ancho0,
                ),
            )
            val bola = 5.5f.dp.toPx()
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFB0B4B8), Color(0xFF2E3134)), punta + Offset(-bola * 0.35f, -bola * 0.4f), bola * 1.5f), bola, punta)
        }
        Text("PAUSA", color = Tinta, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 1.5.sp)
    }
}

/**
 * Pulsador de cuerda: una lamparita arriba (ámbar si suena, verde si quedó afinada, latiendo si está fijada) y la
 * tecla de baquelita en su hueco. Fijada, la tecla queda hundida; el hueco mide siempre lo mismo.
 */
@Composable
private fun Pulsador(modifier: Modifier, tecla: Tecla, latido: Float, alPulsar: () -> Unit) {
    val hundida = tecla.fijada
    val color = if (tecla.afinada) Verde else Ambar
    val luz = when {
        tecla.afinada || tecla.sonando -> 1f
        tecla.fijada -> latido
        else -> 0f
    }
    Column(
        modifier.fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = alPulsar)
            .semantics {
                contentDescription = "Cuerda ${tecla.numero}, ${tecla.completa}" +
                    (if (tecla.afinada) ", afinada" else "") + (if (tecla.sonando) ", sonando" else "") +
                    (if (tecla.fijada) ", fijada" else "")
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(14.dp)) {
            val r = size.minDimension / 2
            if (luz > 0.01f) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.7f * luz), Color.Transparent), center, r * 2.6f), r * 2.6f)
            drawCircle(Brush.linearGradient(CROMO, Offset.Zero, Offset(size.width, size.height)), r)
            drawCircle(lerp(Color(0xFF2A2418), color, luz), r * 0.66f)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.3f + 0.5f * luz), Color.Transparent), center + Offset(-r * 0.25f, -r * 0.3f), r * 0.5f), r * 0.66f)
        }
        Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(44.dp), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.fillMaxSize()) {
                val rr = CornerRadius(7.dp.toPx())
                // Hueco en el panel
                drawRoundRect(Color(0xFF0B0A09), cornerRadius = rr)
                drawRoundRect(
                    Brush.linearGradient(listOf(Color.Black, Color.Transparent, Color.White.copy(alpha = 0.7f)), Offset.Zero, Offset(size.width, size.height)),
                    cornerRadius = rr, style = Stroke(1.2f.dp.toPx()),
                )
                val m = 3.dp.toPx()
                val baja = if (hundida) 2.5f.dp.toPx() else 0f
                val alto = size.height - 2 * m - 3.dp.toPx()
                val rc = CornerRadius(5.dp.toPx())
                if (!hundida) {
                    // Costado de la tecla que asoma por debajo de la cara
                    drawRoundRect(Color(0xFF020202), topLeft = Offset(m, m + 3.dp.toPx()), size = Size(size.width - 2 * m, alto), cornerRadius = rc)
                }
                drawRoundRect(
                    Brush.verticalGradient(
                        if (hundida) listOf(Color(0xFF1E1C1A), Color(0xFF0E0D0C)) else listOf(Color(0xFF45403C), Color(0xFF1C1A18)),
                        m + baja, m + baja + alto,
                    ),
                    topLeft = Offset(m, m + baja), size = Size(size.width - 2 * m, alto), cornerRadius = rc,
                )
                if (!hundida) {
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), m, m + alto * 0.5f),
                        topLeft = Offset(m, m), size = Size(size.width - 2 * m, alto), cornerRadius = rc, style = Stroke(1.dp.toPx()),
                    )
                }
            }
            Text(
                tecla.nota,
                Modifier.padding(top = if (hundida) 11.dp else 8.5f.dp),
                color = if (hundida) Hueso.copy(alpha = 0.75f) else Hueso, fontFamily = Bungee, fontSize = 15.sp, lineHeight = 18.sp,
            )
        }
    }
}
