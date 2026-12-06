package com.edgarguitarist.afinador

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Esmalte lavanda: la cara, su filo con luz, su sombra, y la tinta morada de la serigrafía.
private val Lila = Color(0xFFBFAEE6)
private val LilaClaro = Color(0xFFEDE6FB)
private val LilaSombra = Color(0xFF5E4A8A)
private val Tinta = Color(0xFF2A1C49)
private val TintaSuave = Color(0xFF4F3D7A)

// La lectura del visor: azul hielo sobre cristal ahumado.
private val Hielo = Color(0xFF8CEBFF)
private val HieloApagado = Color(0xFF16323C)
private val Cristal = Color(0xFF060A0E)
private val Serigrafia = Color(0xFFD9D4E6)

/** Un pedal compacto de pisador: caja esmaltada, panel negro hundido arriba y una placa de goma que se pisa. */
@Composable
fun TemaPisador(ui: Ui) {
    val metal = metalTorneado()
    Column(
        Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(10.dp)
            .drawBehind { caja(26.dp.toPx()) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Canvas(Modifier.size(16.dp)) { tornillo(metal, center, size.minDimension / 2, 28f) }
            Text(
                t("LA = ${ui.a4} Hz", "A4 = ${ui.a4} Hz"),
                Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = t("Cambiar la calibración", "Change the calibration"), role = Role.Button, onClick = ui.alCalibrar)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                color = Tinta, fontFamily = Mono, fontSize = 14.sp, letterSpacing = 2.sp,
            )
            Canvas(Modifier.size(16.dp)) { tornillo(metal, center, size.minDimension / 2, -61f) }
        }

        PanelDeControles(ui, metal)
        Visor(Modifier.weight(0.45f).fillMaxWidth(), ui)

        Column(
            Modifier.clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = t("Cambiar de tema", "Change theme"), role = Role.Button, onClick = ui.alCambiarTema)
                .padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(t("AFINADOR", "TUNER"), color = Tinta, fontFamily = Bungee, fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = 1.sp)
            Text(t("CROMÁTICO · PARA CUERDAS", "CHROMATIC · FOR STRINGS"), color = TintaSuave, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 3.sp)
            PistaTemas(TintaSuave)
        }

        // La fila de cuerdas ocupa siempre su sitio: en LIBRE queda vacía, para que nada se recoloque.
        BoxWithConstraints(Modifier.fillMaxWidth().height(46.dp)) {
            val anchoTecla = (maxWidth - 7.dp * 5) / 6
            val luz = parpadeo(450)
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
                ui.teclas.forEachIndexed { i, tecla -> TeclaDeCuerda(Modifier.width(anchoTecla), tecla, luz) { ui.alFijar(i) } }
            }
        }

        Pisador(Modifier.weight(0.55f).fillMaxWidth(), ui, metal)
    }
}

/**
 * La caja: sombra sobre la mesa, cara de esmalte con su brillo, y el canto redondeado (claro arriba a la izquierda,
 * oscuro abajo a la derecha).
 */
private fun DrawScope.caja(radio: Float) {
    val r = CornerRadius(radio)
    for (k in 1..4) drawRoundRect(Color.Black.copy(alpha = 0.10f), Offset(k * 1.5f, k * 2.5f), size, r)
    drawRoundRect(Brush.linearGradient(listOf(LilaClaro, Lila, LilaSombra), Offset.Zero, Offset(size.width, size.height)), cornerRadius = r)
    val canto = 4.dp.toPx()
    val cara = RoundRect(canto, canto, size.width - canto, size.height - canto, CornerRadius(radio - canto))
    val forma = Path().apply { addRoundRect(cara) }
    clipPath(forma) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFFCDBEEF), Lila, Color(0xFFB09CDB))))
        // Brillo del esmalte: un velo claro arriba a la izquierda y un reflejo ancho y suave en diagonal.
        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), Offset(size.width * 0.12f, size.height * 0.04f), size.width * 0.9f))
        drawRect(
            Brush.linearGradient(
                0.30f to Color.Transparent, 0.36f to Color.White.copy(alpha = 0.10f), 0.40f to Color.White.copy(alpha = 0.16f),
                0.46f to Color.Transparent,
                start = Offset(0f, 0f), end = Offset(size.width, size.height * 0.55f),
            ),
        )
        // Grano de piel de naranja del esmalte: puntitos muy tenues, siempre los mismos.
        val rnd = java.util.Random(5)
        repeat(1400) {
            val p = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)
            drawCircle(if (it % 2 == 0) Color.White.copy(alpha = 0.07f) else LilaSombra.copy(alpha = 0.05f), 0.8f.dp.toPx(), p)
        }
    }
    drawPath(forma, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent, LilaSombra.copy(alpha = 0.6f)), Offset.Zero, Offset(size.width, size.height)), style = Stroke(1.2f.dp.toPx()))
}

/** Hueco en el esmalte: el canto del corte (en sombra arriba, con luz abajo), el fondo, y la sombra que cae dentro. */
private fun DrawScope.hundido(radio: Float, fondo: Brush) {
    val l = 2.5f.dp.toPx()
    drawRoundRect(
        Brush.linearGradient(listOf(LilaSombra, Color(0xFF8C79B8), LilaClaro), Offset.Zero, Offset(size.width * 0.35f, size.height)),
        Offset(-l, -l), Size(size.width + 2 * l, size.height + 2 * l), CornerRadius(radio + l),
    )
    val forma = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radio))) }
    clipPath(forma) {
        drawRect(fondo)
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent), 0f, 16.dp.toPx()))
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), 0f, 9.dp.toPx()))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.07f)), size.height - 3.dp.toPx(), size.height))
    }
}

/** Panel negro hundido: las dos perillas en columnas de ancho fijo y, entre ellas, la luz de «escuchando». */
@Composable
private fun PanelDeControles(ui: Ui, metal: ImageBitmap) {
    Row(
        Modifier.fillMaxWidth()
            .drawBehind { hundido(14.dp.toPx(), Brush.verticalGradient(listOf(Color(0xFF0C0B10), Color(0xFF1C1A22)))) }
            .padding(vertical = 10.dp),
        Arrangement.SpaceEvenly, Alignment.CenterVertically,
    ) {
        Perilla(ui.instrumento, metal)
        LuzEscuchando(ui.activo, metal)
        Perilla(ui.afinacion, metal)
    }
}

/** Selector giratorio: falda moleteada negra y tapa de metal torneado. Su rótulo arriba y el valor elegido debajo. */
@Composable
private fun Perilla(selector: Selector, metal: ImageBitmap) {
    val giro = rememberGiro(selector)
    Column(Modifier.width(132.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(selector.titulo, color = Serigrafia, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 3.sp)
        Canvas(Modifier.size(84.dp).then(giro.gestos)) {
            val u = size.width / 84f
            for (i in 0 until giro.posiciones) {
                val a = Math.toRadians(giro.anguloDe(i).toDouble())
                val elegida = i == selector.elegida
                drawCircle(
                    if (elegida) Hueso else Color(0xFF6E6A78), (if (elegida) 2.6f else 1.9f) * u,
                    Offset(center.x + 39 * u * sin(a).toFloat(), center.y - 39 * u * cos(a).toFloat()),
                )
            }
            dibujarPerilla(giro.grados, u, metal)
        }
        Text(selector.etiqueta, color = Hueso, fontFamily = Mono, fontSize = 12.sp, maxLines = 1, softWrap = false)
    }
}

private fun DrawScope.dibujarPerilla(giro: Float, u: Float, metal: ImageBitmap) {
    // Sombra en el panel, hacia abajo a la derecha.
    drawCircle(Color.Black.copy(alpha = 0.55f), 32 * u, center + Offset(2.5f * u, 4 * u))
    drawCircle(Color.Black.copy(alpha = 0.35f), 34 * u, center + Offset(3.5f * u, 6 * u))
    val falda = lobulos(30, 31 * u, 0.045f, 2)
    rotate(giro) { drawPath(falda, Color(0xFF050505)) }
    // La luz del moleteado no gira: un degradado fijo sobre la falda.
    drawCircle(
        Brush.linearGradient(listOf(Color(0xFF4A4A4E), Color(0xFF141416), Color(0xFF030303)), center + Offset(-24 * u, -24 * u), center + Offset(20 * u, 24 * u)),
        29.4f * u,
    )
    rotate(giro) {
        val dientes = lobulos(30, 29.4f * u, 0.05f, 2)
        drawPath(dientes, Color.Black.copy(alpha = 0.35f), style = Stroke(1.4f * u))
    }
    drawCircle(Color.White.copy(alpha = 0.10f), 29.4f * u, style = Stroke(0.8f * u))
    // Escalón entre la falda y la tapa.
    drawCircle(Color(0xFF020202), 23.5f * u)
    disco(metal, 22 * u)
    rotate(giro) {
        // Marca: muesca blanca en la falda y raya grabada en la tapa (el canto con luz cae abajo a la derecha).
        drawLine(Hueso, Offset(center.x, center.y - 30 * u), Offset(center.x, center.y - 24 * u), 3 * u, StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.7f), Offset(center.x + 0.7f * u, center.y - 19 * u), Offset(center.x + 0.7f * u, center.y - 6 * u), 1.6f * u, StrokeCap.Round)
        drawLine(Color(0xFF1A1A1E), Offset(center.x, center.y - 19.5f * u), Offset(center.x, center.y - 6 * u), 2.2f * u, StrokeCap.Round)
    }
}

/** El piloto rojo en su bisel cromado: late mientras escucha. */
@Composable
private fun LuzEscuchando(activo: Boolean, metal: ImageBitmap) {
    val luz = if (activo) parpadeo(700, 0.25f) else 0f
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier.size(34.dp).semantics { contentDescription = if (activo) t("Escuchando", "Listening") else t("En pausa", "Paused") },
        ) {
            val r = 6.5f.dp.toPx()
            if (luz > 0) {
                drawCircle(Brush.radialGradient(listOf(Rojo.copy(alpha = 0.7f * luz), Color.Transparent), center, size.minDimension / 2), size.minDimension / 2)
            }
            drawCircle(Color.Black.copy(alpha = 0.6f), r + 3.dp.toPx(), center + Offset(1.dp.toPx(), 1.5f.dp.toPx()))
            disco(metal, r + 2.5f.dp.toPx())
            drawCircle(Color(0xFF0A0A0A), r + 0.6f.dp.toPx())
            ledDomo(center, r, Rojo, Color(0xFF4A0C0C), luz)
        }
        Text(t("ESCUCHA", "LISTEN"), color = Serigrafia, fontFamily = Barlow, fontSize = 11.sp, letterSpacing = 2.sp)
    }
}

/** Un LED de cúpula: [encendido] de 0 a 1. El reflejo de la cúpula queda siempre, aun apagado. */
private fun DrawScope.ledDomo(c: Offset, r: Float, color: Color, apagado: Color, encendido: Float) {
    val base = lerp(apagado, color, encendido)
    drawCircle(
        Brush.radialGradient(
            listOf(lerp(base, Color.White, 0.25f + 0.45f * encendido), base, lerp(base, Color.Black, 0.45f)),
            c + Offset(-r * 0.25f, -r * 0.3f), r * 1.25f,
        ),
        r, c,
    )
    drawCircle(Color.White.copy(alpha = 0.35f + 0.3f * encendido), r * 0.26f, c + Offset(-r * 0.36f, -r * 0.4f))
    drawCircle(Color.Black.copy(alpha = 0.5f), r, c, style = Stroke(r * 0.12f))
}

/** El visor: cristal ahumado hundido en el esmalte, con la nota, el desvío en once LEDs y qué hacer con la clavija. */
@Composable
private fun Visor(modifier: Modifier, ui: Ui) {
    val lectura = ui.lectura
    val desvio = ui.desvio
    val tinta = if (ui.afinada) Verde else Hielo
    BoxWithConstraints(
        modifier
            .drawBehind { hundido(12.dp.toPx(), Brush.radialGradient(listOf(Color(0xFF0D1620), Cristal), Offset(size.width / 2, size.height * 0.45f), size.width * 0.7f)) }
            .drawWithContent {
                drawContent()
                // Reflejo del cristal: una franja diagonal muy tenue, arriba a la izquierda.
                val franja = Path().apply {
                    moveTo(0f, size.height * 0.05f); lineTo(size.width * 0.42f, 0f); lineTo(size.width * 0.2f, size.height); lineTo(0f, size.height)
                    close()
                }
                clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(12.dp.toPx()))) }) {
                    drawPath(franja, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent), Offset.Zero, Offset(size.width * 0.4f, size.height)))
                }
            },
    ) {
        // Lo fijo (dos filas de texto, LEDs y márgenes) pide ~112 dp; el resto es para la nota, cuyo renglón mide
        // ~1,32 veces su tamaño. En dp, para que la escala de letra del sistema no la saque del cristal.
        val notaSp = with(LocalDensity.current) { ((maxHeight.value - 112) / 1.32f).coerceIn(28f, 104f).dp.toSp() }
        val brillo = with(LocalDensity.current) { 16.dp.toPx() }
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 11.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(ui.modo, color = Hielo, fontFamily = Mono, fontSize = 14.sp, style = TextStyle(shadow = Shadow(Hielo, Offset.Zero, 8f)))
                Text(
                    lectura?.let { "%.1f Hz".format(it.freq) } ?: "", color = Hielo, fontFamily = Mono, fontSize = 14.sp,
                    style = TextStyle(shadow = Shadow(Hielo, Offset.Zero, 8f)),
                )
            }

            Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
                Text("♭", color = if (desvio != null && desvio < -CENTS_AFINADA) Hielo else HieloApagado, fontSize = 28.sp)
                Text(
                    buildAnnotatedString {
                        val nota = lectura?.nota ?: "--"
                        append(nota.trimEnd { it.isDigit() })
                        withStyle(SpanStyle(fontSize = notaSp * 0.42f)) { append(nota.takeLastWhile { it.isDigit() }) }
                    },
                    Modifier.padding(horizontal = 14.dp),
                    color = if (lectura == null) HieloApagado else tinta,
                    fontFamily = Mono, fontSize = notaSp, lineHeight = notaSp,
                    style = if (lectura == null) TextStyle.Default else TextStyle(shadow = Shadow(tinta, Offset.Zero, brillo)),
                )
                Text("♯", color = if (desvio != null && desvio > CENTS_AFINADA) Hielo else HieloApagado, fontSize = 28.sp)
            }

            val encendido = ui.led
            Canvas(
                Modifier.fillMaxWidth().height(26.dp).semantics {
                    contentDescription = desvio?.let { t("Desvío de ${it.roundToInt()} cents", "${it.roundToInt()} cents off") } ?: t("Sin señal", "No signal")
                },
            ) {
                val paso = size.width / 11
                for (i in 0..10) {
                    val centro = i == 5
                    val extremo = i <= 2 || i >= 8
                    val (color, apagado) = when {
                        centro -> Verde to VerdeApagado
                        extremo -> Rojo to RojoApagado
                        else -> Ambar to AmbarApagado
                    }
                    val c = Offset(paso * (i + 0.5f), size.height / 2)
                    val r = (if (centro) 8.5f else 6.5f).dp.toPx()
                    val luce = i == encendido
                    if (luce) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f), Color.Transparent), c, r * 3.2f), r * 3.2f, c)
                    drawCircle(Color(0xFF1E2228), r + 1.5f.dp.toPx(), c)
                    ledDomo(c, r, color, apagado, if (luce) 1f else 0f)
                }
            }

            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("−50", color = Hielo.copy(alpha = 0.75f), fontFamily = Mono, fontSize = 13.sp)
                Text(
                    ui.mensaje, color = tinta, fontFamily = Mono, fontSize = 14.sp,
                    style = TextStyle(shadow = Shadow(tinta, Offset.Zero, 8f)),
                )
                Text("+50", color = Hielo.copy(alpha = 0.75f), fontFamily = Mono, fontSize = 13.sp)
            }
        }
    }
}

/**
 * Tecla de goma en su hueco del esmalte, con su LED. Fijada, la cara baja dentro del hueco y se marca con un aro;
 * el contorno sigue midiendo lo mismo que el de las demás.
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
                val radio = 10.dp.toPx()
                hundido(radio, Brush.verticalGradient(listOf(Color(0xFF050505), Color(0xFF151418))))
                val m = 3.dp.toPx()
                val baja = if (tecla.fijada) 2.dp.toPx() else 0f
                val cara = Size(size.width - 2 * m, size.height - 2 * m - 2.dp.toPx())
                translate(m, m + baja) {
                    drawRoundRect(Color.Black.copy(alpha = 0.7f), Offset(0f, 2.dp.toPx()), cara, CornerRadius(radio - m))
                    drawRoundRect(
                        Brush.verticalGradient(
                            if (tecla.fijada) listOf(Color(0xFF242428), Color(0xFF111114))
                            else listOf(Color(0xFF3A3A40), Color(0xFF1A1A1E), Color(0xFF121215)),
                            0f, cara.height,
                        ),
                        size = cara, cornerRadius = CornerRadius(radio - m),
                    )
                    if (!tecla.fijada) {
                        drawRoundRect(
                            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent), 0f, cara.height * 0.6f),
                            size = cara, cornerRadius = CornerRadius(radio - m), style = Stroke(1.dp.toPx()),
                        )
                    }
                }
                if (tecla.fijada) {
                    drawRoundRect(Hueso, Offset(1.dp.toPx(), 1.dp.toPx()), Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()), CornerRadius(radio), style = Stroke(2.dp.toPx()))
                }
            },
    ) {
        Row(
            Modifier.fillMaxSize().padding(top = if (tecla.fijada) 2.dp else 0.dp, bottom = 2.dp),
            Arrangement.Center, Alignment.CenterVertically,
        ) {
            val brillo = if (tecla.fijada) luz else 1f
            Canvas(Modifier.size(9.dp)) {
                val r = size.minDimension / 2
                if (encendida) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f * brillo), Color.Transparent), center, r * 3.4f), r * 3.4f)
                ledDomo(center, r, color, Color(0xFF2E2E32), if (encendida) brillo else 0f)
            }
            Spacer(Modifier.width(5.dp))
            Text(tecla.nota, color = Hueso, fontFamily = Bungee, fontSize = 14.sp)
        }
    }
}

/**
 * El pisador: bisagra cromada arriba y una placa de goma con canto liso y estrías, que se hunde un poco al pisarla.
 * La goma es una textura en mosaico (res/drawable-nodpi/goma_pisador.webp, generada con herramientas/goma.py).
 */
@Composable
private fun Pisador(modifier: Modifier, ui: Ui, metal: ImageBitmap) {
    val goma = ImageBitmap.imageResource(R.drawable.goma_pisador)
    val densidad = LocalDensity.current.density
    val pincel = remember(goma, densidad) {
        // Una estría cada ~10 dp, sea cual sea la densidad de la pantalla.
        val escala = 10f * densidad / 32f
        ShaderBrush(
            BitmapShader(goma.asAndroidBitmap(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                .apply { setLocalMatrix(Matrix().apply { setScale(escala, escala) }) },
        )
    }
    val toque = remember { MutableInteractionSource() }
    val pisado by toque.collectIsPressedAsState()
    Box(modifier) {
        Canvas(
            Modifier.fillMaxSize()
                .clickable(toque, indication = null, role = Role.Button, onClick = ui.alPausar)
                .semantics { contentDescription = if (ui.activo) t("Pausar la escucha", "Pause listening") else t("Reanudar la escucha", "Resume listening") },
        ) {
            val bisagra = 12.dp.toPx()
            val baja = if (pisado) 2.dp.toPx() else 0f
            val radio = 18.dp.toPx()
            val placa = Size(size.width, size.height - bisagra * 0.5f)

            // Sombra de la placa sobre el esmalte (más corta cuando está pisada).
            val sombra = if (pisado) 1.5f else 3f
            for (k in 1..4) {
                drawRoundRect(LilaSombra.copy(alpha = 0.16f), Offset(k * sombra * 0.4f, bisagra * 0.5f + k * sombra), placa, CornerRadius(radio))
            }

            translate(0f, bisagra * 0.5f + baja) {
                // Canto de goma lisa, con el bisel: claro arriba a la izquierda y oscuro abajo a la derecha.
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF222226), Color(0xFF101012), Color(0xFF09090A)), 0f, placa.height), size = placa, cornerRadius = CornerRadius(radio))
                drawRoundRect(
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.04f), Color.Black.copy(alpha = 0.6f)), Offset.Zero, Offset(placa.width, placa.height)),
                    Offset(1.dp.toPx(), 1.dp.toPx()), Size(placa.width - 2.dp.toPx(), placa.height - 2.dp.toPx()), CornerRadius(radio), style = Stroke(2.dp.toPx()),
                )
                // Campo estriado, un escalón más abajo que el canto.
                val m = 14.dp.toPx()
                val campo = RoundRect(m, m + bisagra * 0.4f, placa.width - m, placa.height - m, CornerRadius(radio - m * 0.6f))
                val forma = Path().apply { addRoundRect(campo) }
                clipPath(forma) {
                    drawRect(pincel)
                    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent), campo.top, campo.top + 10.dp.toPx()))
                    drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), campo.left, campo.left + 7.dp.toPx()))
                    // La luz cae de arriba a la izquierda sobre toda la placa.
                    drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.22f)), Offset.Zero, Offset(placa.width, placa.height)))
                }
                drawPath(forma, Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.White.copy(alpha = 0.16f)), Offset(0f, campo.top), Offset(placa.width * 0.3f, campo.bottom)), style = Stroke(1.5f.dp.toPx()))
            }

            // Bisagra de piano cromada, de lado a lado, con sus nudillos.
            val x0 = radio * 0.8f
            val x1 = size.width - radio * 0.8f
            val y0 = 0f
            drawRoundRect(Color.Black.copy(alpha = 0.45f), Offset(x0 + 1.dp.toPx(), y0 + 2.5f.dp.toPx()), Size(x1 - x0, bisagra), CornerRadius(bisagra / 2))
            drawRoundRect(
                Brush.verticalGradient(
                    0f to Color(0xFF4C4C52), 0.22f to Color(0xFFF4F4F8), 0.42f to Color(0xFFB8B8C0), 0.75f to Color(0xFF5E5E66), 1f to Color(0xFF2A2A2E),
                    startY = y0, endY = y0 + bisagra,
                ),
                Offset(x0, y0), Size(x1 - x0, bisagra), CornerRadius(bisagra / 2),
            )
            val nudillos = 7
            for (k in 1 until nudillos) {
                val x = x0 + (x1 - x0) * k / nudillos
                drawLine(Color(0xFF1E1E22), Offset(x, y0 + 1), Offset(x, y0 + bisagra - 1), 1.2f.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.5f), Offset(x + 1.3f.dp.toPx(), y0 + 2), Offset(x + 1.3f.dp.toPx(), y0 + bisagra - 2), 0.8f.dp.toPx())
            }
            for (x in listOf(x0 + bisagra * 0.9f, x1 - bisagra * 0.9f)) tornillo(metal, Offset(x, y0 + bisagra / 2), bisagra * 0.34f, 20f)
        }

        if (ui.aviso.isNotEmpty()) {
            Text(
                ui.aviso,
                Modifier.align(Alignment.Center).padding(horizontal = 28.dp)
                    .background(Color(0xEE0B0B0D), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                color = Hueso, fontFamily = Barlow, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

/** Tornillo de cabeza en cruz, con la textura de metal y su sombra sobre el esmalte. */
private fun DrawScope.tornillo(metal: ImageBitmap, c: Offset, r: Float, giro: Float) {
    drawCircle(LilaSombra.copy(alpha = 0.55f), r * 1.02f, c + Offset(r * 0.12f, r * 0.2f))
    drawCircle(Color(0xFF2C2440), r * 0.98f, c)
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
