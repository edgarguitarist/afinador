package com.edgarguitarist.afinador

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Caja de chapa de aluminio cepillado, placa negra arriba con las perillas, etiqueta violeta con el visor y los
// LEDs, teclas de goma y un pulsador de pie metálico. La luz viene de arriba a la izquierda en todas las piezas.

private val Violeta = Color(0xFF6A34B4)
private val VioletaClaro = Color(0xFF8C5AD6)
private val VioletaOscuro = Color(0xFF3E1A73)
private val Tinta = Color(0xFF26272B) // serigrafía sobre el aluminio
private val Blanco = Color(0xFFF4F2EC)

/** Dirección de la luz (arriba a la izquierda), normalizada. */
private val LUZ = Offset(-0.6f, -0.8f)

@Composable
fun TemaAluminio(ui: Ui) {
    val aluminio = ImageBitmap.imageResource(R.drawable.aluminio_cepillado)
    val cepillado = remember(aluminio) { ShaderBrush(ImageShader(aluminio, TileMode.Repeated, TileMode.Repeated)) }
    val forma = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(12.dp)) {
        Box(
            Modifier.fillMaxSize()
                .drawBehind { sombraCaja(22.dp.toPx()) }
                .clip(forma)
                .drawBehind { chapa(cepillado, 22.dp.toPx()) },
        ) {
            Column(
                Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 30.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlacaNegra(ui, cepillado)
                Etiqueta(Modifier.weight(1f).fillMaxWidth(), ui)

                // La fila de cuerdas ocupa siempre su sitio: en LIBRE queda vacía, para que nada se recoloque.
                BoxWithConstraints(Modifier.fillMaxWidth().height(54.dp)) {
                    val anchoTecla = (maxWidth - 8.dp * 5) / 6 // siempre lo que con seis; con menos, centradas
                    val luz = parpadeo(450)
                    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                        ui.teclas.forEachIndexed { i, tecla -> TeclaDeGoma(Modifier.width(anchoTecla), tecla, luz) { ui.alFijar(i) } }
                    }
                }

                Row(Modifier.fillMaxWidth().height(84.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            t("LA = ${ui.a4} Hz", "A4 = ${ui.a4} Hz"),
                            Modifier.clip(RoundedCornerShape(6.dp))
                                .clickable(onClickLabel = t("Cambiar la calibración", "Change the calibration"), role = Role.Button, onClick = ui.alCalibrar)
                                .drawBehind { marcoSerigrafiado() }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            color = Tinta, fontFamily = Mono, fontSize = 14.sp, letterSpacing = 1.sp, maxLines = 1, softWrap = false,
                        )
                    }
                    Pulsador(ui.activo, ui.alPausar)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LuzEscucha(ui.activo) }
                }
            }
            Tornillo(Modifier.align(Alignment.TopStart).padding(9.dp), 25f)
            Tornillo(Modifier.align(Alignment.TopEnd).padding(9.dp), -40f)
            Tornillo(Modifier.align(Alignment.BottomStart).padding(9.dp), 70f)
            Tornillo(Modifier.align(Alignment.BottomEnd).padding(9.dp), 5f)
        }
    }
}

/** Sombra de la caja sobre la mesa: cae abajo a la derecha, difusa (capas superpuestas). */
private fun DrawScope.sombraCaja(radio: Float) {
    val d = 1.dp.toPx()
    for (k in 1..6) {
        val e = k * 2.2f * d
        drawRoundRect(
            Color.Black.copy(alpha = 0.11f), Offset(-e * 0.3f + 3 * d, -e * 0.3f + 5 * d), Size(size.width + e * 0.6f, size.height + e * 0.6f),
            CornerRadius(radio + e),
        )
    }
}

/**
 * La chapa: la textura cepillada en mosaico, el reflejo estirado a lo ancho de las vetas (cepillado horizontal: la
 * luz se alarga en vertical), y el canto redondeado, claro hacia la luz y oscuro al otro lado.
 */
private fun DrawScope.chapa(cepillado: Brush, radio: Float) {
    drawRect(cepillado)
    drawRect(
        Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.10f), 0.16f to Color.White.copy(alpha = 0.0f),
            0.3f to Color.White.copy(alpha = 0.30f), 0.44f to Color.White.copy(alpha = 0.0f),
            0.72f to Color.Black.copy(alpha = 0.06f), 0.86f to Color.White.copy(alpha = 0.10f),
            1f to Color.Black.copy(alpha = 0.16f),
        ),
    )
    drawRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.14f))),
    )
    val canto = 7.dp.toPx()
    val diagonal = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.75f), 0.45f to Color.White.copy(alpha = 0.12f),
        0.55f to Color.Black.copy(alpha = 0.12f), 1f to Color.Black.copy(alpha = 0.55f),
        start = Offset.Zero, end = Offset(size.width * 0.35f, size.height),
    )
    drawRoundRect(diagonal, cornerRadius = CornerRadius(radio), style = Stroke(canto * 2))
    // El pliegue donde el canto se vuelve cara plana: una línea oscura fina y, pegada, una clara.
    val d = 1.dp.toPx()
    drawRoundRect(
        Color.Black.copy(alpha = 0.22f), Offset(canto, canto), Size(size.width - 2 * canto, size.height - 2 * canto),
        CornerRadius(radio - canto), style = Stroke(d),
    )
    drawRoundRect(
        Color.White.copy(alpha = 0.35f), Offset(canto + d, canto + d), Size(size.width - 2 * canto - 2 * d, size.height - 2 * canto - 2 * d),
        CornerRadius(radio - canto), style = Stroke(d * 0.8f),
    )
}

/** Un marco fino serigrafiado alrededor de un rótulo, en la tinta del aluminio. */
private fun DrawScope.marcoSerigrafiado() {
    val d = 1.dp.toPx()
    drawRoundRect(Tinta, Offset(d / 2, d / 2), Size(size.width - d, size.height - d), CornerRadius(4 * d), style = Stroke(1.3f * d))
}

/** Placa de aluminio anodizado negro, atornillada encima de la caja, con las dos perillas y sus rótulos. */
@Composable
private fun PlacaNegra(ui: Ui, cepillado: Brush) {
    val forma = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth()
            .drawBehind {
                val d = 1.dp.toPx()
                for (k in 1..3) drawRoundRect(
                    Color.Black.copy(alpha = 0.16f), Offset(1.5f * d * k, 2f * d * k), size, CornerRadius(12.dp.toPx() + k * d),
                )
            }
            .clip(forma)
            .drawBehind {
                // El mismo cepillado bajo un anodizado negro: apenas se adivinan las vetas.
                drawRect(cepillado)
                drawRect(Color(0xFF0E0E10).copy(alpha = 0.82f))
                drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent), Offset.Zero, Offset(size.width * 0.5f, size.height)))
                val d = 1.dp.toPx()
                drawRoundRect(
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.05f), Color.Black), Offset.Zero, Offset(size.width * 0.3f, size.height)),
                    cornerRadius = CornerRadius(12.dp.toPx()), style = Stroke(2.4f * d),
                )
                // Filete serigrafiado que separa las dos perillas.
                drawLine(Blanco.copy(alpha = 0.3f), Offset(size.width / 2, 22 * d), Offset(size.width / 2, size.height - 22 * d), d)
                val m = 11 * d
                for (c in listOf(Offset(m, m), Offset(size.width - m, m), Offset(m, size.height - m), Offset(size.width - m, size.height - m))) {
                    tornilloAllen(c, 4.5f * d)
                }
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Perilla(Modifier.weight(1f), ui.instrumento)
        Perilla(Modifier.weight(1f), ui.afinacion)
    }
}

/**
 * Selector giratorio en columna de ancho fijo: rótulo, perilla y el valor elegido en una ventanilla.
 */
@Composable
private fun Perilla(modifier: Modifier, selector: Selector) {
    val giro = rememberGiro(selector)
    val metal = metalTorneado()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(selector.titulo, color = Blanco, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 3.sp, maxLines = 1)
        Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(104.dp).then(giro.gestos)) {
                val r = size.minDimension / 2
                // La escala serigrafiada en la placa: una raya por posición, la elegida más larga.
                for (i in 0 until giro.posiciones) {
                    val a = Math.toRadians(giro.anguloDe(i).toDouble())
                    val dir = Offset(sin(a).toFloat(), -cos(a).toFloat())
                    val elegida = i == selector.elegida
                    drawLine(
                        if (elegida) Blanco else Blanco.copy(alpha = 0.55f),
                        center + dir * (r * 0.84f), center + dir * (r * (if (elegida) 0.99f else 0.93f)),
                        (if (elegida) 2.6f else 1.6f) * 1.dp.toPx(), StrokeCap.Round,
                    )
                }
                dibujarPerilla(giro.grados, r * 0.74f, metal)
            }
        }
        Text(
            selector.etiqueta,
            Modifier.background(Color(0xFF050506), RoundedCornerShape(3.dp))
                .drawBehind {
                    drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = CornerRadius(3.dp.toPx()), style = Stroke(1.dp.toPx()))
                }
                .padding(horizontal = 8.dp, vertical = 3.dp),
            color = Blanco, fontFamily = Mono, fontSize = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
        )
    }
}

/**
 * Perilla de radio [r]: falda negra con su raya blanca, cuerpo moleteado de goma dura, y tapa de metal torneado
 * con la marca grabada. Lo que gira es la geometría; las luces y sombras están en el espacio de la pantalla.
 */
private fun DrawScope.dibujarPerilla(giro: Float, r: Float, metal: ImageBitmap) {
    // Sombra sobre la placa, abajo a la derecha.
    drawCircle(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent), center + Offset(r * 0.1f, r * 0.16f), r * 1.18f),
        r * 1.18f, center + Offset(r * 0.1f, r * 0.16f),
    )
    // Falda.
    drawCircle(Color(0xFF060606), r)
    drawCircle(
        Brush.linearGradient(listOf(Color(0xFF3A3A3C), Color(0xFF0C0C0D)), center + Offset(-r, -r), center + Offset(r, r)),
        r * 0.96f,
    )
    rotate(giro) {
        drawLine(Blanco, Offset(center.x, center.y - r * 0.95f), Offset(center.x, center.y - r * 0.78f), r * 0.07f, StrokeCap.Round)
    }
    // Cuerpo moleteado: el contorno dentado gira; su sombreado (claro hacia la luz) está fijo en la pantalla.
    val dentado = lobulos(36, r * 0.82f, 0.05f, 2)
    rotate(giro) {
        drawPath(
            dentado,
            Brush.linearGradient(listOf(Color(0xFF6A6C70), Color(0xFF26272A), Color(0xFF0A0A0B)), center + Offset(-r * 0.7f, -r * 0.7f), center + Offset(r * 0.7f, r * 0.7f)),
        )
    }
    // Las estrías del canto: surcos oscuros entre los dientes.
    for (k in 0 until 36) {
        val a = Math.toRadians((k * 10f + 5f + giro).toDouble())
        val dir = Offset(sin(a).toFloat(), -cos(a).toFloat())
        drawLine(Color.Black.copy(alpha = 0.7f), center + dir * (r * 0.7f), center + dir * (r * 0.79f), r * 0.03f)
    }
    // Cara de arriba del cuerpo: un anillo liso, algo más claro hacia la luz, con su filo brillante.
    drawCircle(
        Brush.linearGradient(listOf(Color(0xFF3A3B3E), Color(0xFF151517)), center + Offset(-r * 0.6f, -r * 0.6f), center + Offset(r * 0.6f, r * 0.6f)),
        r * 0.7f,
    )
    drawCircle(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.5f)), center + Offset(-r * 0.6f, -r * 0.6f), center + Offset(r * 0.6f, r * 0.6f)),
        r * 0.7f, style = Stroke(r * 0.03f),
    )
    // Tapa: canto oscuro, metal torneado y la marca grabada (sombra dentro del surco, filo claro abajo).
    drawCircle(Color(0xFF050505), r * 0.6f)
    disco(metal, r * 0.56f)
    val a = Math.toRadians(giro.toDouble())
    val dir = Offset(sin(a).toFloat(), -cos(a).toFloat())
    val d = 1.dp.toPx()
    drawLine(Color.White.copy(alpha = 0.7f), center + dir * (r * 0.12f) + Offset(0.6f * d, 0.8f * d), center + dir * (r * 0.5f) + Offset(0.6f * d, 0.8f * d), r * 0.06f, StrokeCap.Round)
    drawLine(Color(0xFF1A1A1C), center + dir * (r * 0.12f), center + dir * (r * 0.5f), r * 0.065f, StrokeCap.Round)
}

/** La etiqueta de color pegada en la caja: rótulo, visor, LEDs del desvío y su escala. */
@Composable
private fun Etiqueta(modifier: Modifier, ui: Ui) {
    val forma = RoundedCornerShape(14.dp)
    Column(
        modifier
            .drawBehind {
                val d = 1.dp.toPx()
                drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(d, 1.5f * d), size, CornerRadius(14.dp.toPx()))
            }
            .clip(forma)
            .drawBehind { esmalte() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                t("AFINADOR", "TUNER"),
                Modifier.clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = t("Cambiar de tema", "Change theme"), role = Role.Button, onClick = ui.alCambiarTema)
                    .padding(horizontal = 6.dp),
                color = Blanco, fontFamily = Bungee, fontSize = 40.sp, lineHeight = 44.sp, maxLines = 1,
                style = TextStyle(shadow = Shadow(VioletaOscuro, Offset(3f, 4f), 0f)),
            )
            PistaTemas(Blanco, Modifier.clip(RoundedCornerShape(50)).clickable(onClickLabel = t("Cambiar de tema", "Change theme"), role = Role.Button, onClick = ui.alCambiarTema))
            // Hueco fijo de dos renglones: el subtítulo, o el aviso si lo hay (sin mover el visor).
            Box(Modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.Center) {
                if (ui.aviso.isEmpty()) {
                    Text(t("CROMÁTICO · PARA CUERDAS", "CHROMATIC · FOR STRINGS"), color = Blanco.copy(alpha = 0.85f), fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 3.sp, maxLines = 1)
                } else {
                    Text(
                        ui.aviso, color = Blanco, fontFamily = Barlow, fontSize = 13.sp, lineHeight = 14.sp, textAlign = TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // Con mucho alto, el visor no pasa de 250 dp (la nota no crece más que el ancho) y el sobrante se reparte
        // entre las piezas de la etiqueta en vez de quedar como cristal negro vacío.
        Visor(Modifier.weight(1f, fill = false).heightIn(max = 250.dp).fillMaxWidth(), ui)
        Column(Modifier.padding(top = 12.dp)) { Desvio(ui) }
    }
}

/** Esmalte violeta con brillo de laca: degradado hacia la luz, una franja de reflejo y un filete blanco impreso. */
private fun DrawScope.esmalte() {
    val d = 1.dp.toPx()
    drawRect(Brush.linearGradient(listOf(VioletaClaro, Violeta, VioletaOscuro), Offset.Zero, Offset(size.width, size.height)))
    drawRect(
        Brush.linearGradient(
            0f to Color.Transparent, 0.32f to Color.Transparent, 0.36f to Color.White.copy(alpha = 0.10f),
            0.48f to Color.White.copy(alpha = 0.04f), 0.5f to Color.Transparent, 1f to Color.Transparent,
            start = Offset.Zero, end = Offset(size.width, size.height * 0.7f),
        ),
    )
    drawRoundRect(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), Color.Transparent, Color.Black.copy(alpha = 0.4f)), Offset.Zero, Offset(size.width * 0.4f, size.height)),
        cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(2 * d),
    )
    val m = 6 * d
    drawRoundRect(
        Blanco.copy(alpha = 0.8f), Offset(m, m), Size(size.width - 2 * m, size.height - 2 * m), CornerRadius(9 * d), style = Stroke(1.2f * d),
    )
}

/** La ventana del visor: cristal oscuro en un bisel cromado, con la nota, el modo, la frecuencia y el mensaje. */
@Composable
private fun Visor(modifier: Modifier, ui: Ui) {
    val lectura = ui.lectura
    val desvio = ui.desvio
    val forma = RoundedCornerShape(10.dp)
    val color = if (ui.afinada) Verde else Ambar
    BoxWithConstraints(
        modifier.clip(forma).drawBehind { cristal() }.padding(5.dp),
    ) {
        // Lo fijo (dos renglones de 14 sp, márgenes) pide ~70 dp; el resto es para la nota, cuyo renglón mide ~1,32
        // veces su tamaño. En dp, para que la escala de letra del sistema no la saque del cristal. Por el ancho:
        // «C#4» con el bemol y el sostenido a los lados ronda 1,45 em más los márgenes.
        val porAlto = (maxHeight.value - 70) / 1.32f
        val porAncho = (maxWidth.value - 50) / 1.45f
        val notaSp = with(LocalDensity.current) { minOf(porAlto, porAncho).coerceIn(30f, 160f).dp.toSp() }
        val brillo = with(LocalDensity.current) { 18.dp.toPx() }
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(ui.modo, color = Ambar, fontFamily = Mono, fontSize = 14.sp, maxLines = 1)
                Text(lectura?.let { "%.1f Hz".format(it.freq) } ?: "", color = Ambar, fontFamily = Mono, fontSize = 14.sp, maxLines = 1)
            }
            Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
                Text("♭", color = if (desvio != null && desvio < -CENTS_AFINADA) Ambar else AmbarApagado, fontSize = notaSp * 0.3f)
                Text(
                    buildAnnotatedString {
                        val nota = lectura?.nota ?: "--"
                        append(nota.trimEnd { it.isDigit() })
                        withStyle(SpanStyle(fontSize = notaSp * 0.42f)) { append(nota.takeLastWhile { it.isDigit() }) }
                    },
                    Modifier.padding(horizontal = 10.dp),
                    color = if (lectura == null) AmbarApagado else color,
                    fontFamily = Mono, fontSize = notaSp, lineHeight = notaSp, maxLines = 1, softWrap = false,
                    style = if (lectura == null) TextStyle.Default else TextStyle(shadow = Shadow(color, Offset.Zero, brillo)),
                )
                Text("♯", color = if (desvio != null && desvio > CENTS_AFINADA) Ambar else AmbarApagado, fontSize = notaSp * 0.3f)
            }
            Text(
                ui.mensaje, Modifier.fillMaxWidth(), color = if (ui.afinada) Verde else Ambar, fontFamily = Mono, fontSize = 14.sp,
                textAlign = TextAlign.Center, maxLines = 1,
            )
        }
    }
}

/** Bisel cromado (claro arriba a la izquierda), cristal negro con sombra interior arriba y un reflejo en diagonal. */
private fun DrawScope.cristal() {
    val d = 1.dp.toPx()
    val radio = CornerRadius(10.dp.toPx())
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFFF2F3F5), Color(0xFF8D9096), Color(0xFF3A3C40), Color(0xFFB8BBC0)), Offset.Zero, Offset(size.width * 0.5f, size.height)),
        cornerRadius = radio,
    )
    val b = 4 * d
    drawRoundRect(Color(0xFF0B0907), Offset(b, b), Size(size.width - 2 * b, size.height - 2 * b), CornerRadius(7 * d))
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent), b, b + 14 * d),
        Offset(b, b), Size(size.width - 2 * b, 14 * d), CornerRadius(7 * d),
    )
    val reflejo = Path().apply {
        moveTo(b, b); lineTo(size.width * 0.42f, b); lineTo(size.width * 0.16f, size.height - b); lineTo(b, size.height - b); close()
    }
    drawPath(reflejo, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.015f)), Offset.Zero, Offset(size.width * 0.3f, size.height)))
}

/** Once LEDs redondos de 10 cents en su engaste cromado, con la escala impresa debajo. */
@Composable
private fun Desvio(ui: Ui) {
    val encendido = ui.led
    Row(
        Modifier.fillMaxWidth().height(34.dp).semantics {
            contentDescription = ui.desvio?.let { t("Desvío de ${it.roundToInt()} cents", "${it.roundToInt()} cents off") } ?: t("Sin señal", "No signal")
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0..10) {
            val centro = i == 5
            val extremo = i <= 2 || i >= 8
            val color = when {
                centro -> Verde
                extremo -> Rojo
                else -> Ambar
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Led(color, i == encendido, if (centro) 30.dp else 24.dp)
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        listOf("−50", "", "", "", "", "0", "", "", "", "", "+50").forEach {
            Text(it, Modifier.weight(1f), color = Blanco, fontFamily = Barlow, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        }
    }
}

/** Un LED de cúpula en un engaste cromado. Apagado se ve el color oscuro del plástico; encendido, brilla y alumbra. */
@Composable
private fun Led(color: Color, encendido: Boolean, diametro: Dp, intensidad: Float = 1f) {
    Canvas(
        Modifier.size(diametro).then(if (encendido) Modifier.resplandor(color.copy(alpha = intensidad), diametro).resplandor(color.copy(alpha = intensidad), diametro * 0.3f) else Modifier),
    ) {
        val r = size.minDimension / 2
        drawCircle(Color.Black.copy(alpha = 0.45f), r, center + Offset(r * 0.06f, r * 0.1f))
        drawCircle(Brush.linearGradient(listOf(Color(0xFFF4F5F7), Color(0xFF6E7176), Color(0xFFC9CCD0)), Offset.Zero, Offset(size.width, size.height)), r * 0.98f)
        drawCircle(Color(0xFF111113), r * 0.74f)
        val lente = r * 0.66f
        val apagado = lerp(color, Color.Black, 0.72f)
        val cara = if (encendido) lerp(apagado, color, intensidad) else apagado
        drawCircle(
            Brush.radialGradient(
                listOf(lerp(cara, Color.White, if (encendido) 0.55f * intensidad else 0.08f), cara, lerp(cara, Color.Black, 0.35f)),
                center + Offset(-lente * 0.2f, -lente * 0.25f), lente * 1.3f,
            ),
            lente,
        )
        drawCircle(Color.White.copy(alpha = 0.55f), lente * 0.22f, center + Offset(-lente * 0.38f, -lente * 0.42f))
    }
}

/** La luz de «escuchando»: parpadea mientras escucha. */
@Composable
private fun LuzEscucha(activo: Boolean) {
    val luz = parpadeo(700, 0.2f)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Led(Color(0xFFFF2A2A), activo, 22.dp, if (activo) luz else 0f)
        Text(t("ESCUCHANDO", "LISTENING"), color = Tinta, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 2.sp, maxLines = 1)
    }
}

/**
 * Tecla de goma en su hueco de la chapa. Fijada, se hunde dentro del hueco y el hueco lleva un filete blanco, pero el
 * contorno mide lo mismo que el de las demás.
 */
@Composable
private fun TeclaDeGoma(modifier: Modifier, tecla: Tecla, luz: Float, alPulsar: () -> Unit) {
    val encendida = tecla.afinada || tecla.sonando || tecla.fijada
    val color = if (tecla.afinada) Verde else Ambar
    val hundida = if (tecla.fijada) 3.dp else 0.dp
    Box(
        modifier.fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = alPulsar)
            .semantics {
                contentDescription = t("Cuerda ${tecla.numero}, ${tecla.completa}", "String ${tecla.numero}, ${tecla.completa}") +
                    (if (tecla.afinada) t(", afinada", ", in tune") else "") + (if (tecla.fijada) t(", fijada", ", locked") else "")
            }
            .drawBehind {
                val d = 1.dp.toPx()
                val radio = CornerRadius(12 * d)
                // El hueco en la chapa: sombra arriba a la izquierda, filo claro abajo a la derecha.
                drawRoundRect(Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.White.copy(alpha = 0.7f)), Offset.Zero, Offset(size.width * 0.4f, size.height)), cornerRadius = radio)
                drawRoundRect(Color(0xFF0A0A0B), Offset(1.5f * d, 1.5f * d), Size(size.width - 3 * d, size.height - 3 * d), CornerRadius(11 * d))
                if (tecla.fijada) drawRoundRect(Blanco, cornerRadius = radio, style = Stroke(2 * d))
                // La goma: mate, con el lomo redondeado (claro arriba, oscuro abajo) y algo de sombra propia.
                val m = 4 * d
                val arriba = m + hundida.toPx()
                val alto = size.height - 2 * m - 2 * d
                drawRoundRect(Color.Black.copy(alpha = 0.6f), Offset(m + d, arriba + 2 * d), Size(size.width - 2 * m, alto), CornerRadius(9 * d))
                val base = if (tecla.fijada) Color(0xFF242426) else Color(0xFF333336)
                drawRoundRect(
                    Brush.verticalGradient(listOf(lerp(base, Color.White, 0.18f), base, lerp(base, Color.Black, 0.5f)), arriba, arriba + alto),
                    Offset(m, arriba), Size(size.width - 2 * m, alto), CornerRadius(9 * d),
                )
                drawRoundRect(
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), Offset(m, arriba), Offset(m + size.width * 0.3f, arriba + alto)),
                    Offset(m, arriba), Size(size.width - 2 * m, alto), CornerRadius(9 * d), style = Stroke(d),
                )
            }
            .padding(top = hundida),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(8.dp).then(if (encendida) Modifier.resplandor(color.copy(alpha = if (tecla.fijada) luz else 1f), 8.dp) else Modifier)
                    .clip(RoundedCornerShape(50)).background(if (encendida) color.copy(alpha = if (tecla.fijada) 0.35f + 0.65f * luz else 1f) else Color(0xFF3A3A3A)),
            )
            Spacer(Modifier.width(5.dp))
            Text(tecla.nota, color = Blanco, fontFamily = Bungee, fontSize = 15.sp, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * Pulsador de pie pequeño: tuerca hexagonal con sus caras iluminadas según la luz, arandela y el botón de metal
 * torneado en el centro.
 */
@Composable
private fun Pulsador(activo: Boolean, alPisar: () -> Unit) {
    val metal = metalTorneado()
    Canvas(
        Modifier.size(84.dp).clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = alPisar)
            .semantics { contentDescription = if (activo) t("Pausar la escucha", "Pause listening") else t("Reanudar la escucha", "Resume listening") },
    ) {
        val r = size.minDimension / 2
        drawCircle(
            Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), center + Offset(r * 0.08f, r * 0.12f), r),
            r, center + Offset(r * 0.08f, r * 0.12f),
        )
        // Tuerca: hexágono exterior, uno interior más chico, y entre ambos seis caras en chaflán.
        val fuera = r * 0.86f
        val dentro = r * 0.7f
        fun vertice(k: Int, radio: Float): Offset {
            val a = Math.toRadians(30.0 + 60 * k)
            return center + Offset(radio * cos(a).toFloat(), radio * sin(a).toFloat())
        }
        for (k in 0 until 6) {
            val a0 = vertice(k, fuera); val a1 = vertice(k + 1, fuera)
            val b0 = vertice(k, dentro); val b1 = vertice(k + 1, dentro)
            val normal = ((a0 + a1) / 2f - center).let { it / it.getDistance() }
            val luz = (normal.x * LUZ.x + normal.y * LUZ.y) * 0.5f + 0.5f
            val cara = Path().apply { moveTo(a0.x, a0.y); lineTo(a1.x, a1.y); lineTo(b1.x, b1.y); lineTo(b0.x, b0.y); close() }
            drawPath(cara, lerp(Color(0xFF3C3F44), Color(0xFFE9EBEE), luz))
        }
        val tapa = Path().apply { for (k in 0 until 6) vertice(k, dentro).let { if (k == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) }; close() }
        drawPath(tapa, Brush.linearGradient(listOf(Color(0xFFD5D8DC), Color(0xFF8E9298), Color(0xFFB4B8BD)), center - Offset(r, r), center + Offset(r, r)))
        // Arandela y botón.
        drawCircle(Color(0xFF1C1D20), r * 0.56f)
        drawCircle(
            Brush.linearGradient(listOf(Color(0xFFF0F1F3), Color(0xFF5F6268)), center - Offset(r * 0.5f, r * 0.5f), center + Offset(r * 0.5f, r * 0.5f)),
            r * 0.52f,
        )
        drawCircle(Color(0xFF0E0E10), r * 0.44f)
        disco(metal, r * 0.41f)
    }
}

/** Tornillo de estrella avellanado, de metal torneado. */
@Composable
private fun Tornillo(modifier: Modifier, giro: Float) {
    val metal = metalTorneado()
    Canvas(modifier.size(15.dp)) {
        val r = size.minDimension / 2
        // El avellanado: el borde del hueco queda en sombra hacia la luz y claro al otro lado.
        drawCircle(Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.White.copy(alpha = 0.8f)), Offset.Zero, Offset(size.width, size.height)), r)
        disco(metal, r * 0.84f)
        val d = 1.dp.toPx()
        rotate(giro) {
            for (vertical in listOf(false, true)) {
                val a = if (vertical) Offset(center.x, center.y - r * 0.55f) else Offset(center.x - r * 0.55f, center.y)
                val b = if (vertical) Offset(center.x, center.y + r * 0.55f) else Offset(center.x + r * 0.55f, center.y)
                drawLine(Color(0xFF1C1C1E), a, b, 1.6f * d, StrokeCap.Round)
            }
        }
        translate(0.5f * d, 0.6f * d) {
            drawCircle(Color.White.copy(alpha = 0.35f), r * 0.14f, center)
        }
        drawCircle(Color(0xFF1C1C1E), r * 0.13f, center)
    }
}

/** Tornillo Allen de cabeza redonda, pequeño, para la placa: cúpula de acero y la boca hexagonal en sombra. */
private fun DrawScope.tornilloAllen(c: Offset, r: Float) {
    drawCircle(Color.Black.copy(alpha = 0.6f), r * 1.1f, c + Offset(r * 0.15f, r * 0.25f))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFF2F3F5), Color(0xFF8C8F94), Color(0xFF3A3C40)), c + Offset(-r * 0.35f, -r * 0.4f), r * 1.4f), r, c)
    val boca = Path().apply {
        for (k in 0 until 6) {
            val a = Math.toRadians(60.0 * k + 15)
            val v = c + Offset(r * 0.45f * cos(a).toFloat(), r * 0.45f * sin(a).toFloat())
            if (k == 0) moveTo(v.x, v.y) else lineTo(v.x, v.y)
        }
        close()
    }
    drawPath(boca, Color(0xFF151517))
}
