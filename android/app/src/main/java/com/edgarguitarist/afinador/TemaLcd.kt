package com.edgarguitarist.afinador

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Caja de ABS gris «paloma» con el panel delantero de plástico grafito, como un instrumento de medida japonés.
private val Abs = Color(0xFFC9C5B9)
private val AbsClaro = Color(0xFFE6E3DA)
private val AbsSombra = Color(0xFF7D796E)
private val Tinta = Color(0xFF26262A)
private val TintaSuave = Color(0xFF55534C)
private val Naranja = Color(0xFFD9622B)
private val Teja = Color(0xFF8E4A2C)
private val Grafito = Color(0xFF2B2B2E)
private val Serigrafia = Color(0xFFDAD8CF)

// El cristal líquido: fondo reflectivo verde grisáceo y caracteres casi negros.
private val LcdClaro = Color(0xFFB4BCA2)
private val LcdOscuro = Color(0xFF9AA488)
private val LcdTinta = Color(0xFF1B2116)

/** Un afinador de bolsillo: pantalla de cristal líquido pequeña con la nota; el resto, LEDs y serigrafía en la caja. */
@Composable
fun TemaLcd(ui: Ui) {
    val abs = pincelAbs()
    val metal = metalTorneado()
    Column(
        Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(10.dp)
            .drawBehind { caja(abs, 22.dp.toPx()) }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Canvas(Modifier.size(15.dp)) { tornillo(metal, size.minDimension / 2, 24f) }
            Marca(ui.alCambiarTema)
            Canvas(Modifier.size(15.dp)) { tornillo(metal, size.minDimension / 2, -52f) }
        }

        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                for (modo in listOf("AUTO", t("FIJA", "LOCK"), t("LIBRE", "FREE"))) LuzDeModo(modo, ui.modo.startsWith(modo))
            }
            Text(
                t("LA = ${ui.a4} Hz", "A4 = ${ui.a4} Hz"),
                Modifier.drawBehind { botonera(6.dp.toPx(), hundida = false) }
                    .clickable(onClickLabel = t("Cambiar la calibración", "Change the calibration"), role = Role.Button, onClick = ui.alCalibrar)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                color = Serigrafia, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.sp, maxLines = 1, softWrap = false,
            )
        }

        PanelFrontal(Modifier.weight(1f).fillMaxWidth(), ui)

        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            Perilla(ui.instrumento)
            Perilla(ui.afinacion)
        }

        // La fila de cuerdas ocupa siempre su sitio: en LIBRE queda vacía, para que nada se recoloque.
        BoxWithConstraints(Modifier.fillMaxWidth().height(50.dp)) {
            val anchoTecla = (maxWidth - 8.dp * 5) / 6
            val luz = parpadeo(450)
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                ui.teclas.forEachIndexed { i, tecla -> TeclaDeCuerda(Modifier.width(anchoTecla), tecla, luz) { ui.alFijar(i) } }
            }
        }

        Escucha(ui.activo, ui.alPausar)
    }
}

/** La textura de ABS en mosaico (res/drawable-nodpi/lcd_abs.webp, generada con herramientas/abs.py). */
@Composable
internal fun pincelAbs(): ShaderBrush {
    val textura = ImageBitmap.imageResource(R.drawable.lcd_abs)
    val densidad = LocalDensity.current.density
    return remember(textura, densidad) {
        // Un texel ≈ 0,4 dp: el granulado del molde queda fino a cualquier densidad.
        val escala = 0.4f * densidad
        ShaderBrush(
            BitmapShader(textura.asAndroidBitmap(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                .apply { setLocalMatrix(Matrix().apply { setScale(escala, escala) }) },
        )
    }
}

/**
 * La caja: sombra sobre la mesa, ABS granulado con la luz arriba a la izquierda, canto redondeado y la línea de
 * partición del molde (donde encajan las dos mitades) un poco por dentro del borde.
 */
private fun DrawScope.caja(abs: ShaderBrush, radio: Float) {
    val r = CornerRadius(radio)
    for (k in 1..5) drawRoundRect(Color.Black.copy(alpha = 0.09f), Offset(k * 1.2f, k * 2.4f), size, r)
    drawRoundRect(abs, cornerRadius = r)
    drawRoundRect(
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, Color.Black.copy(alpha = 0.16f)),
            Offset.Zero, Offset(size.width * 0.6f, size.height),
        ),
        cornerRadius = r,
    )
    // Canto: se curva hacia la luz arriba a la izquierda y hacia la sombra abajo a la derecha.
    val canto = 5.dp.toPx()
    drawRoundRect(
        Brush.linearGradient(listOf(AbsClaro, Abs.copy(alpha = 0f), AbsSombra), Offset.Zero, Offset(size.width, size.height)),
        Offset(canto / 2, canto / 2), Size(size.width - canto, size.height - canto), CornerRadius(radio - canto / 2),
        style = Stroke(canto),
    )
    drawRoundRect(Color.Black.copy(alpha = 0.45f), cornerRadius = r, style = Stroke(1.dp.toPx()))
    val m = 7.dp.toPx()
    drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(m, m), Size(size.width - 2 * m, size.height - 2 * m), CornerRadius(radio - m), style = Stroke(1.dp.toPx()))
    drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(m + 1.dp.toPx(), m + 1.dp.toPx()), Size(size.width - 2 * m, size.height - 2 * m), CornerRadius(radio - m), style = Stroke(0.8f.dp.toPx()))
}

/** Hueco en el ABS: canto en sombra arriba y con luz abajo, el fondo, y la sombra que cae dentro. */
private fun DrawScope.hundido(radio: Float, fondo: Brush) {
    val l = 2.dp.toPx()
    drawRoundRect(
        Brush.verticalGradient(listOf(AbsSombra, Abs, AbsClaro)),
        Offset(-l, -l), Size(size.width + 2 * l, size.height + 2 * l), CornerRadius(radio + l),
    )
    clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radio))) }) {
        drawRect(fondo)
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), 0f, 10.dp.toPx()))
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), 0f, 6.dp.toPx()))
    }
}

/** Una tecla de goma grafito sobre la caja, en [origen] y de [medida]; [hundida], la cara baja y la sombra se acorta. */
private fun DrawScope.botonera(radio: Float, hundida: Boolean, origen: Offset = Offset.Zero, medida: Size = size) {
    val baja = if (hundida) 1.5f.dp.toPx() else 0f
    val r = CornerRadius(radio)
    val w = medida.width
    val h = medida.height
    translate(origen.x, origen.y) {
        drawRoundRect(Color.Black.copy(alpha = 0.22f), Offset(0.8f.dp.toPx(), 3.dp.toPx()), medida, r)
        drawRoundRect(Color.Black.copy(alpha = 0.18f), Offset(0.4f.dp.toPx(), 1.5f.dp.toPx() + baja), medida, r)
        translate(0f, baja) {
            drawRoundRect(Color(0xFF141416), size = medida, cornerRadius = r)
            val l = 1.2f.dp.toPx()
            val cara = Size(w - 2 * l, h - 2 * l - (if (hundida) 0f else 1.dp.toPx()))
            drawRoundRect(
                Brush.verticalGradient(
                    if (hundida) listOf(Color(0xFF2C2C30), Color(0xFF212124)) else listOf(Color(0xFF4A4A4F), Color(0xFF333337), Color(0xFF28282B)),
                    l, l + cara.height,
                ),
                Offset(l, l), cara, CornerRadius(radio - l),
            )
            if (!hundida) {
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), 0f, h * 0.5f),
                    Offset(l, l), cara, CornerRadius(radio - l), style = Stroke(1.dp.toPx()),
                )
            }
        }
    }
}

/** El rótulo: toca para cambiar de tema. Marca, dos franjas de color de los 80 y la línea de modelo. */
@Composable
private fun Marca(alCambiarTema: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = t("Cambiar de tema", "Change theme"), role = Role.Button, onClick = alCambiarTema)
            .padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(t("AFINADOR", "TUNER"), color = Tinta, fontFamily = Bungee, fontSize = 28.sp, lineHeight = 30.sp, letterSpacing = 2.sp)
        Canvas(Modifier.width(150.dp).height(6.dp)) {
            val alto = size.height / 2 - 0.5f.dp.toPx()
            drawRect(Naranja, size = Size(size.width, alto))
            drawRect(Teja, Offset(0f, size.height - alto), Size(size.width, alto))
        }
        Spacer(Modifier.height(3.dp))
        Text(t("CROMÁTICO · PARA CUERDAS", "CHROMATIC · FOR STRINGS"), color = TintaSuave, fontFamily = Barlow, fontSize = 11.sp, letterSpacing = 3.sp)
        PistaTemas(TintaSuave)
    }
}

/** Un LED rectangular ámbar con su rótulo serigrafiado al lado: uno por modo. */
@Composable
private fun LuzDeModo(nombre: String, encendida: Boolean) {
    Row(
        Modifier.semantics { contentDescription = t("Modo $nombre", "Mode $nombre") + if (encendida) t(", activo", ", active") else "" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Canvas(Modifier.size(14.dp, 8.dp)) { ledRect(Ambar, AmbarApagado, if (encendida) 1f else 0f) }
        Text(nombre, color = Tinta, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 1.sp)
    }
}

/** LED rectangular en su marco negro, ocupando el lienzo; [encendido] de 0 a 1. */
private fun DrawScope.ledRect(color: Color, apagado: Color, encendido: Float) {
    if (encendido > 0) {
        val halo = size.maxDimension * 1.3f
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f * encendido), Color.Transparent), center, halo), halo)
    }
    drawRoundRect(Color(0xFF0C0C0C), cornerRadius = CornerRadius(1.5f.dp.toPx()))
    val l = 1.2f.dp.toPx()
    val base = lerp(apagado, color, encendido)
    drawRoundRect(
        Brush.verticalGradient(listOf(lerp(base, Color.White, 0.2f + 0.4f * encendido), base, lerp(base, Color.Black, 0.35f)), l, size.height - l),
        Offset(l, l), Size(size.width - 2 * l, size.height - 2 * l), CornerRadius(1.dp.toPx()),
    )
    drawRect(Color.White.copy(alpha = 0.25f + 0.25f * encendido), Offset(l * 1.6f, l * 1.4f), Size(size.width - 3.2f * l, size.height * 0.16f))
}

/** LED redondo de cúpula; [encendido] de 0 a 1. El reflejo de la cúpula queda siempre, aun apagado. */
private fun DrawScope.ledDomo(c: Offset, r: Float, color: Color, apagado: Color, encendido: Float) {
    if (encendido > 0) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f * encendido), Color.Transparent), c, r * 3.2f), r * 3.2f, c)
    drawCircle(Color(0xFF0A0A0A), r * 1.25f, c)
    val base = lerp(apagado, color, encendido)
    drawCircle(
        Brush.radialGradient(listOf(lerp(base, Color.White, 0.2f + 0.45f * encendido), base, lerp(base, Color.Black, 0.45f)), c + Offset(-r * 0.25f, -r * 0.3f), r * 1.25f),
        r, c,
    )
    drawCircle(Color.White.copy(alpha = 0.3f + 0.3f * encendido), r * 0.26f, c + Offset(-r * 0.36f, -r * 0.4f))
}

/** El panel grafito hundido en la caja: el arco de LEDs del desvío, la pantalla y las tres luces de qué hacer. */
@Composable
private fun PanelFrontal(modifier: Modifier, ui: Ui) {
    val texto = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val arco = minOf(maxWidth * 0.36f, 138.dp)
        // La pantalla, pequeña y apaisada; si el panel es bajo, se encoge antes que nada.
        val ancho = minOf(maxWidth * 0.74f, (maxHeight - arco - 78.dp) * 1.5f, 280.dp)
        // Con alto de sobra la pantalla crece hacia abajo (menos apaisada) en vez de dejar panel vacío.
        val alto = (maxHeight - arco - 114.dp).coerceIn(ancho / 1.5f, ancho / 1.15f)
        Column(
            Modifier.fillMaxSize()
                .drawBehind {
                    hundido(12.dp.toPx(), Brush.verticalGradient(listOf(Color(0xFF333336), Grafito, Color(0xFF232325))))
                    // Granulado del plástico oscuro: puntitos muy tenues, siempre los mismos.
                    val rnd = java.util.Random(7)
                    repeat(900) {
                        val p = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)
                        drawCircle(if (it % 2 == 0) Color.White.copy(alpha = 0.035f) else Color.Black.copy(alpha = 0.10f), 0.9f.dp.toPx(), p)
                    }
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Arco(Modifier.fillMaxWidth().height(arco), ui, texto)
            Lcd(Modifier.size(ancho, alto), ui)
            Indicadores(ui)
        }
        if (ui.aviso.isNotEmpty()) {
            Text(
                ui.aviso,
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
                    .background(Color(0xF00B0B0D), RoundedCornerShape(6.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                color = Hueso, fontFamily = Barlow, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

/** Escribe [s] centrado en [c], con medidas en dp para que la escala de letra no lo saque de su sitio. */
private fun DrawScope.rotulo(texto: TextMeasurer, s: String, c: Offset, alto: Float, color: Color) {
    val medida = texto.measure(s, TextStyle(color = color, fontFamily = Barlow, fontSize = alto.toSp(), letterSpacing = (alto * 0.08f).toSp()))
    drawText(medida, topLeft = c - Offset(medida.size.width / 2f, medida.size.height / 2f))
}

/** Bemol serigrafiado de [alto] centrado en [c]: asta y panza. */
private fun DrawScope.bemol(c: Offset, alto: Float, color: Color) {
    val x = c.x - alto * 0.14f
    drawLine(color, Offset(x, c.y - alto * 0.5f), Offset(x, c.y + alto * 0.45f), alto * 0.08f, StrokeCap.Round)
    val panza = Path().apply {
        moveTo(x, c.y + 0.02f * alto)
        cubicTo(x + alto * 0.22f, c.y - alto * 0.16f, x + alto * 0.44f, c.y - alto * 0.02f, x + alto * 0.3f, c.y + alto * 0.18f)
        cubicTo(x + alto * 0.22f, c.y + alto * 0.3f, x + alto * 0.08f, c.y + alto * 0.38f, x, c.y + alto * 0.45f)
    }
    drawPath(panza, color, style = Stroke(alto * 0.1f, cap = StrokeCap.Round))
}

/** Sostenido serigrafiado de [alto] centrado en [c]: dos astas y dos barras gruesas inclinadas. */
private fun DrawScope.sostenido(c: Offset, alto: Float, color: Color) {
    val dx = alto * 0.13f
    drawLine(color, Offset(c.x - dx, c.y - alto * 0.42f), Offset(c.x - dx, c.y + alto * 0.5f), alto * 0.065f)
    drawLine(color, Offset(c.x + dx, c.y - alto * 0.5f), Offset(c.x + dx, c.y + alto * 0.42f), alto * 0.065f)
    for (y in listOf(-0.15f, 0.17f)) {
        drawLine(color, Offset(c.x - alto * 0.3f, c.y + (y + 0.07f) * alto), Offset(c.x + alto * 0.3f, c.y + (y - 0.07f) * alto), alto * 0.12f)
    }
}

/**
 * Once LEDs en abanico, de −50 a +50 cents: rojos en los extremos, ámbar cerca y verde en el centro. Las marcas, los
 * números, «CENTS» y los ♭ ♯ (que se iluminan de naranja hacia donde hay que ir) van serigrafiados en el panel.
 */
@Composable
private fun Arco(modifier: Modifier, ui: Ui, texto: TextMeasurer) {
    val encendido = ui.led
    val desvio = ui.desvio
    Canvas(modifier.semantics { contentDescription = desvio?.let { t("Desvío de ${it.roundToInt()} cents", "${it.roundToInt()} cents off") } ?: t("Sin señal", "No signal") }) {
        val w = size.width
        val u = size.height / 138f // unidad de dibujo: el lienzo mide 138 u de alto
        val radio = 260 * u
        val tope = 48 * u // centro del LED del medio
        val eje = Offset(w / 2, tope + radio)
        val largo = 26 * u
        val ancho = 9 * u
        fun punto(grados: Float, r: Float): Offset {
            val a = Math.toRadians(grados.toDouble())
            return Offset(eje.x + r * sin(a).toFloat(), eje.y - r * cos(a).toFloat())
        }
        // Línea de escala serigrafiada, por fuera de los LEDs.
        val paso = 5.5f
        for (i in 0..10) {
            val grados = (i - 5) * paso
            val centro = i == 5
            val extremo = i <= 2 || i >= 8
            val (color, apagado) = when {
                centro -> Verde to VerdeApagado
                extremo -> Rojo to RojoApagado
                else -> Ambar to AmbarApagado
            }
            val mayor = i == 0 || i == 5 || i == 10
            drawLine(
                Serigrafia.copy(alpha = if (mayor) 0.95f else 0.55f), punto(grados, radio + 19 * u),
                punto(grados, radio + (if (mayor) 29 else 24) * u), (if (mayor) 2.2f else 1.5f) * u, StrokeCap.Round,
            )
            val c = punto(grados, radio)
            val l = if (centro) largo * 1.12f else largo
            val luce = i == encendido
            if (luce) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), c, l * 1.3f), l * 1.3f, c)
            rotate(grados, c) {
                translate(c.x - ancho / 2, c.y - l / 2) {
                    drawRoundRect(Color(0xFF070707), Offset(-2 * u, -2 * u), Size(ancho + 4 * u, l + 4 * u), CornerRadius(2.5f * u))
                    val base = if (luce) color else apagado
                    drawRoundRect(
                        Brush.horizontalGradient(
                            listOf(lerp(base, Color.Black, 0.35f), lerp(base, Color.White, if (luce) 0.6f else 0.12f), base, lerp(base, Color.Black, 0.45f)),
                            0f, ancho,
                        ),
                        size = Size(ancho, l), cornerRadius = CornerRadius(1.2f * u),
                    )
                    drawRect(Color.White.copy(alpha = if (luce) 0.55f else 0.16f), Offset(ancho * 0.22f, 1.5f * u), Size(ancho * 0.28f, l * 0.28f))
                }
            }
        }
        val letra = 15 * u
        rotulo(texto, "−50", punto(-5 * paso, radio + 41 * u), letra, Serigrafia)
        rotulo(texto, "0", punto(0f, radio + 41 * u), letra, Serigrafia)
        rotulo(texto, "+50", punto(5 * paso, radio + 41 * u), letra, Serigrafia)
        rotulo(texto, "CENTS", Offset(w / 2, tope + 36 * u), 12 * u, Serigrafia.copy(alpha = 0.7f))
        val extremo = punto(-5 * paso, radio)
        bemol(Offset(extremo.x - 38 * u, extremo.y), 34 * u, if (desvio != null && desvio < -CENTS_AFINADA) Naranja else Serigrafia)
        sostenido(Offset(w - extremo.x + 38 * u, extremo.y), 34 * u, if (desvio != null && desvio > CENTS_AFINADA) Naranja else Serigrafia)
    }
}

/** Matriz de 5 × 7 de cada carácter que la pantalla sabe mostrar. */
internal val FUENTE_5X7 = mapOf(
    'A' to "01110 10001 10001 11111 10001 10001 10001",
    'B' to "11110 10001 10001 11110 10001 10001 11110",
    'C' to "01110 10001 10000 10000 10000 10001 01110",
    'D' to "11100 10010 10001 10001 10001 10010 11100",
    'E' to "11111 10000 10000 11110 10000 10000 11111",
    'F' to "11111 10000 10000 11110 10000 10000 10000",
    'G' to "01110 10001 10000 10111 10001 10001 01111",
    '#' to "01010 01010 11111 01010 11111 01010 01010",
    '-' to "00000 00000 00000 11111 00000 00000 00000",
    '0' to "01110 10001 10011 10101 11001 10001 01110",
    '1' to "00100 01100 00100 00100 00100 00100 01110",
    '2' to "01110 10001 00001 00010 00100 01000 11111",
    '3' to "11111 00010 00100 00010 00001 10001 01110",
    '4' to "00010 00110 01010 10010 11111 00010 00010",
    '5' to "11111 10000 11110 00001 00001 10001 01110",
    '6' to "00110 01000 10000 11110 10001 10001 01110",
    '7' to "11111 00001 00010 00100 01000 01000 01000",
    '8' to "01110 10001 10001 01110 10001 10001 01110",
    '9' to "01110 10001 10001 01111 00001 00010 01100",
).mapValues { (_, filas) -> filas.split(' ') }

/**
 * Un carácter de la matriz con su esquina en [origen] y paso [p]. Primero las sombras de los puntos encendidos (el
 * cristal está separado del reflector, así que cada punto proyecta su sombra un poco abajo a la derecha), luego el
 * fantasma tenue de los apagados y los encendidos encima.
 */
private fun DrawScope.caracter(c: Char?, origen: Offset, p: Float) {
    val filas = c?.let { FUENTE_5X7[it] }
    val lado = p * 0.86f
    val esquina = CornerRadius(p * 0.1f)
    fun encendido(f: Int, k: Int) = filas != null && filas[f][k] == '1'
    for (f in 0..6) for (k in 0..4) if (encendido(f, k)) {
        drawRoundRect(Color(0xFF3E4634).copy(alpha = 0.32f), origen + Offset(k * p + p * 0.2f, f * p + p * 0.26f), Size(lado, lado), esquina)
    }
    for (f in 0..6) for (k in 0..4) {
        drawRoundRect(
            if (encendido(f, k)) LcdTinta.copy(alpha = 0.93f) else LcdTinta.copy(alpha = 0.03f),
            origen + Offset(k * p, f * p), Size(lado, lado), esquina,
        )
    }
}

/**
 * La pantalla de cristal líquido: marco negro con bisel, el cristal verde grisáceo y la nota en una matriz de 5 × 7
 * grande; a su derecha, en pequeño, el ♯ arriba y la octava abajo. Sin señal muestra una raya; en pausa, nada.
 */
@Composable
private fun Lcd(modifier: Modifier, ui: Ui) {
    val nota = ui.lectura?.nota
    Canvas(modifier.semantics { contentDescription = nota?.let { t("Nota $it", "Note $it") } ?: t("Sin nota", "No note") }) {
        val radio = 7.dp.toPx()
        // Marco de plástico negro brillante: el bisel recibe la luz arriba y se hunde hacia el cristal.
        drawRoundRect(Color.Black.copy(alpha = 0.5f), Offset(0f, 2.dp.toPx()), size, CornerRadius(radio))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF4A4A4E), Color(0xFF151517), Color(0xFF0B0B0C))), cornerRadius = CornerRadius(radio))
        val marco = 10.dp.toPx()
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF050505), Color(0xFF2E2E31))),
            Offset(marco - 3.dp.toPx(), marco - 3.dp.toPx()), Size(size.width - 2 * marco + 6.dp.toPx(), size.height - 2 * marco + 6.dp.toPx()),
            CornerRadius(3.dp.toPx()),
        )
        val vidrio = RoundRect(marco, marco, size.width - marco, size.height - marco, CornerRadius(1.5f.dp.toPx()))
        clipPath(Path().apply { addRoundRect(vidrio) }) {
            drawRect(Brush.verticalGradient(listOf(LcdClaro, LcdOscuro), vidrio.top, vidrio.bottom))
            drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), Offset(vidrio.left + vidrio.width * 0.3f, vidrio.top), vidrio.width * 0.8f))

            val p = minOf(vidrio.height * 0.74f / 7, vidrio.width * 0.82f / 8.9f)
            val ps = p * 0.47f
            val anchoTotal = 5 * p + 1.3f * p + 5 * ps
            val x0 = (vidrio.left + vidrio.width / 2) - anchoTotal / 2 + p * 0.07f
            val y0 = (vidrio.top + vidrio.height / 2) - 3.5f * p + p * 0.07f
            val letra = when {
                nota != null -> nota[0]
                ui.activo -> '-'
                else -> null
            }
            caracter(letra, Offset(x0, y0), p)
            val xs = x0 + 6.3f * p
            caracter(if (nota != null && '#' in nota) '#' else null, Offset(xs, y0), ps)
            caracter(nota?.lastOrNull()?.takeIf { it.isDigit() }, Offset(xs, y0 + 7 * p - 7 * ps), ps)

            // Sombra del marco sobre el cristal y el reflejo del cristal de delante.
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), vidrio.top, vidrio.top + 7.dp.toPx()))
            drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent), vidrio.left, vidrio.left + 5.dp.toPx()))
            val franja = Path().apply {
                moveTo(vidrio.left + vidrio.width * 0.52f, vidrio.top); lineTo(vidrio.left + vidrio.width * 0.70f, vidrio.top)
                lineTo(vidrio.left + vidrio.width * 0.46f, vidrio.bottom); lineTo(vidrio.left + vidrio.width * 0.28f, vidrio.bottom); close()
            }
            drawPath(franja, Color.White.copy(alpha = 0.07f))
        }
        drawLine(Color.White.copy(alpha = 0.22f), Offset(radio, 1.dp.toPx()), Offset(size.width - radio, 1.dp.toPx()), 1.dp.toPx())
    }
}

/** Las tres luces de qué hacer con la clavija, con su rótulo debajo. */
@Composable
private fun Indicadores(ui: Ui) {
    val desvio = ui.desvio
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceEvenly, Alignment.Top) {
        Indicador(t("APRIETA", "TUNE UP"), Rojo, RojoApagado, desvio != null && desvio < -CENTS_AFINADA)
        Indicador(t("AFINADA", "IN TUNE"), Verde, VerdeApagado, ui.afinada)
        Indicador(t("AFLOJA", "TUNE DOWN"), Rojo, RojoApagado, desvio != null && desvio > CENTS_AFINADA)
    }
}

@Composable
private fun Indicador(rotulo: String, color: Color, apagado: Color, encendido: Boolean) {
    Column(
        Modifier.semantics { contentDescription = rotulo + if (encendido) t(", encendido", ", lit") else "" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(Modifier.size(16.dp)) { ledDomo(center, 5.dp.toPx(), color, apagado, if (encendido) 1f else 0f) }
        Text(rotulo, color = Serigrafia, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 2.sp, maxLines = 1, softWrap = false)
    }
}

/** Selector giratorio de puntero («cabeza de pollo») en plástico negro, con su escala serigrafiada y el valor debajo. */
@Composable
private fun Perilla(selector: Selector) {
    val giro = rememberGiro(selector)
    Column(Modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(selector.titulo, color = Tinta, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 3.sp)
        Canvas(Modifier.size(84.dp).then(giro.gestos)) {
            val u = size.width / 84f
            for (i in 0 until giro.posiciones) {
                val a = Math.toRadians(giro.anguloDe(i).toDouble())
                val elegida = i == selector.elegida
                val dentro = 33 * u
                val fuera = (if (elegida) 40 else 38) * u
                drawLine(
                    if (elegida) Naranja else TintaSuave,
                    Offset(center.x + dentro * sin(a).toFloat(), center.y - dentro * cos(a).toFloat()),
                    Offset(center.x + fuera * sin(a).toFloat(), center.y - fuera * cos(a).toFloat()),
                    (if (elegida) 2.6f else 1.6f) * u, StrokeCap.Round,
                )
            }
            dibujarPerilla(giro.grados, u)
        }
        Text(
            selector.etiqueta,
            Modifier.drawBehind { hundido(3.dp.toPx(), Brush.verticalGradient(listOf(Color(0xFF1A1A1C), Color(0xFF2A2A2D)))) }
                .padding(horizontal = 10.dp, vertical = 3.dp),
            color = Serigrafia, fontFamily = Mono, fontSize = 13.sp, maxLines = 1, softWrap = false,
        )
    }
}

/**
 * La perilla de puntero: una falda redonda y, encima, el puntero moldeado (punta estrecha, cola redonda) con una raya
 * blanca embutida. El puntero gira; la luz (arriba a la izquierda) no.
 */
private fun DrawScope.dibujarPerilla(giro: Float, u: Float) {
    val a = Math.toRadians(giro.toDouble())
    val sa = sin(a).toFloat()
    val ca = cos(a).toFloat()
    // Coordenadas del puntero sin girar (en u, con la punta hacia arriba) → lienzo.
    fun g(x: Float, y: Float) = Offset(center.x + (x * ca - y * sa) * u, center.y + (x * sa + y * ca) * u)
    val puntero = Path().apply {
        val t = g(-2.2f, -35f); moveTo(t.x, t.y)
        g(2.2f, -35f).let { lineTo(it.x, it.y) }
        g(10.5f, 3f).let { lineTo(it.x, it.y) }
        val c1 = g(11f, 12f); val c2 = g(6f, 17f); val f1 = g(0f, 17f)
        cubicTo(c1.x, c1.y, c2.x, c2.y, f1.x, f1.y)
        val c3 = g(-6f, 17f); val c4 = g(-11f, 12f); val f2 = g(-10.5f, 3f)
        cubicTo(c3.x, c3.y, c4.x, c4.y, f2.x, f2.y)
        close()
    }
    // Sombras sobre la caja, hacia abajo a la derecha.
    drawCircle(Color.Black.copy(alpha = 0.16f), 26 * u, center + Offset(2 * u, 5 * u))
    translate(2.5f * u, 4.5f * u) { drawPath(puntero, Color.Black.copy(alpha = 0.30f)) }
    // Falda moldeada, con su canto.
    drawCircle(Color(0xFF0B0B0C), 24 * u)
    drawCircle(Brush.linearGradient(listOf(Color(0xFF5A5A5F), Color(0xFF202023), Color(0xFF0A0A0B)), center + Offset(-18 * u, -18 * u), center + Offset(16 * u, 18 * u)), 22.5f * u)
    drawCircle(Brush.linearGradient(listOf(Color(0xFF141416), Color(0xFF2E2E32)), center + Offset(-14 * u, -14 * u), center + Offset(14 * u, 14 * u)), 19.5f * u)
    // El puntero: cuerpo oscuro con su brillo fijo y el canto con luz.
    drawPath(puntero, Color(0xFF161618))
    clipPath(puntero) {
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), center + Offset(-10 * u, -12 * u), 22 * u), 40 * u)
        drawCircle(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)), center + Offset(-6 * u, -8 * u), 36 * u), 40 * u)
    }
    drawPath(puntero, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.04f)), center + Offset(-20 * u, -20 * u), center + Offset(20 * u, 20 * u)), style = Stroke(1.1f * u))
    drawLine(Color(0xFFF2EFE6), g(0f, -31f), g(0f, -12f), 2.2f * u, StrokeCap.Round)
}

/**
 * Tecla de cuerda grafito con su LED rectangular. Fijada, la cara baja y la rodea un marco naranja serigrafiado; el
 * contorno sigue midiendo lo mismo que el de las demás.
 */
@Composable
private fun TeclaDeCuerda(modifier: Modifier, tecla: Tecla, luz: Float, alPulsar: () -> Unit) {
    val encendida = tecla.afinada || tecla.sonando || tecla.fijada
    val color = if (tecla.afinada) Verde else Ambar
    Box(
        modifier.fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = alPulsar)
            .semantics {
                contentDescription = t("Cuerda ${tecla.numero}, ${tecla.completa}", "String ${tecla.numero}, ${tecla.completa}") +
                    (if (tecla.afinada) t(", afinada", ", in tune") else "") + (if (tecla.fijada) t(", fijada", ", locked") else "")
            }
            .drawBehind {
                if (tecla.fijada) {
                    drawRoundRect(Naranja, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx()))
                }
                val m = 4.dp.toPx()
                botonera(5.dp.toPx(), tecla.fijada, Offset(m, m), Size(size.width - 2 * m, size.height - 2 * m - 2.dp.toPx()))
            },
    ) {
        Row(
            Modifier.fillMaxSize().padding(top = if (tecla.fijada) 2.dp else 0.dp, bottom = 3.dp),
            Arrangement.Center, Alignment.CenterVertically,
        ) {
            val brillo = if (tecla.fijada) luz else 1f
            Canvas(Modifier.size(5.dp, 11.dp)) { ledRect(color, Color(0xFF3A3A3A), if (encendida) brillo else 0f) }
            Spacer(Modifier.width(5.dp))
            Text(tecla.nota, color = Serigrafia, fontFamily = Bungee, fontSize = 14.sp, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * La escucha: un interruptor deslizante (PAUSA ⇄ ESCUCHA) en su ranura, y el piloto rojo «MIC» que late mientras
 * escucha. Tocar en cualquier parte de la fila cambia de posición.
 */
@Composable
private fun Escucha(activo: Boolean, alPausar: () -> Unit) {
    val posicion by animateFloatAsState(if (activo) 1f else 0f, label = "deslizante")
    val luz = if (activo) parpadeo(700, 0.25f) else 0f
    Row(
        Modifier.clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = alPausar)
            .semantics { contentDescription = if (activo) t("Pausar la escucha", "Pause listening") else t("Reanudar la escucha", "Resume listening") }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(t("PAUSA", "PAUSE"), color = if (activo) TintaSuave else Tinta, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 2.sp)
        Canvas(Modifier.size(76.dp, 30.dp)) {
            hundido(5.dp.toPx(), Brush.verticalGradient(listOf(Color(0xFF0A0A0B), Color(0xFF1E1E20))))
            val m = 3.dp.toPx()
            val ancho = size.width * 0.5f
            val x = m + (size.width - 2 * m - ancho) * posicion
            val alto = size.height - 2 * m
            drawRoundRect(Color.Black.copy(alpha = 0.5f), Offset(x + 1.dp.toPx(), m + 2.dp.toPx()), Size(ancho, alto), CornerRadius(3.dp.toPx()))
            drawRoundRect(
                Brush.verticalGradient(listOf(AbsClaro, Abs, AbsSombra), m, m + alto),
                Offset(x, m), Size(ancho, alto), CornerRadius(3.dp.toPx()),
            )
            // Estrías para el pulgar.
            for (k in -2..2) {
                val xs = x + ancho / 2 + k * 4.dp.toPx()
                drawLine(AbsSombra, Offset(xs, m + 4.dp.toPx()), Offset(xs, m + alto - 4.dp.toPx()), 1.4f.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.7f), Offset(xs + 1.2f.dp.toPx(), m + 4.dp.toPx()), Offset(xs + 1.2f.dp.toPx(), m + alto - 4.dp.toPx()), 0.8f.dp.toPx())
            }
        }
        Text(t("ESCUCHA", "LISTEN"), color = if (activo) Tinta else TintaSuave, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 2.sp)
        Spacer(Modifier.width(6.dp))
        Canvas(Modifier.size(16.dp)) { ledDomo(center, 5.dp.toPx(), Rojo, Color(0xFF4A0C0C), luz) }
        Text("MIC", color = Tinta, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 2.sp)
    }
}

/** Tornillo de cabeza en cruz, con la textura de metal y su sombra sobre el ABS. */
private fun DrawScope.tornillo(metal: ImageBitmap, r: Float, giro: Float) {
    val c = center
    drawCircle(AbsSombra.copy(alpha = 0.7f), r * 1.02f, c + Offset(r * 0.12f, r * 0.2f))
    drawCircle(Color(0xFF3A372F), r * 0.98f, c)
    disco(metal, r * 0.9f, c)
    val largo = r * 0.55f
    rotate(giro, c) {
        for (a in listOf(0f, 90f)) rotate(a, c) {
            drawLine(Color.White.copy(alpha = 0.6f), c + Offset(-largo, r * 0.1f), c + Offset(largo, r * 0.1f), r * 0.2f)
        }
        for (a in listOf(0f, 90f)) rotate(a, c) {
            drawLine(Color(0xFF1C1C1E), c + Offset(-largo, 0f), c + Offset(largo, 0f), r * 0.22f)
        }
    }
}
