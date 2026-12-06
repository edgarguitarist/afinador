package com.edgarguitarist.afinador

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.pow

/** Un tema: otra piel para el mismo afinador. Solo dibuja la [Ui] que recibe. */
class Tema(val id: String, private val es: String, private val en: String, val contenido: @Composable (Ui) -> Unit) {
    val nombre get() = t(es, en)
}

/** Los temas disponibles, en el orden de la pedalera. El de fábrica es [TEMA_DE_FABRICA]. */
const val TEMA_DE_FABRICA = "pedal-mostaza"

val TEMAS = listOf(
    Tema("pedal-pisador", "Pedal de pisador", "Stomp pedal") { TemaPisador(it) },
    Tema("caja-aluminio", "Caja de aluminio", "Aluminium box") { TemaAluminio(it) },
    Tema("digital-azul", "Multiefectos digital", "Digital multi-effects") { TemaDigital(it) },
    Tema("amplificador", "Amplificador", "Amplifier") { TemaAmpli(it) },
    Tema("lcd", "Pantalla pequeña", "Small screen") { TemaLcd(it) },
    Tema("luces", "Solo luces", "Lights only") { TemaLuces(it) },
    Tema("estrobo", "Estrobo", "Strobe") { TemaEstrobo(it) },
    Tema("casetera", "Casetera", "Cassette player") { TemaCasetera(it) },
    Tema("pedal-crema", "Pedal crema", "Cream pedal") { TemaPedal(it, PEDAL_CREMA) },
    Tema("pedal-negro", "Pedal negro", "Black pedal") { TemaPedal(it, PEDAL_NEGRO) },
    Tema("pedal-mostaza", "Pedal mostaza", "Mustard pedal") { TemaPedal(it, PEDAL_MOSTAZA) },
)

/**
 * Una [Ui] de muestra, sin micrófono: para las miniaturas de la pedalera y para las capturas.
 * [demo]: reposo | afinando (segunda cuerda a −12 cents, la primera ya afinada) | afinada | pausa.
 * [instrumento]: guitar | ukulele | chromatic (modo LIBRE).
 */
internal fun uiDeMuestra(demo: String = "afinando", instrumento: String = "guitar"): Ui {
    val elegido = INSTRUMENTOS.find { it.id == instrumento }
    val cuerdas = elegido?.afinaciones?.get(0)?.cuerdas.orEmpty()
    val suena = cuerdas.getOrNull(1)
    fun muestra(cents: Double, afinada: Boolean) = Lectura(
        suena?.nota ?: "A2", cents, cents,
        semiAFrecuencia(suena?.semi ?: -24, 440) * 2.0.pow(cents / 1200), if (suena != null) 1 else null, afinada,
    )
    val lectura = when (demo) {
        "afinando" -> muestra(-12.0, false)
        "afinada" -> muestra(1.0, true)
        else -> null
    }
    val nada: (Int) -> Unit = {}
    return Ui(
        lectura = lectura, activo = demo != "pausa", modo = if (elegido == null) t("LIBRE", "FREE") else "AUTO", a4 = 440,
        instrumento = Selector(
            t("INSTRUMENTO", "INSTRUMENT"), INSTRUMENTOS.map { it.nombre.uppercase() } + t("LIBRE", "FREE"),
            INSTRUMENTOS.indexOf(elegido).let { if (it < 0) INSTRUMENTOS.size else it }, nada,
        ),
        afinacion = Selector(
            t("AFINACIÓN", "TUNING"),
            elegido?.afinaciones?.map { it.nombre.substringBefore(" (").uppercase() } ?: listOf(t("CUALQUIER NOTA", "ANY NOTE")), 0, nada,
        ),
        teclas = cuerdas.mapIndexed { i, c ->
            Tecla(c.nota.trimEnd { it.isDigit() }, c.nota, cuerdas.size - i, lectura != null && i == 0, lectura != null && i == 1, false)
        },
        aviso = "", alFijar = nada, alPausar = {}, alCalibrar = {}, alCambiarTema = {},
    )
}

/** La pedalera: todos los temas en miniatura, dibujados de verdad, para elegir uno. */
@Composable
fun Pedalera(actual: String, alElegir: (String) -> Unit, alCerrar: () -> Unit) {
    BackHandler(onBack = alCerrar)
    val muestra = remember { uiDeMuestra() }
    val pantalla = LocalConfiguration.current
    Column(Modifier.fillMaxSize().background(Mesa).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            Text(t("TEMAS", "THEMES"), color = Hueso, fontFamily = Bungee, fontSize = 26.sp)
            Text(
                t("CERRAR", "CLOSE"),
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = alCerrar).padding(12.dp),
                color = Ambar, fontFamily = Barlow, fontSize = 15.sp, letterSpacing = 2.sp,
            )
        }
        LazyVerticalGrid(
            GridCells.Fixed(3), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(TEMAS, key = { it.id }) { tema ->
                val elegido = tema.id == actual
                val forma = RoundedCornerShape(10.dp)
                Column(
                    Modifier.clip(forma).clickable(role = Role.Button) { alElegir(tema.id) }
                        .semantics { contentDescription = tema.nombre + if (elegido) t(", en uso", ", in use") else "" },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // El tema entero, a tamaño de pantalla, encogido hasta caber en la casilla.
                    BoxWithConstraints(
                        Modifier.fillMaxWidth().aspectRatio(pantalla.screenWidthDp.toFloat() / pantalla.screenHeightDp)
                            .clip(forma).border(if (elegido) 3.dp else 1.dp, if (elegido) Ambar else Color(0xFF3A3630), forma),
                    ) {
                        val escala = maxWidth / pantalla.screenWidthDp.dp
                        Box(
                            Modifier.requiredSize(pantalla.screenWidthDp.dp, pantalla.screenHeightDp.dp)
                                .graphicsLayer { scaleX = escala; scaleY = escala }
                                .clearAndSetSemantics {},
                        ) { tema.contenido(muestra) }
                        // Una lámina encima: los toques eligen el tema, no mueven sus perillas.
                        Box(Modifier.matchParentSize().clickable(role = Role.Button) { alElegir(tema.id) })
                    }
                    Text(
                        tema.nombre.uppercase(), color = if (elegido) Ambar else Hueso, fontFamily = Barlow,
                        fontSize = 13.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center, lineHeight = 15.sp,
                    )
                }
            }
        }
    }
}
