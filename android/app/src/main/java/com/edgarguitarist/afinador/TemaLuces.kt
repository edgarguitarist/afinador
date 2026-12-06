package com.edgarguitarist.afinador

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Chapa de aluminio anodizado verde oliva; el láser quita el anodizado y deja el aluminio claro y mate.
private val Oliva = Color(0xFF545A38)
private val OlivaSombra = Color(0xFF1E2112)
private val Grabado = Color(0xFFD9D8C6)
private val GrabadoTenue = Color(0xFF9EA184)
private val Tinta = Color(0xFF15130E)

private val NOMBRES = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
private val CLAVES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

/**
 * Un afinador sin pantalla, de chapa anodizada con grabado láser: las doce notas en un círculo de LEDs, el desvío en
 * un arco de once barras, la octava y el modo en LEDs pequeños, y qué hacer con la clavija en tres pilotos.
 * La frecuencia no se muestra: sin pantalla no hay forma honesta de dar hercios.
 */
@Composable
fun TemaLuces(ui: Ui) {
    val metal = metalTorneado()
    val chapa = rememberChapa()
    Column(
        Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(8.dp)
            .drawBehind { panel(chapa, metal) }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(
                Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = t("Cambiar de tema", "Change theme"), role = Role.Button, onClick = ui.alCambiarTema)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(t("AFINADOR", "TUNER"), color = Grabado, fontFamily = Bungee, fontSize = 26.sp, lineHeight = 28.sp, style = grabado)
                Text(t("CROMÁTICO · 12 LUCES", "CHROMATIC · 12 LIGHTS"), color = GrabadoTenue, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 3.sp)
                PistaTemas(GrabadoTenue)
            }
            Column(
                Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = t("Cambiar la calibración", "Change the calibration"), role = Role.Button, onClick = ui.alCalibrar)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(t("CALIBRACIÓN", "CALIBRATION"), color = GrabadoTenue, fontFamily = Barlow, fontSize = 11.sp, letterSpacing = 2.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(t("LA =", "A4 ="), color = Grabado, fontFamily = Barlow, fontSize = 15.sp, style = grabado)
                    Tambor("${ui.a4} Hz", Modifier.width(78.dp))
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Circulo(Modifier.fillMaxSize(), ui)
            if (ui.aviso.isNotEmpty()) {
                // Encima del círculo, para que nada se mueva cuando aparece.
                Text(
                    ui.aviso,
                    Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp)
                        .background(Color(0xF0101008), RoundedCornerShape(4.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                    color = Hueso, fontFamily = Barlow, fontSize = 15.sp, textAlign = TextAlign.Center,
                )
            }
        }

        Pilotos(ui)

        Row(Modifier.fillMaxWidth()) {
            Conmutador(Modifier.weight(1f), ui.instrumento)
            Conmutador(Modifier.weight(1f), ui.afinacion)
        }

        // La fila de cuerdas ocupa siempre su sitio: en LIBRE queda vacía, para que nada se recoloque.
        BoxWithConstraints(Modifier.fillMaxWidth().height(52.dp)) {
            // Los pulsadores miden siempre lo que con seis cuerdas; si hay menos (ukelele), van centrados.
            val ancho = (maxWidth - 8.dp * 5) / 6
            val luz = parpadeo(450)
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                ui.teclas.forEachIndexed { i, tecla -> Pulsador(Modifier.width(ancho), tecla, luz) { ui.alFijar(i) } }
            }
        }

        Escucha(ui, metal)
    }
}

/** Sombra de grabado: el borde de arriba del surco queda en sombra. */
private val grabado = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, -1.5f), 0f))

/** La chapa en mosaico (res/drawable-nodpi/luces_anodizado.webp, generada con herramientas/anodizado.py). */
@Composable
private fun rememberChapa(): Brush {
    val imagen = ImageBitmap.imageResource(R.drawable.luces_anodizado)
    val densidad = LocalDensity.current.density
    return remember(imagen, densidad) {
        // Un píxel de textura cada medio dp: el grano del granallado queda fino en cualquier pantalla.
        val escala = 0.5f * densidad
        ShaderBrush(
            BitmapShader(imagen.asAndroidBitmap(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                .apply { setLocalMatrix(Matrix().apply { setScale(escala, escala) }) },
        )
    }
}

/** El frente: sombra sobre la mesa, chapa granallada, luz de arriba a la izquierda, canto y cuatro tornillos Allen. */
private fun DrawScope.panel(chapa: Brush, metal: ImageBitmap) {
    val r = CornerRadius(10.dp.toPx())
    for (k in 1..5) drawRoundRect(Color.Black.copy(alpha = 0.12f), Offset(k * 0.8f, k * 2f), size, r)
    drawRoundRect(chapa, size = size, cornerRadius = r)
    drawRoundRect(
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.28f)),
            Offset.Zero, Offset(size.width * 0.8f, size.height),
        ),
        cornerRadius = r,
    )
    val b = 1.5f.dp.toPx()
    drawRoundRect(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.6f)), Offset.Zero, Offset(size.width, size.height)),
        Offset(b / 2, b / 2), Size(size.width - b, size.height - b), r, style = Stroke(b),
    )
    val m = 13.dp.toPx()
    listOf(Offset(m, m), Offset(size.width - m, m), Offset(m, size.height - m), Offset(size.width - m, size.height - m))
        .forEachIndexed { i, c -> allen(metal, c, 6.dp.toPx(), 17f + 23f * i) }
}

/** Tornillo de cabeza cilíndrica con hueco hexagonal, metido en su avellanado. */
private fun DrawScope.allen(metal: ImageBitmap, c: Offset, r: Float, giro: Float) {
    drawCircle(Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.White.copy(alpha = 0.18f)), c - Offset(r, r), c + Offset(r, r)), r * 1.25f, c)
    drawCircle(Color.Black.copy(alpha = 0.5f), r * 1.02f, c + Offset(0f, r * 0.12f))
    disco(metal, r, c)
    val hex = Path().apply {
        for (k in 0 until 6) {
            val a = Math.toRadians(giro + k * 60.0)
            val p = c + Offset((r * 0.42f * cos(a)).toFloat(), (r * 0.42f * sin(a)).toFloat())
            if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
    drawPath(hex, Brush.linearGradient(listOf(Color(0xFF050505), Color(0xFF2A2A28)), c - Offset(r * 0.4f, r * 0.4f), c + Offset(r * 0.4f, r * 0.4f)))
}

/** Escribe [texto] grabado, centrado en [c]. El tamaño va en dp: la escala de letra del sistema no lo saca del círculo. */
private fun DrawScope.grabar(
    medidor: TextMeasurer, texto: String, c: Offset, tam: Dp,
    color: Color = Grabado, fuente: FontFamily = Barlow, espacio: Float = 0.04f,
) {
    val estilo = TextStyle(color = color, fontFamily = fuente, fontSize = tam.toSp(), letterSpacing = espacio.em, shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, -tam.toPx() * 0.07f), 0f))
    val medida = medidor.measure(texto, estilo)
    drawText(medida, topLeft = c - Offset(medida.size.width / 2f, medida.size.height / 2f))
}

/** LED de cúpula de 5 mm en su bisel cromado; [encendido] de 0 a 1. El reflejo de la cúpula queda siempre. */
private fun DrawScope.ledRedondo(c: Offset, r: Float, color: Color, apagado: Color, encendido: Float) {
    drawCircle(Color.Black.copy(alpha = 0.45f), r * 1.45f, c + Offset(r * 0.12f, r * 0.25f))
    drawCircle(
        Brush.linearGradient(listOf(Color(0xFFF2F2EC), Color(0xFF9A9A94), Color(0xFF3A3A36)), c - Offset(r, r) * 1.3f, c + Offset(r, r) * 1.3f),
        r * 1.38f, c,
    )
    drawCircle(Color(0xFF0B0B0A), r * 1.1f, c)
    val base = lerp(apagado, color, encendido)
    drawCircle(
        Brush.radialGradient(
            listOf(lerp(base, Color.White, 0.2f + 0.5f * encendido), base, lerp(base, Color.Black, 0.5f - 0.2f * encendido)),
            c + Offset(-r * 0.2f, -r * 0.25f), r * 1.2f,
        ),
        r, c,
    )
    drawCircle(Color.White.copy(alpha = 0.4f + 0.3f * encendido), r * 0.24f, c + Offset(-r * 0.35f, -r * 0.4f))
}

/** Halo de un LED encendido, pintado antes que los biseles vecinos para que la luz caiga sobre la chapa. */
private fun DrawScope.halo(c: Offset, r: Float, color: Color, fuerza: Float = 1f) {
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.7f * fuerza), color.copy(alpha = 0.2f * fuerza), Color.Transparent), c, r), r, c)
}

/** LED rectangular de 2 × 5 mm, de pie sobre [c] en su marco negro. */
private fun DrawScope.ledBarra(c: Offset, w: Float, h: Float, color: Color, apagado: Color, encendido: Float) {
    val marco = w * 0.28f
    drawRoundRect(Color.Black.copy(alpha = 0.5f), c - Offset(w / 2 + marco, h / 2 + marco) + Offset(w * 0.15f, w * 0.3f), Size(w + 2 * marco, h + 2 * marco), CornerRadius(marco * 1.5f))
    drawRoundRect(Color(0xFF0B0B0A), c - Offset(w / 2 + marco, h / 2 + marco), Size(w + 2 * marco, h + 2 * marco), CornerRadius(marco * 1.5f))
    val base = lerp(apagado, color, encendido)
    drawRoundRect(
        Brush.horizontalGradient(listOf(lerp(base, Color.Black, 0.35f), lerp(base, Color.White, 0.15f + 0.35f * encendido), base, lerp(base, Color.Black, 0.45f)), c.x - w / 2, c.x + w / 2),
        c - Offset(w / 2, h / 2), Size(w, h), CornerRadius(w * 0.2f),
    )
    drawLine(Color.White.copy(alpha = 0.25f + 0.35f * encendido), c + Offset(-w * 0.18f, -h * 0.38f), c + Offset(-w * 0.18f, h * 0.1f), w * 0.16f, StrokeCap.Round)
}

/** De "C#3" saca la posición de la nota (0 = C) y la octava. */
private fun partes(nota: String): Pair<Int, Int?> {
    val nombre = nota.takeWhile { !it.isDigit() && it != '-' }
    return CLAVES.indexOf(nombre) to nota.drop(nombre.length).toIntOrNull()
}

/**
 * El círculo, fresado en la chapa: las doce notas en sus LEDs, el arco de once barras del desvío (verde en el centro),
 * y dentro los LEDs de la octava (0 a 8) y del modo. Todo se dibuja en unidades [u]: el círculo mide 300 u.
 */
@Composable
private fun Circulo(modifier: Modifier, ui: Ui) {
    val medidor = rememberTextMeasurer()
    val lectura = ui.lectura
    val (nota, octava) = lectura?.let { partes(it.nota) } ?: (-1 to null)
    val encendido = ui.led
    val desvio = ui.desvio
    val tono = if (ui.afinada) Verde else Ambar
    Canvas(
        modifier.semantics {
            contentDescription = if (lectura == null) t("Sin señal", "No signal") else t("${lectura.nota}, desvío de ${desvio?.roundToInt()} cents", "${lectura.nota}, ${desvio?.roundToInt()} cents off")
        },
    ) {
        val u = size.minDimension / 300f
        val c = center
        fun punto(grados: Float, radio: Float) = Math.toRadians(grados.toDouble()).let {
            c + Offset(radio * u * sin(it).toFloat(), -radio * u * cos(it).toFloat())
        }

        // El fresado: canto en sombra arriba y con luz abajo, fondo apenas más oscuro.
        drawCircle(Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent, Color.White.copy(alpha = 0.22f)), c - Offset(0f, 150 * u), c + Offset(0f, 150 * u)), 150 * u, c)
        drawCircle(Color.Black.copy(alpha = 0.14f), 147 * u, c)
        drawCircle(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent), c.y - 147 * u, c.y - 120 * u), 147 * u, c)

        // Grabados fijos: el aro, las marcas de cada nota y las del desvío.
        drawCircle(GrabadoTenue, 99 * u, c, style = Stroke(1.2f * u))
        drawCircle(GrabadoTenue, 128 * u, c, style = Stroke(0.8f * u))
        for (i in 0 until 12) drawLine(GrabadoTenue, punto(i * 30f + 15f, 99f), punto(i * 30f + 15f, 128f), 0.8f * u)
        for (i in 0..10) {
            val a = -60f + 12f * i
            val largo = if (i == 0 || i == 5 || i == 10) 10f else 5f
            drawLine(if (i == 5) Grabado else GrabadoTenue, punto(a, 66f - largo), punto(a, 66f), 1.2f * u, StrokeCap.Round)
        }
        grabar(medidor, "−50", punto(-60f, 48f), (10 * u).toDp(), GrabadoTenue)
        grabar(medidor, "0", punto(0f, 48f), (10 * u).toDp(), GrabadoTenue)
        grabar(medidor, "+50", punto(60f, 48f), (10 * u).toDp(), GrabadoTenue)
        grabar(medidor, "♭", punto(-76f, 84f), (24 * u).toDp(), if (desvio != null && desvio < -CENTS_AFINADA) Grabado else GrabadoTenue, FontFamily.Default)
        grabar(medidor, "♯", punto(76f, 84f), (17 * u).toDp(), if (desvio != null && desvio > CENTS_AFINADA) Grabado else GrabadoTenue, FontFamily.Default)

        // Halos primero: la luz cae sobre la chapa y los biseles vecinos la tapan.
        if (nota >= 0) halo(punto(nota * 30f, 113f), 34 * u, tono)
        encendido?.let { i ->
            val color = if (i == 5) Verde else if (i <= 2 || i >= 8) Rojo else Ambar
            halo(punto(-60f + 12f * i, 84f), 30 * u, color)
        }

        for (i in 0 until 12) {
            val natural = !NOMBRES[i].endsWith("♯")
            grabar(medidor, NOMBRES[i], punto(i * 30f, 141f - 1.5f), ((if (natural) 15 else 12) * u).toDp(), if (i == nota) Grabado else GrabadoTenue)
            ledRedondo(punto(i * 30f, 113f), 6.8f * u, tono, Color(0xFF3A2A0A), if (i == nota) 1f else 0f)
        }

        for (i in 0..10) {
            val a = -60f + 12f * i
            val centro = i == 5
            val extremo = i <= 2 || i >= 8
            val (color, apagado) = when {
                centro -> Verde to VerdeApagado
                extremo -> Rojo to RojoApagado
                else -> Ambar to AmbarApagado
            }
            rotate(a, c) {
                ledBarra(c - Offset(0f, 84 * u), (if (centro) 7f else 5.5f) * u, (if (centro) 18f else 14f) * u, color, apagado, if (i == encendido) 1f else 0f)
            }
        }

        // La octava: nueve LEDs pequeños con su número grabado debajo.
        grabar(medidor, t("OCTAVA", "OCTAVE"), c + Offset(0f, -14 * u), (10 * u).toDp(), GrabadoTenue, espacio = 0.25f)
        for (k in 0..8) {
            val p = c + Offset((k - 4) * 14f * u, 4 * u)
            if (k == octava) halo(p, 14 * u, Ambar)
            ledRedondo(p, 3.6f * u, Ambar, AmbarApagado, if (k == octava) 1f else 0f)
            grabar(medidor, "$k", p + Offset(0f, 13 * u), (10 * u).toDp(), if (k == octava) Grabado else GrabadoTenue)
        }

        // El modo: tres LEDs, el de LIBRE incluido.
        grabar(medidor, t("MODO", "MODE"), c + Offset(0f, 42 * u), (10 * u).toDp(), GrabadoTenue, espacio = 0.25f)
        listOf("AUTO", t("FIJA", "LOCK"), t("LIBRE", "FREE")).forEachIndexed { k, nombre ->
            val p = c + Offset((k - 1) * 38f * u, 58 * u)
            val activo = ui.modo.startsWith(nombre)
            if (activo) halo(p, 14 * u, Verde, 0.8f)
            ledRedondo(p, 3.6f * u, Verde, VerdeApagado, if (activo) 1f else 0f)
            grabar(medidor, nombre, p + Offset(0f, 14 * u), (10 * u).toDp(), if (activo) Grabado else GrabadoTenue)
        }
    }
}

/** Los tres pilotos de qué hacer con la clavija: APRIETA (grave), AFINADA, AFLOJA (aguda). */
@Composable
private fun Pilotos(ui: Ui) {
    val d = ui.desvio
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = ui.mensaje },
        Arrangement.SpaceEvenly, Alignment.CenterVertically,
    ) {
        Piloto(t("APRIETA", "TUNE UP"), Ambar, AmbarApagado, d != null && d < -CENTS_AFINADA)
        Piloto(t("AFINADA", "IN TUNE"), Verde, VerdeApagado, ui.afinada)
        Piloto(t("AFLOJA", "TUNE DOWN"), Ambar, AmbarApagado, d != null && d > CENTS_AFINADA)
    }
}

@Composable
private fun Piloto(nombre: String, color: Color, apagado: Color, luce: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.size(44.dp, 14.dp)) {
            val c = center
            if (luce) drawOval(
                Brush.radialGradient(listOf(color.copy(alpha = 0.5f), Color.Transparent), c, size.width * 0.6f),
                c - Offset(size.width * 0.75f, size.height * 1.4f), Size(size.width * 1.5f, size.height * 2.8f),
            )
            rotate(90f, c) { ledBarra(c, 7.dp.toPx(), 26.dp.toPx(), color, apagado, if (luce) 1f else 0f) }
        }
        Text(nombre, color = if (luce) Grabado else GrabadoTenue, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 2.sp, style = grabado)
    }
}

/**
 * La ventanilla de un tambor rotulado: el valor elegido está impreso en un cilindro marfil que gira detrás de la
 * chapa (como los contadores mecánicos). No es una pantalla.
 */
@Composable
private fun Tambor(texto: String, modifier: Modifier) {
    Box(
        modifier.height(28.dp).drawBehind {
            val r = CornerRadius(3.dp.toPx())
            val l = 1.5f.dp.toPx()
            // Canto del corte en la chapa: sombra arriba, luz abajo.
            drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.White.copy(alpha = 0.25f))), Offset(-l, -l), Size(size.width + 2 * l, size.height + 2 * l), CornerRadius(r.x + l))
            drawRoundRect(
                Brush.verticalGradient(
                    0f to Color(0xFF3E3B31), 0.2f to Color(0xFFC9C2AA), 0.45f to Color(0xFFF1EBD7), 0.7f to Color(0xFFE2DBC4), 1f to Color(0xFF4A463A),
                ),
                cornerRadius = r,
            )
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), 0f, 6.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, color = Tinta, fontFamily = Mono, fontSize = 13.sp, maxLines = 1, softWrap = false)
    }
}

/** Conmutador rotativo con perilla de pico de baquelita, sus posiciones grabadas y el tambor con la opción elegida. */
@Composable
private fun Conmutador(modifier: Modifier, selector: Selector) {
    val giro = rememberGiro(selector)
    val metal = metalTorneado()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(selector.titulo, color = Grabado, fontFamily = Barlow, fontSize = 13.sp, letterSpacing = 3.sp, style = grabado)
        Canvas(Modifier.size(92.dp).then(giro.gestos)) {
            val u = size.width / 92f
            for (i in 0 until giro.posiciones) {
                val a = Math.toRadians(giro.anguloDe(i).toDouble())
                val elegida = i == selector.elegida
                val dir = Offset(sin(a).toFloat(), -cos(a).toFloat())
                drawLine(if (elegida) Grabado else GrabadoTenue, center + dir * (38 * u), center + dir * ((if (elegida) 45f else 42f) * u), (if (elegida) 2.2f else 1.4f) * u, StrokeCap.Round)
            }
            perillaDePico(giro.grados, u, metal)
        }
        Tambor(selector.etiqueta, Modifier.fillMaxWidth(0.92f))
    }
}

/**
 * Perilla «de pico»: arandela de metal torneado pegada a la chapa y, encima, el cuerpo de baquelita en punta que
 * señala la posición. Los brillos no giran: la luz viene de arriba a la izquierda.
 */
private fun DrawScope.perillaDePico(giro: Float, u: Float, metal: ImageBitmap) {
    val c = center
    drawCircle(Color.Black.copy(alpha = 0.5f), 28 * u, c + Offset(1.5f * u, 3 * u))
    drawCircle(Color(0xFF0A0A09), 27.5f * u, c)
    disco(metal, 26 * u, c)
    drawCircle(Color.Black.copy(alpha = 0.35f), 26 * u, c, style = Stroke(1.2f * u))
    val pico = Path().apply {
        moveTo(c.x, c.y - 37 * u)
        cubicTo(c.x + 4 * u, c.y - 24 * u, c.x + 14 * u, c.y - 6 * u, c.x + 14 * u, c.y + 8 * u)
        cubicTo(c.x + 14 * u, c.y + 18 * u, c.x + 8 * u, c.y + 23 * u, c.x, c.y + 23 * u)
        cubicTo(c.x - 8 * u, c.y + 23 * u, c.x - 14 * u, c.y + 18 * u, c.x - 14 * u, c.y + 8 * u)
        cubicTo(c.x - 14 * u, c.y - 6 * u, c.x - 4 * u, c.y - 24 * u, c.x, c.y - 37 * u)
        close()
    }
    // Sombra del cuerpo sobre la arandela y la chapa.
    translate(2 * u, 4 * u) { rotate(giro, c) { drawPath(pico, Color.Black.copy(alpha = 0.6f)) } }
    rotate(giro, c) {
        drawPath(pico, Color(0xFF100F0D))
        clipPath(pico) {
            rotate(-giro, c) {
                // Baquelita brillante: reflejo ancho arriba a la izquierda, canto oscuro abajo a la derecha.
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), c + Offset(-10 * u, -14 * u), 24 * u), 40 * u, c)
                drawCircle(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)), c + Offset(-6 * u, -8 * u), 34 * u), 40 * u, c)
            }
        }
        drawPath(pico, Color.White.copy(alpha = 0.16f), style = Stroke(0.9f * u))
        drawLine(Grabado, Offset(c.x, c.y - 32 * u), Offset(c.x, c.y - 13 * u), 2.6f * u, StrokeCap.Round)
    }
    drawCircle(Brush.radialGradient(listOf(Color(0xFF55524C), Color(0xFF0C0C0B)), c + Offset(-3 * u, -4 * u), 11 * u), 7.5f * u, c)
    drawCircle(Color.White.copy(alpha = 0.18f), 7.5f * u, c, style = Stroke(0.8f * u))
}

/**
 * Pulsador iluminado: la tapa translúcida se enciende ámbar al sonar y verde afinada; la letra va impresa en negro.
 * Fijado, queda hundido en su marco y parpadea. El marco mide siempre lo mismo.
 */
@Composable
private fun Pulsador(modifier: Modifier, tecla: Tecla, luz: Float, alPulsar: () -> Unit) {
    val encendida = tecla.afinada || tecla.sonando || tecla.fijada
    val color = if (tecla.afinada) Verde else Ambar
    val brillo = if (!encendida) 0f else if (tecla.fijada) luz else 1f
    Box(
        modifier.fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = alPulsar)
            .semantics {
                contentDescription = t("Cuerda ${tecla.numero}, ${tecla.completa}", "String ${tecla.numero}, ${tecla.completa}") +
                    (if (tecla.afinada) t(", afinada", ", in tune") else "") + (if (tecla.fijada) t(", fijada", ", locked") else "")
            }
            .drawBehind {
                val r = CornerRadius(5.dp.toPx())
                if (brillo > 0) halo(center, size.width * 0.95f, color, 0.6f * brillo)
                // Marco negro con su sombra en la chapa.
                drawRoundRect(Color.Black.copy(alpha = 0.5f), Offset(1.dp.toPx(), 3.dp.toPx()), size, r)
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF2C2B28), Color(0xFF0A0A09))), size = size, cornerRadius = r)
                drawRoundRect(Color.White.copy(alpha = 0.14f), Offset(0.5f, 0.5f), Size(size.width - 1, size.height - 1), r, style = Stroke(1.dp.toPx()))
                val m = (if (tecla.fijada) 6 else 4).dp.toPx()
                val tapa = Size(size.width - 2 * m, size.height - 2 * m)
                drawRoundRect(Color.Black, Offset(m - 1, m - 1), Size(tapa.width + 2, tapa.height + 2), CornerRadius(3.dp.toPx()))
                val base = lerp(Color(0xFF5E5A4C), color, brillo)
                translate(m, m) {
                    drawRoundRect(
                        Brush.radialGradient(
                            listOf(lerp(base, Color.White, 0.15f + 0.4f * brillo), base, lerp(base, Color.Black, 0.35f)),
                            Offset(tapa.width / 2, tapa.height * 0.4f), tapa.maxDimension * 0.75f,
                        ),
                        size = tapa, cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                    // Hundida, la tapa queda en la sombra del marco; suelta, su canto de arriba recibe luz.
                    if (tecla.fijada) drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), 0f, tapa.height * 0.4f), size = tapa, cornerRadius = CornerRadius(3.dp.toPx()))
                    else drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), 0f, tapa.height * 0.5f), size = tapa, cornerRadius = CornerRadius(3.dp.toPx()), style = Stroke(1.dp.toPx()))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(tecla.nota.replace("#", "♯"), color = Tinta.copy(alpha = 0.88f), fontFamily = Bungee, fontSize = 15.sp)
    }
}

/**
 * La escucha: el interruptor de palanca con su guarda (arriba ESCUCHA, abajo PAUSA) entre dos pilotos: SEÑAL, que
 * se enciende cuando hay una nota, y MIC, que parpadea mientras escucha.
 */
@Composable
private fun Escucha(ui: Ui, metal: ImageBitmap) {
    val luz = if (ui.activo) parpadeo(700, 0.2f) else 0f
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        PilotoRedondo(t("SEÑAL", "SIGNAL"), Verde, VerdeApagado, if (ui.lectura != null) 1f else 0f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(t("ESCUCHA", "LISTEN"), color = if (ui.activo) Grabado else GrabadoTenue, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 2.sp, style = grabado)
            Palanca(ui.activo, metal, ui.alPausar)
            Text(t("PAUSA", "PAUSE"), color = if (ui.activo) GrabadoTenue else Grabado, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 2.sp, style = grabado)
        }
        PilotoRedondo("MIC", Rojo, RojoApagado, luz)
    }
}

@Composable
private fun PilotoRedondo(nombre: String, color: Color, apagado: Color, encendido: Float) {
    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.size(30.dp)) {
            if (encendido > 0) halo(center, size.minDimension / 2, color, encendido)
            ledRedondo(center, 5.5f.dp.toPx(), color, apagado, encendido)
        }
        Text(nombre, color = Grabado, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 2.sp, style = grabado)
    }
}

/** Interruptor de palanca visto de frente: tuerca hexagonal, arandela y la palanca cromada con su bola; dos guardas. */
@Composable
private fun Palanca(activo: Boolean, metal: ImageBitmap, alCambiar: () -> Unit) {
    val hacia by animateFloatAsState(if (activo) -1f else 1f, label = "palanca")
    Canvas(
        Modifier.size(84.dp, 72.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Switch, onClick = alCambiar)
            .semantics { contentDescription = if (activo) t("Pausar la escucha", "Pause listening") else t("Reanudar la escucha", "Resume listening") },
    ) {
        val c = center
        val d = 1.dp.toPx()
        // Guardas: dos barras cromadas a los lados, atornilladas arriba y abajo.
        for (x in listOf(-30f, 30f)) {
            val x0 = c.x + x * d
            drawLine(Color.Black.copy(alpha = 0.45f), Offset(x0 + 2 * d, c.y - 26 * d + 3 * d), Offset(x0 + 2 * d, c.y + 26 * d + 3 * d), 6 * d, StrokeCap.Round)
            drawLine(
                Brush.horizontalGradient(listOf(Color(0xFF55554F), Color(0xFFF0F0EA), Color(0xFF8A8A84), Color(0xFF2E2E2A)), x0 - 3 * d, x0 + 3 * d),
                Offset(x0, c.y - 26 * d), Offset(x0, c.y + 26 * d), 6 * d, StrokeCap.Round,
            )
            for (y in listOf(-26f, 26f)) allen(metal, Offset(x0, c.y + y * d), 4.2f * d, 10f + y)
        }
        // Arandela y tuerca.
        drawCircle(Color.Black.copy(alpha = 0.5f), 16 * d, c + Offset(1.5f * d, 3 * d))
        disco(metal, 16 * d, c)
        val tuerca = Path().apply {
            for (k in 0 until 6) {
                val a = Math.toRadians(30.0 + k * 60)
                val p = c + Offset((12 * d * cos(a)).toFloat(), (12 * d * sin(a)).toFloat())
                if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(tuerca, Brush.linearGradient(listOf(Color(0xFFE6E6E0), Color(0xFF8C8C86), Color(0xFF3C3C38)), c - Offset(12 * d, 12 * d), c + Offset(12 * d, 12 * d)))
        drawPath(tuerca, Color.Black.copy(alpha = 0.5f), style = Stroke(0.8f * d))
        drawCircle(Color(0xFF1A1A18), 6.5f * d, c)
        // La palanca: se acorta al pasar por el centro, como vista de frente.
        val punta = c + Offset(0f, hacia * 26 * d)
        drawLine(Color.Black.copy(alpha = 0.45f), c + Offset(2 * d, 4 * d), punta + Offset(2 * d, 5 * d), 7 * d, StrokeCap.Round)
        drawLine(
            Brush.horizontalGradient(listOf(Color(0xFF4A4A46), Color(0xFFF6F6F0), Color(0xFFA0A09A), Color(0xFF3A3A36)), c.x - 3.5f * d, c.x + 3.5f * d),
            c, punta, 7 * d, StrokeCap.Round,
        )
        drawCircle(Color.Black.copy(alpha = 0.45f), 6.5f * d, punta + Offset(2 * d, 4 * d))
        drawCircle(
            Brush.radialGradient(listOf(Color.White, Color(0xFFB4B4AE), Color(0xFF3E3E3A)), punta + Offset(-2 * d, -2.5f * d), 7.5f * d),
            6.5f * d, punta,
        )
    }
}
