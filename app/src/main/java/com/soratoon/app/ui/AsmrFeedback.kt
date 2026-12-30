package com.soratoon.app.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.soratoon.app.data.AppSettings
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object AsmrSound {
    private const val SAMPLE_RATE = 44100
    private val tapPcm: ShortArray by lazy {
        // Soft, warm, ASMR wooden/bubble tap (~22ms)
        val count = (SAMPLE_RATE * 0.022).toInt()
        ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 210.0)
            val freq = 340.0 + 180.0 * exp(-t * 320.0)
            val wave = sin(2.0 * PI * freq * t) * 0.65 + sin(2.0 * PI * (freq * 1.5) * t) * 0.25
            (wave * env * 9000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun playTap() {
        if (!AppSettings.asmrSound.value) return
        Thread {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(tapPcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(tapPcm, 0, tapPcm.size)
                track.play()
                Thread.sleep(40)
                track.stop()
                track.release()
            }
        }.start()
    }
}

fun Modifier.asmrClickable(
    @Suppress("UNUSED_PARAMETER") scaleDown: Float = 0.95f,
    focusShape: Shape = RoundedCornerShape(8.dp),
    onClick: () -> Unit
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    var isFocused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { isFocused = it.isFocused }
        .graphicsLayer {
            val s = if (isFocused) 1.04f else 1f
            scaleX = s
            scaleY = s
        }
        .then(
            if (isFocused) {
                Modifier.border(2.dp, Color.White, focusShape)
            } else {
                Modifier
            }
        )
        .clickable {
            AsmrSound.playTap()
            if (AppSettings.asmrSound.value) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        }
}
