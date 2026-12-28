package com.soratoon.app.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
    scaleDown: Float = 0.95f,
    onClick: () -> Unit
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "asmr_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            AsmrSound.playTap()
            if (AppSettings.asmrSound.value) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        }
}
