package com.edgarguitarist.afinador

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.graphics.ClipOp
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
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin

// Esmalte martillado gris verdoso: la pintura blanca de la rotulación y su sombra.
private val Pintura = Color(0xFFECE8DC)
private val PinturaSombra = Color(0xFF1C2322)
private val EsmalteOscuro = Color(0xFF283130)

// Baquelita: casi negra, con un fondo pardo que solo se ve en los brillos.
private val Baquelita = Color(0xFF1B1310)
private val BaquelitaLuz = Color(0xFF5A4438)

// La lámpara de detrás del disco: neón anaranjado, que pasa a verde al afinar.
private val Neon = Color(0xFFFF7B2E)
private val NeonVerde = Color(0xFF5CFF86)
private val Tiniebla = Color(0xFF0B0907)
/** El vidrio esmerilado del disco con la lámpara apagada: solo le llega la luz del taller. */
private val Cristal = Color(0xFF3A3430)
private val Crema = Color(0xFFEFE6CC)

/** Segmentos de cada anillo del disco, del centro hacia afuera: cada uno dobla al anterior. */
private val ANILLOS = listOf(12, 24, 48, 96)

/**
 * Un afinador estroboscópico de taller: chapa de esmalte martillado, ventana redonda con bisel cromado y, detrás del
 * cristal, el disco de franjas iluminado. El disco gira hacia el lado del desvío y se para al afinar.
 */
@Composable
fun TemaEstrobo(ui: Ui) {
    val metal = metalTorneado()
    val martillado = ImageBitmap.imageResource(R.drawable.estrobo_martillado)
    val densidad = LocalDensity.current.density
    val esmalte = remember(martillado, densidad) {
        // Una tesela cada ~288 dp (golpes de ~5 dp), sea cual sea la densidad de la pantalla.
        val escala = 288f * densidad / 1024f
        ShaderBrush(
            BitmapShader(martillado.asAndroidBitmap(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                .apply { setLocalMatrix(Matrix().apply { setScale(escala, escala) }) },
        )
    }
    Column(
        Modifier.fillMaxSize().background(Mesa).safeDrawingPadding().padding(10.dp)
            .drawBehind { chasis(22.dp.toPx(), esmalte) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Canvas(Modifier.size(18.dp)) { tornillo(metal, center, size.minDimension / 2, 32f) }
            Insignia(ui.alCambiarTema)
            Canvas(Modifier.size(18.dp)) { tornillo(metal, center, size.minDimension / 2, -58f) }
        }

        Ventana(Modifier.weight(1f).fillMaxWidth(), ui, metal)
        Lectura(ui)

        Row(Modifier.fillMaxWidth()) {
            Perilla(Modifier.weight(1f), ui.instrumento)
            Perilla(Modifier.weight(1f), ui.afinacion)
        }

        // La fila de cuerdas ocupa siempre su sitio: en LIBRE queda vacía, para que nada se recoloque.
        BoxWithConstraints(Modifier.fillMaxWidth().height(54.dp)) {
            // Las teclas miden siempre lo que con seis cuerdas; si hay menos (ukelele), van centradas.
            val anchoTecla = (maxWidth - 7.dp * 5) / 6
            val luz = parpadeo(450)
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
                ui.teclas.forEachIndexed { i, tecla -> TeclaDeCuerda(Modifier.width(anchoTecla), tecla, luz) { ui.alFijar(i) } }
            }
        }

        Row(Modifier.fillMaxWidth().height(68.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Interruptor(ui.activo, metal, ui.alPausar)
            PlacaDeCaracteristicas(ui.a4, ui.alCalibrar)
        }
    }
}

/** La caja: sombra en la mesa, chapa martillada con su brillo y el canto doblado (claro arriba, oscuro abajo). */
private fun DrawScope.chasis(radio: Float, esmalte: Brush) {
    val r = CornerRadius(radio)
    for (k in 1..4) drawRoundRect(Color.Black.copy(alpha = 0.12f), Offset(k * 1.2f, k * 2.4f), size, r)
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFFA9B4B1), Color(0xFF5F6B69), Color(0xFF1E2524)), Offset.Zero, Offset(size.width, size.height)), cornerRadius = r)
    val canto = 3.5f.dp.toPx()
    val forma = Path().apply { addRoundRect(RoundRect(canto, canto, size.width - canto, size.height - canto, CornerRadius(radio - canto))) }
    clipPath(forma) {
        drawRect(esmalte)
        // Luz de taller arriba a la izquierda; abajo, la chapa cae en sombra.
        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), Offset(size.width * 0.15f, size.height * 0.02f), size.width))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)), size.height * 0.45f, size.height))
    }
    drawPath(forma, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), Color.Transparent, Color.Black.copy(alpha = 0.6f)), Offset.Zero, Offset(size.width, size.height)), style = Stroke(1.2f.dp.toPx()))
}

/** Rotulación pintada sobre el esmalte: blanca, con un hilo de sombra debajo. */
private val grabado = TextStyle(shadow = Shadow(PinturaSombra.copy(alpha = 0.8f), Offset(0f, 2f), 2f))

/** La insignia del fabricante: chapa de esmalte negro con filo cromado. Tocarla cambia de tema. */
@Composable
private fun Insignia(alTocar: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(6.dp))
            .clickable(onClickLabel = t("Cambiar de tema", "Change theme"), role = Role.Button, onClick = alTocar)
            .drawBehind {
                val r = CornerRadius(6.dp.toPx())
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFF2F3F5), Color(0xFF8C9094), Color(0xFFD9DBDE), Color(0xFF55585C))), cornerRadius = r)
                val m = 2.dp.toPx()
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF26201C), Color(0xFF0D0B0A))),
                    Offset(m, m), Size(size.width - 2 * m, size.height - 2 * m), CornerRadius(r.x - m),
                )
                drawRoundRect(Color.White.copy(alpha = 0.10f), Offset(m, m), Size(size.width - 2 * m, (size.height - 2 * m) * 0.45f), CornerRadius(r.x - m))
            }
            .padding(horizontal = 18.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(t("AFINADOR", "TUNER"), color = Crema, fontFamily = Bungee, fontSize = 22.sp, lineHeight = 24.sp, letterSpacing = 2.sp)
        Text(t("ESTROBOSCÓPICO · MOD. E-12", "STROBOSCOPIC · MOD. E-12"), color = Color(0xFFC9A24A), fontFamily = Barlow, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 2.sp)
        PistaTemas(Color(0xFFC9A24A), Modifier.padding(bottom = 2.dp))
    }
}

/** Fase del disco en segmentos: avanza a [velocidad] segmentos por segundo, solo mientras gira. */
@Composable
private fun rememberFase(velocidad: Float): Pair<State<Float>, State<Float>> {
    val vel = animateFloatAsState(velocidad, tween(500), label = "velocidad del disco")
    val fase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            snapshotFlow { vel.value }.first { it != 0f }
            var antes = withFrameNanos { it }
            while (vel.value != 0f) {
                withFrameNanos { t ->
                    fase.floatValue += vel.value * (t - antes) / 1e9f
                    antes = t
                }
            }
        }
    }
    return fase to vel
}

/**
 * La ventana: bisel cromado, cristal y el disco de franjas detrás, con las flechas ♭ y ♯ pintadas al lado.
 * Con la nota grave el disco gira a la izquierda; aguda, a la derecha; afinada, se para y la luz pasa a verde.
 */
@Composable
private fun Ventana(modifier: Modifier, ui: Ui, metal: ImageBitmap) {
    val desvio = ui.desvio
    val velocidad = when {
        desvio == null || ui.afinada -> 0f
        else -> desvio.toFloat().coerceIn(-50f, 50f) * 0.1f
    }
    val (fase, vel) = rememberFase(velocidad)
    val nivel by animateFloatAsState(
        when {
            !ui.activo -> 0f
            desvio == null -> 0.25f
            else -> 1f
        },
        tween(400), label = "lámpara",
    )
    val luz by animateColorAsState(if (ui.afinada) NeonVerde else Neon, tween(300), label = "color de la lámpara")
    val aro by animateFloatAsState(if (ui.afinada) 1f else 0f, tween(300), label = "aro de afinada")
    val grave = desvio != null && desvio < -CENTS_AFINADA
    val aguda = desvio != null && desvio > CENTS_AFINADA
    BoxWithConstraints(
        modifier.semantics {
            contentDescription = when {
                desvio == null -> t("Disco quieto, sin señal", "Disc still, no signal")
                ui.afinada -> t("Disco quieto: afinada", "Disc still: in tune")
                desvio < 0 -> t("Disco girando a la izquierda: grave", "Disc spinning left: flat")
                else -> t("Disco girando a la derecha: aguda", "Disc spinning right: sharp")
            }
        },
    ) {
        // La ventana va abajo, pegada a la lectura; lo que sobre de alto queda arriba, para los rótulos ♭ y ♯.
        val radio = minOf(maxWidth - 26.dp, maxHeight - 6.dp) / 2
        val centroY = maxHeight - radio - 3.dp
        Canvas(Modifier.fillMaxSize()) {
            translate(0f, centroY.toPx() - center.y) {
                val r = radio.toPx()
                flecha(r + 7.dp.toPx(), -118f, -152f, if (grave) luz else Pintura.copy(alpha = 0.85f), grave)
                flecha(r + 7.dp.toPx(), -62f, -28f, if (aguda) luz else Pintura.copy(alpha = 0.85f), aguda)
                ventana(r, metal, fase.value, vel.value, lerp(Cristal, luz, nivel), nivel, aro)
            }
        }
        // Cada rótulo, junto a la cola de su flecha (a 45° del eje, por fuera del bisel).
        val diagonal = (radio + 30.dp) * 0.7071f
        val lado = 60.dp
        for ((signo, texto, x) in listOf(Triple("♭", t("GRAVE", "FLAT"), maxWidth / 2 - diagonal), Triple("♯", t("AGUDA", "SHARP"), maxWidth / 2 + diagonal))) {
            Box(
                Modifier.size(lado).offset(x - lado / 2, (centroY - diagonal - lado / 2).coerceAtLeast(0.dp)),
                contentAlignment = Alignment.Center,
            ) { Rotulo(Modifier, signo, texto) }
        }
        if (ui.aviso.isNotEmpty()) {
            Text(
                ui.aviso,
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 10.dp)
                    .drawBehind { drawRoundRect(Color(0xEE0B0B0D), cornerRadius = CornerRadius(6.dp.toPx())) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                color = Crema, fontFamily = Barlow, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Rotulo(modifier: Modifier, signo: String, texto: String) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(signo, color = Pintura, fontSize = 30.sp, lineHeight = 32.sp, style = grabado)
        Text(texto, color = Pintura, fontFamily = Barlow, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 2.sp, style = grabado)
    }
}

/** Una flecha curva pintada alrededor del bisel, de [desde] a [hasta] grados (0 = las tres, horario). */
private fun DrawScope.flecha(radio: Float, desde: Float, hasta: Float, color: Color, encendida: Boolean) {
    val grosor = 2.4f.dp.toPx()
    val tl = center - Offset(radio, radio)
    val arco = Size(radio * 2, radio * 2)
    val barrido = hasta - desde
    if (encendida) drawArc(color.copy(alpha = 0.35f), desde, barrido, false, tl, arco, style = Stroke(grosor * 3.5f, cap = StrokeCap.Round))
    drawArc(PinturaSombra.copy(alpha = 0.6f), desde, barrido, false, tl + Offset(0f, 1.5f), arco, style = Stroke(grosor, cap = StrokeCap.Round))
    drawArc(color, desde, barrido, false, tl, arco, style = Stroke(grosor, cap = StrokeCap.Round))
    // Punta: un triángulo tangente al arco, apuntando hacia donde gira.
    val a = Math.toRadians(hasta.toDouble())
    val p = center + Offset((radio * cos(a)).toFloat(), (radio * sin(a)).toFloat())
    val s = sign(barrido)
    val tangente = Offset((-sin(a) * s).toFloat(), (cos(a) * s).toFloat())
    val normal = Offset(cos(a).toFloat(), sin(a).toFloat())
    val largo = 8.dp.toPx()
    val ancho = 5.dp.toPx()
    val punta = Path().apply {
        moveTo(p.x + tangente.x * largo * 0.6f, p.y + tangente.y * largo * 0.6f)
        lineTo(p.x - tangente.x * largo * 0.4f + normal.x * ancho, p.y - tangente.y * largo * 0.4f + normal.y * ancho)
        lineTo(p.x - tangente.x * largo * 0.4f - normal.x * ancho, p.y - tangente.y * largo * 0.4f - normal.y * ancho)
        close()
    }
    drawPath(punta, color)
}

/** La ventana redonda entera, centrada: sombra, bisel, disco con su luz, cubo, cristal y la raya de referencia. */
private fun DrawScope.ventana(radio: Float, metal: ImageBitmap, fase: Float, vel: Float, luz: Color, nivel: Float, aro: Float) {
    // Sombra del bisel sobre el esmalte, y el bisel de metal torneado.
    for (k in 1..4) drawCircle(Color.Black.copy(alpha = 0.13f), radio + k * 0.6f, center + Offset(k * 0.8f, k * 1.8f))
    disco(metal, radio)
    drawCircle(Color.Black.copy(alpha = 0.35f), radio, style = Stroke(1.dp.toPx()))
    val labio = radio * 0.91f
    drawCircle(Brush.linearGradient(listOf(Color(0xFF2A2A2A), Color(0xFFE4E6E8)), center - Offset(labio, labio), center + Offset(labio, labio)), labio)
    val rd = radio * 0.885f
    val hueco = Path().apply { addOval(Rect(center, rd)) }
    clipPath(hueco) {
        // La lámpara de detrás: más viva en el centro.
        drawCircle(Brush.radialGradient(listOf(lerp(luz, Color.White, 0.25f * nivel), luz, lerp(luz, Tiniebla, 0.35f)), center, rd), rd)
        // Las franjas oscuras del disco. Con el disco girando deprisa, sus copias desvaídas dejan estela.
        val estela = (abs(vel) * 0.07f).coerceAtMost(0.45f)
        val copias = if (estela > 0.02f) 5 else 0
        val r0 = rd * 0.30f
        val paso = (rd * 0.97f - r0) / ANILLOS.size
        ANILLOS.forEachIndexed { k, n ->
            val ri = r0 + paso * k + paso * 0.08f
            val re = r0 + paso * (k + 1) - paso * 0.08f
            val medio = (ri + re) / 2
            val grados = 360f / n
            val tl = center - Offset(medio, medio)
            val arco = Size(medio * 2, medio * 2)
            for (c in copias downTo 0) {
                val atras = -sign(vel) * estela * c / maxOf(1, copias)
                val alfa = if (c == 0) 1f else 0.28f
                val giro = (fase + atras) * grados
                for (j in 0 until n step 2) {
                    drawArc(Tiniebla.copy(alpha = alfa), giro + j * grados, grados, false, tl, arco, style = Stroke(re - ri))
                }
            }
            // Los filetes entre anillos, impresos en el vidrio del disco.
            drawCircle(Tiniebla, ri, style = Stroke(paso * 0.16f))
        }
        drawCircle(Tiniebla, rd, style = Stroke(rd * 0.06f))
        drawCircle(Tiniebla, r0)
        // Cubo del eje: tapa torneada y su tornillo.
        drawCircle(Color.Black.copy(alpha = 0.6f), r0 * 0.62f, center + Offset(0f, 2.dp.toPx()))
        disco(metal, r0 * 0.58f)
        tornillo(metal, center, r0 * 0.2f, 20f + fase * 30f)
        // Hondo de la ventana: el borde del hueco en sombra.
        drawCircle(Brush.radialGradient(0.78f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f), center = center, radius = rd), rd)
        // La raya roja de referencia, pintada en el cristal.
        drawLine(Color(0xFFE0281E).copy(alpha = 0.9f), center - Offset(0f, rd * 0.99f), center - Offset(0f, r0 * 1.05f), 1.6f.dp.toPx())
        // Reflejo del cristal: una media luna clara arriba a la izquierda.
        val luna = Path().apply {
            addOval(Rect(center - Offset(rd * 0.98f, rd * 0.98f), Size(rd * 1.9f, rd * 1.9f)))
        }
        val corte = Path().apply {
            addOval(Rect(center - Offset(rd * 0.80f, rd * 0.74f), Size(rd * 1.95f, rd * 1.95f)))
        }
        clipPath(corte, ClipOp.Difference) {
            drawPath(luna, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), center - Offset(rd, rd), center))
        }
    }
    drawCircle(Color.Black.copy(alpha = 0.8f), rd, style = Stroke(1.5f.dp.toPx()))
    // Afinada, se enciende el aro de neón que rodea el disco.
    if (aro > 0) {
        drawCircle(Brush.radialGradient(0.86f to Color.Transparent, 0.9f to NeonVerde.copy(alpha = 0.55f * aro), 0.95f to Color.Transparent, center = center, radius = radio), radio)
        drawCircle(lerp(NeonVerde, Color.White, 0.5f).copy(alpha = aro), rd + 1.5f.dp.toPx(), style = Stroke(1.8f.dp.toPx()))
    }
}

/**
 * Debajo de la ventana: el tambor mecánico con la nota y, al lado, un visor pequeño con el modo, la frecuencia
 * y qué hacer con la clavija.
 */
@Composable
private fun Lectura(ui: Ui) {
    val lectura = ui.lectura
    val tinta = when {
        !ui.activo || lectura == null -> lerp(Neon, Tiniebla, 0.55f)
        ui.afinada -> NeonVerde
        else -> Neon
    }
    val densidad = LocalDensity.current
    Row(
        Modifier.fillMaxWidth().height(90.dp)
            .drawBehind { hundido(10.dp.toPx(), Brush.verticalGradient(listOf(Color(0xFF0C0A09), Color(0xFF1C1714)))) }
            .padding(7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // El tambor: un cilindro de papel crema que asoma por la ranura, más oscuro arriba y abajo.
        Box(
            Modifier.width(112.dp).fillMaxHeight().drawWithContent {
                val r = CornerRadius(4.dp.toPx())
                drawRoundRect(
                    Brush.verticalGradient(0f to Color(0xFF3B3326), 0.18f to Color(0xFFCFC3A2), 0.5f to Crema, 0.82f to Color(0xFFCFC3A2), 1f to Color(0xFF3B3326)),
                    cornerRadius = r,
                )
                // Las juntas con la cifra de arriba y la de abajo, que casi no se ven.
                drawLine(Color.Black.copy(alpha = 0.35f), Offset(0f, size.height * 0.08f), Offset(size.width, size.height * 0.08f), 1.dp.toPx())
                drawLine(Color.Black.copy(alpha = 0.35f), Offset(0f, size.height * 0.92f), Offset(size.width, size.height * 0.92f), 1.dp.toPx())
                drawContent()
                // Cristal de la ranura, con su reflejo, y la sombra del marco.
                drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), 0f, size.height * 0.4f), cornerRadius = r)
                drawRoundRect(Color.Black.copy(alpha = 0.9f), cornerRadius = r, style = Stroke(2.dp.toPx()))
            },
            contentAlignment = Alignment.Center,
        ) {
            val notaSp = with(densidad) { 52.dp.toSp() }
            Text(
                buildAnnotatedString {
                    val nota = lectura?.nota ?: "–"
                    append(nota.trimEnd { it.isDigit() })
                    withStyle(SpanStyle(fontSize = notaSp * 0.5f)) { append(nota.takeLastWhile { it.isDigit() }) }
                },
                color = Color(0xFF1A1512), fontFamily = Barlow, fontSize = notaSp, lineHeight = notaSp,
                maxLines = 1, softWrap = false,
            )
        }

        // El visor: cristal ahumado con la letra en el mismo color que la lámpara.
        Column(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp))
                .drawBehind {
                    drawRect(Brush.radialGradient(listOf(Color(0xFF1E1410), Color(0xFF080605)), Offset(size.width * 0.5f, size.height * 0.6f), size.width * 0.7f))
                }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), Offset.Zero, Offset(size.width * 0.5f, size.height)))
                    drawRect(Color.Black, style = Stroke(2.dp.toPx()))
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            val brillo = TextStyle(shadow = Shadow(tinta.copy(alpha = 0.8f), Offset.Zero, 10f))
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(ui.modo, color = tinta, fontFamily = Mono, fontSize = 13.sp, maxLines = 1, style = brillo)
                Text(lectura?.let { "%.1f Hz".format(it.freq) } ?: "", color = tinta, fontFamily = Mono, fontSize = 13.sp, maxLines = 1, style = brillo)
            }
            Text(ui.mensaje, color = tinta, fontFamily = Mono, fontSize = 20.sp, maxLines = 1, softWrap = false, style = brillo)
        }
    }
}

/** Hueco en la chapa: el canto del corte (en sombra arriba, con luz abajo), el fondo y la sombra que cae dentro. */
private fun DrawScope.hundido(radio: Float, fondo: Brush) {
    val l = 2.dp.toPx()
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFF151A19), Color(0xFF55605E), Color(0xFFB9C3C0))),
        Offset(-l, -l), Size(size.width + 2 * l, size.height + 2 * l), CornerRadius(radio + l),
    )
    val forma = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radio))) }
    clipPath(forma) {
        drawRect(fondo)
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent), 0f, 10.dp.toPx()))
    }
}

/** Selector giratorio de baquelita, «cabeza de pollo»: la escala pintada alrededor y el valor en una chapita debajo. */
@Composable
private fun Perilla(modifier: Modifier, selector: Selector) {
    val giro = rememberGiro(selector)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(selector.titulo, color = Pintura, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 3.sp, style = grabado)
        Canvas(Modifier.size(108.dp).then(giro.gestos)) {
            val u = size.width / 92f
            for (i in 0 until giro.posiciones) {
                val a = Math.toRadians(giro.anguloDe(i).toDouble())
                val elegida = i == selector.elegida
                val p = Offset(center.x + 42 * u * sin(a).toFloat(), center.y - 42 * u * cos(a).toFloat())
                drawCircle(PinturaSombra.copy(alpha = 0.6f), (if (elegida) 3.4f else 2.4f) * u, p + Offset(0f, 0.8f * u))
                drawCircle(Pintura, (if (elegida) 3.2f else 2.2f) * u, p)
            }
            cabezaDePollo(giro.grados, u)
        }
        Text(
            selector.etiqueta,
            Modifier.drawBehind { chapita() }.padding(horizontal = 9.dp, vertical = 2.dp),
            color = Color(0xFF1B1A17), fontFamily = Mono, fontSize = 12.sp, maxLines = 1, softWrap = false,
        )
    }
}

/** Chapita de aluminio remachada, para los rótulos que cambian. */
private fun DrawScope.chapita() {
    val r = CornerRadius(2.dp.toPx())
    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(0.5f.dp.toPx(), 1.2f.dp.toPx()), size, r)
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFE6E7E2), Color(0xFFB5B8B2), Color(0xFFCFD1CB))), cornerRadius = r)
    drawRoundRect(Color.White.copy(alpha = 0.6f), cornerRadius = r, style = Stroke(0.8f.dp.toPx()))
}

/**
 * La perilla de baquelita: el cuerpo en punta que señala la posición, con su cubo redondo y su filete blanco
 * incrustado. La luz no gira con ella: viene siempre de arriba a la izquierda. [u]: el lienzo mide 92 u.
 */
private fun DrawScope.cabezaDePollo(grados: Float, u: Float) {
    val a = Math.toRadians(grados.toDouble())
    val c = cos(a).toFloat()
    val s = sin(a).toFloat()
    val k = 0.9f * u // el cuerpo, un poco menor que la escala, para que la punta no tape sus puntos
    fun p(x: Float, y: Float) = Offset(center.x + (x * c - y * s) * k, center.y + (x * s + y * c) * k)
    val cuerpo = Path().apply {
        val inicio = p(0f, -41f)
        moveTo(inicio.x, inicio.y)
        listOf(p(5.5f, -39f) to p(9.5f, -25f), p(19f, -9f) to p(18f, 6f), p(17f, 25f) to p(0f, 26f), p(-17f, 25f) to p(-18f, 6f), p(-19f, -9f) to p(-9.5f, -25f), p(-5.5f, -39f) to inicio)
            .forEach { (control, fin) -> quadraticTo(control.x, control.y, fin.x, fin.y) }
        close()
    }
    // Sombra sobre la chapa, larga hacia abajo a la derecha, y otra corta y dura al pie.
    translate(3.5f * u, 6 * u) { drawPath(cuerpo, Color.Black.copy(alpha = 0.28f)) }
    translate(1.5f * u, 2.5f * u) { drawPath(cuerpo, Color.Black.copy(alpha = 0.5f)) }
    // El cuerpo: cara con el brillo arriba a la izquierda, canto con luz y un lomo central algo más alto.
    drawPath(cuerpo, Brush.radialGradient(listOf(Color(0xFF4E3B32), Baquelita, Color(0xFF0A0605)), center + Offset(-9 * u, -14 * u), 44 * u))
    drawPath(cuerpo, Brush.linearGradient(listOf(Color(0xFF8A6E5E), Color(0xFF2A1E19), Color(0xFF050303)), center + Offset(-20 * u, -26 * u), center + Offset(16 * u, 22 * u)), style = Stroke(1.6f * u))
    drawCircle(Brush.radialGradient(listOf(Color(0xFF3A2B24), Color(0xFF140D0B)), center + Offset(-4 * u, -5 * u), 15 * u), 12 * u)
    drawCircle(Color.Black.copy(alpha = 0.5f), 12 * u, style = Stroke(1.2f * u))
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), center + Offset(-8 * u, -12 * u), 11 * u), 11 * u, center + Offset(-8 * u, -12 * u))
    // El filete incrustado de la punta.
    drawLine(Crema, p(0f, -36f), p(0f, -15f), 2.6f * u, StrokeCap.Round)
}

/**
 * Tecla de baquelita en su hueco de la chapa, con su piloto. Fijada, la cara baja dentro del hueco y se marca con
 * un aro; el contorno sigue midiendo lo mismo que el de las demás.
 */
@Composable
private fun TeclaDeCuerda(modifier: Modifier, tecla: Tecla, luz: Float, alPulsar: () -> Unit) {
    val encendida = tecla.afinada || tecla.sonando || tecla.fijada
    val color = if (tecla.afinada) NeonVerde else Neon
    Box(
        modifier.fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = alPulsar)
            .semantics {
                contentDescription = t("Cuerda ${tecla.numero}, ${tecla.completa}", "String ${tecla.numero}, ${tecla.completa}") +
                    (if (tecla.afinada) t(", afinada", ", in tune") else "") + (if (tecla.fijada) t(", fijada", ", locked") else "")
            }
            .drawBehind {
                val radio = 8.dp.toPx()
                hundido(radio, Brush.verticalGradient(listOf(Color(0xFF050505), Color(0xFF151414))))
                val m = 3.dp.toPx()
                val baja = if (tecla.fijada) 2.dp.toPx() else 0f
                val cara = Size(size.width - 2 * m, size.height - 2 * m - 2.dp.toPx())
                translate(m, m + baja) {
                    drawRoundRect(Color.Black.copy(alpha = 0.7f), Offset(0f, 2.dp.toPx()), cara, CornerRadius(radio - m))
                    drawRoundRect(
                        Brush.verticalGradient(
                            if (tecla.fijada) listOf(Color(0xFF241A16), Color(0xFF0E0908))
                            else listOf(Color(0xFF4A3830), Color(0xFF221813), Color(0xFF120C0A)),
                            0f, cara.height,
                        ),
                        size = cara, cornerRadius = CornerRadius(radio - m),
                    )
                    if (!tecla.fijada) {
                        drawRoundRect(
                            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.3f), Color.Transparent), 0f, cara.height * 0.6f),
                            size = cara, cornerRadius = CornerRadius(radio - m), style = Stroke(1.dp.toPx()),
                        )
                    }
                }
                if (tecla.fijada) {
                    drawRoundRect(Crema, Offset(1.dp.toPx(), 1.dp.toPx()), Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()), CornerRadius(radio), style = Stroke(2.dp.toPx()))
                }
            },
    ) {
        Row(
            Modifier.fillMaxSize().padding(top = if (tecla.fijada) 2.dp else 0.dp, bottom = 2.dp),
            Arrangement.Center, Alignment.CenterVertically,
        ) {
            val brillo = if (tecla.fijada) luz else 1f
            Canvas(Modifier.size(9.dp)) { piloto(center, size.minDimension / 2, color, if (encendida) brillo else 0f) }
            Spacer(Modifier.width(5.dp))
            Text(tecla.nota, color = Crema, fontFamily = Bungee, fontSize = 14.sp)
        }
    }
}

/** Un piloto de cristal tallado: [encendido] de 0 a 1. El reflejo queda aun apagado. */
private fun DrawScope.piloto(c: Offset, r: Float, color: Color, encendido: Float) {
    if (encendido > 0) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f * encendido), Color.Transparent), c, r * 3.4f), r * 3.4f, c)
    val base = lerp(lerp(color, Color.Black, 0.78f), color, encendido)
    drawCircle(Brush.radialGradient(listOf(lerp(base, Color.White, 0.2f + 0.5f * encendido), base, lerp(base, Color.Black, 0.5f)), c + Offset(-r * 0.25f, -r * 0.3f), r * 1.25f), r, c)
    // Las facetas del cristal: un aro de puntos más claros.
    for (k in 0 until 6) {
        val a = Math.toRadians(k * 60.0 + 15)
        drawCircle(Color.White.copy(alpha = 0.12f + 0.2f * encendido), r * 0.16f, c + Offset((r * 0.6f * cos(a)).toFloat(), (r * 0.6f * sin(a)).toFloat()))
    }
    drawCircle(Color.White.copy(alpha = 0.4f + 0.3f * encendido), r * 0.24f, c + Offset(-r * 0.36f, -r * 0.4f))
    drawCircle(Color.Black.copy(alpha = 0.6f), r, c, style = Stroke(r * 0.14f))
}

/**
 * El interruptor de palanca: placa cromada con su tuerca y la palanca arriba (escucha) o abajo (pausa), y el piloto
 * rojo que late mientras escucha.
 */
@Composable
private fun Interruptor(activo: Boolean, metal: ImageBitmap, alPulsar: () -> Unit) {
    val luz = if (activo) parpadeo(700, 0.2f) else 0f
    Row(
        Modifier.clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = alPulsar)
            .semantics { contentDescription = if (activo) t("Pausar la escucha", "Pause listening") else t("Reanudar la escucha", "Resume listening") }
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(width = 40.dp, height = 56.dp)) {
            val r = CornerRadius(5.dp.toPx())
            drawRoundRect(Color.Black.copy(alpha = 0.4f), Offset(1.dp.toPx(), 2.dp.toPx()), size, r)
            drawRoundRect(Brush.linearGradient(listOf(Color(0xFFF4F5F7), Color(0xFF9EA2A6), Color(0xFFDDE0E3), Color(0xFF6A6E72)), Offset.Zero, Offset(size.width, size.height)), cornerRadius = r)
            drawRoundRect(Color.Black.copy(alpha = 0.3f), cornerRadius = r, style = Stroke(1.dp.toPx()))
            for (y in listOf(5.dp.toPx(), size.height - 5.dp.toPx())) tornillo(metal, Offset(center.x, y), 2.6f.dp.toPx(), 70f)
            // La tuerca, y la palanca que sale de ella hacia arriba o hacia abajo.
            val tuerca = lobulos(6, 10.dp.toPx(), 0.08f, 1)
            drawPath(tuerca, Color.Black.copy(alpha = 0.4f), style = Stroke(1.5f.dp.toPx()))
            disco(metal, 9.dp.toPx())
            drawCircle(Color(0xFF1A1A1A), 4.dp.toPx())
            val hacia = if (activo) -1f else 1f
            val punta = center + Offset(0f, hacia * 21.dp.toPx())
            drawLine(Color.Black.copy(alpha = 0.35f), center + Offset(2.dp.toPx(), 3.dp.toPx()), punta + Offset(3.dp.toPx(), 4.dp.toPx()), 6.dp.toPx(), StrokeCap.Round)
            drawLine(
                Brush.horizontalGradient(listOf(Color(0xFF55585C), Color(0xFFFAFAFA), Color(0xFF8A8E92)), center.x - 3.dp.toPx(), center.x + 3.dp.toPx()),
                center, punta, 5.dp.toPx(), StrokeCap.Round,
            )
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF9A9EA2), Color(0xFF3A3C3E)), punta + Offset(-1.dp.toPx(), -1.5f.dp.toPx()), 5.dp.toPx()), 4.5f.dp.toPx(), punta)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t("ESCUCHA", "LISTEN"), color = Pintura, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 2.sp, style = grabado)
            Text(t("PAUSA", "PAUSE"), color = Pintura, fontFamily = Barlow, fontSize = 12.sp, letterSpacing = 2.sp, style = grabado)
        }
        Canvas(Modifier.size(30.dp)) {
            val r = 7.dp.toPx()
            drawCircle(Color.Black.copy(alpha = 0.5f), r + 3.dp.toPx(), center + Offset(1.dp.toPx(), 1.5f.dp.toPx()))
            disco(metal, r + 2.5f.dp.toPx())
            drawCircle(Color(0xFF0A0A0A), r + 0.6f.dp.toPx())
            piloto(center, r, Rojo, luz)
        }
    }
}

/** La placa de características, remachada: la calibración (tocarla la cambia) y los datos del aparato. */
@Composable
private fun PlacaDeCaracteristicas(a4: Int, alTocar: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(4.dp))
            .clickable(onClickLabel = t("Cambiar la calibración", "Change the calibration"), role = Role.Button, onClick = alTocar)
            .drawBehind {
                val r = CornerRadius(4.dp.toPx())
                drawRoundRect(Color.Black.copy(alpha = 0.4f), Offset(1.dp.toPx(), 2.dp.toPx()), size, r)
                drawRoundRect(Brush.linearGradient(listOf(Color(0xFFD9C58E), Color(0xFFB0954F), Color(0xFFE2D19F), Color(0xFF8E7538)), Offset.Zero, Offset(size.width, size.height)), cornerRadius = r)
                val m = 3.dp.toPx()
                drawRoundRect(Color(0xFF3A2E14).copy(alpha = 0.7f), Offset(m, m), Size(size.width - 2 * m, size.height - 2 * m), CornerRadius(2.dp.toPx()), style = Stroke(0.8f.dp.toPx()))
                for (x in listOf(m * 2.2f, size.width - m * 2.2f)) for (y in listOf(m * 2.2f, size.height - m * 2.2f)) {
                    drawCircle(Color(0xFF5A4820), 2.2f.dp.toPx(), Offset(x, y))
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFF4E7BE), Color(0xFF9C8443)), Offset(x - 0.6f.dp.toPx(), y - 0.6f.dp.toPx()), 2.dp.toPx()), 1.7f.dp.toPx(), Offset(x, y))
                }
            }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(t("LA = $a4 Hz", "A4 = $a4 Hz"), color = Color(0xFF231A08), fontFamily = Mono, fontSize = 16.sp, letterSpacing = 1.sp)
        Text(t("CALIBRACIÓN · 117 V ~", "CALIBRATION · 117 V ~"), color = Color(0xFF3E3115), fontFamily = Barlow, fontSize = 10.sp, letterSpacing = 1.5.sp)
    }
}

/** Tornillo de cabeza ranurada sobre la chapa, con la textura de metal y su sombra. */
private fun DrawScope.tornillo(metal: ImageBitmap, c: Offset, r: Float, giro: Float) {
    drawCircle(Color.Black.copy(alpha = 0.4f), r * 1.02f, c + Offset(r * 0.12f, r * 0.2f))
    drawCircle(EsmalteOscuro, r * 0.98f, c)
    disco(metal, r * 0.9f, c)
    rotate(giro, c) {
        drawLine(Color.White.copy(alpha = 0.55f), c + Offset(-r * 0.62f, r * 0.12f), c + Offset(r * 0.62f, r * 0.12f), r * 0.2f)
        drawLine(Color(0xFF1C1C1E), c + Offset(-r * 0.62f, 0f), c + Offset(r * 0.62f, 0f), r * 0.24f)
    }
}
