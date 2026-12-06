package com.edgarguitarist.afinador

import androidx.compose.runtime.Composable

/** Un tema: otra piel para el mismo afinador. Solo dibuja la [Ui] que recibe. */
class Tema(val id: String, val nombre: String, val contenido: @Composable (Ui) -> Unit)

/** Los temas disponibles; el primero es el de fábrica. */
val TEMAS = listOf(
    Tema("pedal-mostaza", "Pedal mostaza") { TemaPedal(it, PEDAL_MOSTAZA) },
)
