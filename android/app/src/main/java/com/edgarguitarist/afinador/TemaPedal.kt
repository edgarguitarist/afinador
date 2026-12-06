package com.edgarguitarist.afinador

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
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

/** Los colores del esmalte de un pedal: la caja, su filo claro, su sombra, y la tinta de la serigrafía. */
class PaletaPedal(
    val cuerpo: Color, val filo: Color, val sombra: Color,
    val tinta: Color, val tintaSuave: Color, val punto: Color,
)

val PEDAL_MOSTAZA = PaletaPedal(
    cuerpo = Color(0xFFE2A61F), filo = Color(0xFFF4C552), sombra = Color(0xFF7A560A),
    tinta = Color(0xFF1C1403), tintaSuave = Color(0xFF4A3505), punto = Color(0xFF9A7212),
)
val PEDAL_LILA = PaletaPedal(
    cuerpo = Color(0xFFB7A2E0), filo = Color(0xFFD9CCF3), sombra = Color(0xFF5B4889),
    tinta = Color(0xFF1B1430), tintaSuave = Color(0xFF3E3360), punto = Color(0xFF7A66AC),
)
val PEDAL_CELESTE = PaletaPedal(
    cuerpo = Color(0xFF7DB4D8), filo = Color(0xFFB6D9EF), sombra = Color(0xFF2E5D7E),
    tinta = Color(0xFF0D1E2B), tintaSuave = Color(0xFF24465E), punto = Color(0xFF4A83A7),
)
val PEDAL_ROSA = PaletaPedal(
    cuerpo = Color(0xFFE56CA5), filo = Color(0xFFF6ABCD), sombra = Color(0xFF8A2D5C),
    tinta = Color(0xFF2B0A1A), tintaSuave = Color(0xFF5E1F3C), punto = Color(0xFFAE487C),
)
val PEDAL_CREMA = PaletaPedal(
    cuerpo = Color(0xFFE8DFC6), filo = Color(0xFFF8F2E0), sombra = Color(0xFF8C8266),
    tinta = Color(0xFF201C12), tintaSuave = Color(0xFF4A4330), punto = Color(0xFFA69A7A),
)
val PEDAL_NEGRO = PaletaPedal(
    cuerpo = Color(0xFF232325), filo = Color(0xFF45454A), sombra = Color(0xFF050505),
    tinta = Color(0xFFFF8A1F), tintaSuave = Color(0xFFD9741A), punto = Color(0xFF7A4A14),
)

/** Un pedal de piso: caja esmaltada, visor ámbar, perillas negras, teclas de cuerda e interruptor de metal. */
@Composable
fun TemaPedal(ui: Ui, p: PaletaPedal) {
    Column(
        Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(10.dp)
            .clip(RoundedCornerShape(30.dp)).background(p.cuerpo)
            .border(3.dp, p.filo, RoundedCornerShape(30.dp))
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Tornillo(35f, p)
            Text(
                "LA = ${ui.a4} Hz",
                Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = "Cambiar la calibración", onClick = ui.alCalibrar)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                color = p.tintaSuave, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 2.sp,
            )
            Tornillo(-50f, p)
        }

        Visor(Modifier.weight(1f).fillMaxWidth(), ui)

        Column(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Cambiar de tema", onClick = ui.alCambiarTema),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("AFINADOR", color = p.tinta, fontFamily = Bungee, fontSize = 34.sp, lineHeight = 36.sp)
            Text("CROMÁTICO · GUITARRA · UKELELE", color = p.tinta, fontFamily = Barlow, fontSize = 14.sp, letterSpacing = 3.sp)
            PistaTemas(p.tinta)
        }

        Row(Modifier.fillMaxWidth()) {
            Perilla(Modifier.weight(1f), ui.instrumento, p)
            Perilla(Modifier.weight(1f), ui.afinacion, p)
        }

        // La fila de cuerdas ocupa siempre su sitio: en LIBRE queda vacía, para que el pedal no se recoloque.
        BoxWithConstraints(Modifier.fillMaxWidth().height(54.dp)) {
            // Las teclas miden siempre lo que con seis cuerdas; si hay menos (ukelele), van centradas.
            val anchoTecla = (maxWidth - 8.dp * 5) / 6
            val luz = parpadeo(450)
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                ui.teclas.forEachIndexed { i, tecla -> TeclaDeCuerda(Modifier.width(anchoTecla), tecla, luz, p) { ui.alFijar(i) } }
            }
        }

        Interruptor(ui.activo, p, ui.alPausar)
        if (ui.aviso.isNotEmpty()) {
            Text(ui.aviso, color = p.tinta, fontFamily = Barlow, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Tecla con relieve: sombra en la caja, canto oscuro y cara con la luz arriba. Fijada, la cara baja dentro de su
 * hueco, pero el contorno (y el borde claro) sigue midiendo lo mismo que las demás.
 */
@Composable
private fun TeclaDeCuerda(modifier: Modifier, tecla: Tecla, luz: Float, p: PaletaPedal, alPulsar: () -> Unit) {
    val forma = RoundedCornerShape(10.dp)
    val encendida = tecla.afinada || tecla.sonando || tecla.fijada
    Box(
        modifier.fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = alPulsar)
            .semantics {
                contentDescription = "Cuerda ${tecla.numero}, ${tecla.completa}" +
                    (if (tecla.afinada) ", afinada" else "") + (if (tecla.fijada) ", fijada" else "")
            },
    ) {
        Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(48.dp).clip(forma).background(p.sombra))
        Box(Modifier.fillMaxWidth().height(52.dp).clip(forma).background(Color(0xFF060606)))
        Row(
            Modifier.padding(top = if (tecla.fijada) 4.dp else 0.dp).fillMaxWidth().height(48.dp).clip(forma)
                .background(
                    Brush.verticalGradient(
                        if (tecla.fijada) listOf(Color(0xFF2A2A2A), Color(0xFF111111))
                        else listOf(Color(0xFF3D3D3D), Color(0xFF151515)),
                    ),
                )
                .then(
                    if (tecla.fijada) Modifier
                    else Modifier.border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.3f), Color.Transparent)), forma),
                ),
            Arrangement.Center, Alignment.CenterVertically,
        ) {
            val color = if (tecla.afinada) Verde else Ambar
            Box(
                Modifier.size(8.dp).alpha(if (tecla.fijada) luz else 1f)
                    .then(if (encendida) Modifier.resplandor(color, 8.dp) else Modifier)
                    .clip(CircleShape).background(if (encendida) color else Color(0xFF3A3A3A)),
            )
            Spacer(Modifier.width(5.dp))
            Text(tecla.nota, color = Hueso, fontFamily = Bungee, fontSize = 15.sp)
        }
        if (tecla.fijada) Box(Modifier.fillMaxWidth().height(52.dp).border(2.dp, Hueso, forma))
    }
}

/** El visor ámbar: modo y frecuencia, la nota, la fila de LEDs del desvío y qué hacer con la clavija. */
@Composable
private fun Visor(modifier: Modifier, ui: Ui) {
    val lectura = ui.lectura
    val desvio = ui.desvio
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
                Text(ui.modo, color = Ambar, fontFamily = Mono, fontSize = 14.sp)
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
                    color = if (lectura == null) AmbarApagado else if (ui.afinada) Verde else Ambar,
                    fontFamily = Mono, fontSize = notaSp, lineHeight = notaSp,
                    style = if (lectura == null) TextStyle.Default
                    else TextStyle(shadow = Shadow(if (ui.afinada) Verde else Ambar, Offset.Zero, brillo)),
                )
                Text("♯", color = if (desvio != null && desvio > CENTS_AFINADA) Ambar else AmbarApagado, fontSize = 30.sp)
            }

            // Once LEDs de 10 cents: rojos en los extremos, ámbar cerca y el verde del centro.
            val encendido = ui.led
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
                        centro -> VerdeApagado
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
                Text(ui.mensaje, color = if (ui.afinada) Verde else Ambar, fontFamily = Mono, fontSize = 14.sp)
                Text("+50", color = Ambar, fontFamily = Mono, fontSize = 14.sp)
            }
        }
    }
}

/** Selector giratorio con su rótulo arriba y la etiqueta del valor elegido debajo. */
@Composable
private fun Perilla(modifier: Modifier, selector: Selector, p: PaletaPedal) {
    val giro = rememberGiro(selector)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(selector.titulo, color = p.tinta, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 3.sp)
        Canvas(Modifier.size(116.dp).then(giro.gestos)) {
            val u = size.width / 116f
            for (i in 0 until giro.posiciones) {
                val a = Math.toRadians(giro.anguloDe(i).toDouble())
                drawCircle(
                    if (i == selector.elegida) p.tinta else p.punto, (if (i == selector.elegida) 4f else 3f) * u,
                    Offset(center.x + 53 * u * sin(a).toFloat(), center.y - 53 * u * cos(a).toFloat()),
                )
            }
            dibujarPerilla(giro.grados, u, p.sombra)
        }
        Text(
            selector.etiqueta,
            Modifier.background(Negro, RoundedCornerShape(3.dp)).padding(horizontal = 10.dp, vertical = 3.dp),
            color = Hueso, fontFamily = Mono, fontSize = 13.sp, maxLines = 1, softWrap = false,
        )
    }
}

/**
 * La perilla: una base redonda y lisa pegada al pedal y, encima, el cuerpo de ocho muescas, que es lo que gira.
 * [u] es la unidad de dibujo: el lienzo mide 116 u de lado.
 */
private fun DrawScope.dibujarPerilla(giro: Float, u: Float, sombra: Color) {
    drawCircle(sombra, 46 * u, center + Offset(0f, 3.5f * u))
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

/** El interruptor de pie: una base negra y lisa como la de las perillas y, encima, la tapa de metal torneado. */
@Composable
private fun Interruptor(activo: Boolean, p: PaletaPedal, alPisar: () -> Unit) {
    val metal = metalTorneado()
    Canvas(
        Modifier.size(96.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = alPisar)
            .semantics { contentDescription = if (activo) "Pausar la escucha" else "Reanudar la escucha" },
    ) {
        val r = size.minDimension / 2
        drawCircle(p.sombra, r * 0.94f, center + Offset(0f, r * 0.06f))
        drawCircle(Color(0xFF080808), r * 0.94f)
        drawCircle(Color(0xFF191919), r * 0.9f)
        drawCircle(Color.White.copy(alpha = 0.09f), r * 0.9f, style = Stroke(r * 0.02f))
        drawCircle(Color(0xFF040404), r * 0.74f) // ranura entre la base y la tapa
        disco(metal, r * 0.7f)
    }
    val luz = parpadeo(700, 0.2f)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ESCUCHANDO", color = p.tinta, fontFamily = Barlow, fontSize = 14.sp, letterSpacing = 3.sp)
        Box(
            Modifier.size(10.dp)
                .then(if (activo) Modifier.resplandor(Color(0xFFFF2A2A).copy(alpha = luz), 10.dp) else Modifier)
                .clip(CircleShape).background(Color(0xFF5A1010))
                .background(if (activo) Color(0xFFFF2A2A).copy(alpha = luz) else Color.Transparent),
        )
    }
}

/** Tornillo de cabeza ranurada, con la misma textura de metal que el interruptor. */
@Composable
private fun Tornillo(giro: Float, p: PaletaPedal) {
    val metal = metalTorneado()
    Canvas(Modifier.size(18.dp)) {
        drawCircle(p.sombra.copy(alpha = 0.8f))
        disco(metal, size.minDimension / 2 - 1.dp.toPx())
        rotate(giro) {
            val x0 = 3.5f.dp.toPx()
            drawLine(Color.White.copy(alpha = 0.55f), Offset(x0, center.y + 1.dp.toPx()), Offset(size.width - x0, center.y + 1.dp.toPx()), 2.dp.toPx())
            drawLine(Color(0xFF1C1C1A), Offset(x0, center.y), Offset(size.width - x0, center.y), 2.2f.dp.toPx())
        }
    }
}
