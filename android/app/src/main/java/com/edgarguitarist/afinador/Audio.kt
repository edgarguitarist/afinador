package com.edgarguitarist.afinador

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

private const val FS = 48000
private const val SALTO = 1024 // un análisis cada ~21 ms

/**
 * Un [Tono] por cada [SALTO] muestras del micrófono, mientras alguien lo recoja.
 *
 * Fuente VOICE_RECOGNITION: Android exige que venga sin supresión de ruido ni ganancia automática
 * (las dos falsean la altura), y con más nivel que UNPROCESSED, que deja una guitarra suave por
 * debajo del umbral de señal.
 */
@SuppressLint("MissingPermission") // la pantalla pide el permiso antes de recoger el flujo
fun tonos(): Flow<Tono> = flow {
    val minimo = AudioRecord.getMinBufferSize(FS, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT)
    val rec = AudioRecord(
        MediaRecorder.AudioSource.VOICE_RECOGNITION, FS,
        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT, maxOf(minimo, SALTO * 4 * 4),
    )
    try {
        check(rec.state == AudioRecord.STATE_INITIALIZED) { t("no está disponible", "it is not available") }
        rec.startRecording()
        check(rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) { t("está en uso por otra aplicación", "another app is using it") }
        val yin = Yin(FS)
        val ventana = FloatArray(yin.muestras) // siempre las últimas muestras, en orden
        var llenas = 0
        val bloque = FloatArray(SALTO)
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = rec.read(bloque, 0, SALTO, AudioRecord.READ_BLOCKING)
            check(n >= 0) { t("dejó de responder (error $n)", "it stopped responding (error $n)") }
            System.arraycopy(ventana, n, ventana, 0, ventana.size - n)
            System.arraycopy(bloque, 0, ventana, ventana.size - n, n)
            llenas = minOf(ventana.size, llenas + n)
            if (llenas == ventana.size) emit(yin.analizar(ventana))
        }
    } finally {
        rec.release()
    }
}.flowOn(Dispatchers.Default).conflate()
