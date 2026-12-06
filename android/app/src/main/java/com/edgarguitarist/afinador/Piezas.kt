package com.edgarguitarist.afinador

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// Piezas que comparten los temas: tipografías, colores de luces, gestos de las perillas y efectos de luz.

/** El fondo oscuro que rodea al aparato. */
internal val Mesa = Color(0xFF17150F)
internal val Negro = Color(0xFF1A1A1A)
internal val Hueso = Color(0xFFF6F1E4)
internal val Ambar = Color(0xFFFFB300)
internal val AmbarApagado = Color(0xFF4D3600)
internal val Rojo = Color(0xFFFF3B30)
internal val RojoApagado = Color(0xFF3B0D06)
internal val Verde = Color(0xFF2EE05A)
internal val VerdeApagado = Color(0xFF0F3A16)
internal val Panel = Negro
internal val Apagado = Color(0xFFB8B2A0)

/** Rotulación gruesa, de serigrafía. */
internal val Bungee = FontFamily(Font(R.font.bungee))

/** Monoespaciada de pantalla. */
internal val Mono = FontFamily(Font(R.font.share_tech_mono))

/** Condensada en negrita, para rótulos pequeños. */
internal val Barlow = FontFamily(Font(R.font.barlow_condensed_bold))

/** Halo de luz alrededor de un LED encendido. */
internal fun Modifier.resplandor(color: Color, alcance: Dp) = drawBehind {
    val radio = size.maxDimension / 2 + alcance.toPx()
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = color.alpha * 0.6f), Color.Transparent), center, radio), radio)
}

/** Un valor que va y viene entre 1 y [minimo]: para luces que parpadean. */
@Composable
internal fun parpadeo(milisegundos: Int, minimo: Float = 0.15f): Float {
    val valor by rememberInfiniteTransition(label = "parpadeo")
        .animateFloat(1f, minimo, infiniteRepeatable(tween(milisegundos), RepeatMode.Reverse), label = "parpadeo")
    return valor
}

/** Contorno redondo con [n] muescas de profundidad [hondo] (fracción del radio); [filo] alto = muescas estrechas. */
internal fun DrawScope.lobulos(n: Int, radio: Float, hondo: Float, filo: Int) = Path().apply {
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
 * La textura de metal torneado (res/drawable-nodpi/metal_torneado.webp, generada con herramientas/metal.py).
 * Los surcos y reflejos del acero no salen bien pintados con degradados.
 */
@Composable
internal fun metalTorneado(): ImageBitmap = ImageBitmap.imageResource(R.drawable.metal_torneado)

/** Dibuja una imagen redonda (como [metalTorneado]) centrada en [centro] con ese [radio]. */
internal fun DrawScope.disco(imagen: ImageBitmap, radio: Float, centro: Offset = center) = drawImage(
    imagen,
    dstOffset = IntOffset((centro.x - radio).roundToInt(), (centro.y - radio).roundToInt()),
    dstSize = IntSize((radio * 2).roundToInt(), (radio * 2).roundToInt()),
    filterQuality = FilterQuality.High,
)

/**
 * Un selector giratorio listo para dibujar: [grados] es el ángulo animado de la marca (0 = arriba) y [gestos] se
 * aplica al lienzo de la perilla (arrastrar alrededor: la marca sigue al dedo y encaja en la posición más cercana;
 * un toque pasa a la siguiente). [anguloDe] da el ángulo de cada posición, para pintar sus puntos.
 */
internal class Giro(val grados: Float, val gestos: Modifier, private val abanico: Float, val posiciones: Int) {
    fun anguloDe(i: Int) = if (posiciones < 2) 0f else -abanico / 2 + abanico * i / (posiciones - 1)
}

@Composable
internal fun rememberGiro(selector: Selector): Giro {
    val posiciones = maxOf(1, selector.opciones.size)
    val abanico = minOf(240f, 60f * (posiciones - 1))
    val destino = if (posiciones < 2) 0f else -abanico / 2 + abanico * selector.elegida / (posiciones - 1)
    val grados by animateFloatAsState(destino, label = "giro")
    val vigente by rememberUpdatedState(selector.elegida)
    val vibracion = LocalHapticFeedback.current
    val elegir by rememberUpdatedState { i: Int ->
        if (i != selector.elegida) {
            vibracion.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            selector.alElegir(i)
        }
    }
    val gestos = Modifier
        .semantics { contentDescription = "${selector.titulo}: ${selector.etiqueta}" }
        .clickable(
            remember { MutableInteractionSource() }, indication = null, onClickLabel = t("Siguiente", "Next"), role = Role.Button,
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
        }
    return Giro(grados, gestos, abanico, posiciones)
}

/** La pista de que el rótulo se toca: va debajo de la marca de cada aparato, con su tinta. */
@Composable
internal fun PistaTemas(color: Color, modifier: Modifier = Modifier) = Text(
    t("CAMBIAR TEMA ›", "CHANGE THEME ›"),
    modifier.padding(top = 4.dp).border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 2.dp),
    color = color, fontFamily = Barlow, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 2.sp, maxLines = 1,
)
