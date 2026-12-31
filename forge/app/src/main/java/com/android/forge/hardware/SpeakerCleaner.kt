/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.hardware

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shakes water out of the speakers with a loud, deep tone.
 */
class SpeakerCleaner(context: Context, private val scope: CoroutineScope) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var job: Job? = null

    private val _progress = MutableStateFlow<Float?>(null)

    /** From 0 to 1, null when it isn't playing. */
    val progress = _progress.asStateFlow()

    /** The tone is far too loud for ears, so nothing may be connected that sits on them. */
    fun canStart(): Boolean = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .none { it.type in ON_EARS }

    fun start() {
        if (job?.isActive == true || !canStart()) return
        job = scope.launch(Dispatchers.IO) {
            val volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            try {
                _progress.value = 0f
                audio.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
                    0,
                )
                play { isActive && canStart() }
            } catch (e: RuntimeException) {
                Log.w("Forge", "Can't play the tone", e)
            } finally {
                withContext(NonCancellable) {
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
                    _progress.value = null
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
    }

    private fun play(goOn: () -> Boolean) {
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(format)
            .setBufferSizeInBytes(RATE)
            .build()
        try {
            track.preferredDevice = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .find { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            track.play()
            val block = ShortArray(RATE / 10 * 2)
            var phase = 0.0
            for (i in 0 until SECONDS * 10) {
                if (!goOn()) break
                phase = fill(block, i, phase)
                if (track.write(block, 0, block.size) < 0) break
                _progress.value = (i + 1f) / (SECONDS * 10)
            }
            track.stop()
        } finally {
            track.release()
        }
    }

    /**
     * A tenth of a second: 1.6 s of tone, 0.4 s of rest for the drops to fall. The pitch moves
     * around 165 Hz, as the drops don't all come loose at the same one.
     */
    private fun fill(block: ShortArray, index: Int, start: Double): Double {
        var phase = start
        val place = index % 20
        val frames = block.size / 2
        for (frame in 0 until frames) {
            val at = (place + frame.toDouble() / frames) / 16
            val loud = if (at >= 1) 0.0 else minOf(1.0, at * 20, (1 - at) * 20)
            phase += 2 * PI * (140 + 60 * at) / RATE
            val value = (sin(phase) * loud * 0.95 * Short.MAX_VALUE).toInt().toShort()
            block[frame * 2] = value
            block[frame * 2 + 1] = value
        }
        return phase % (2 * PI)
    }

    private companion object {
        const val RATE = 48_000
        const val SECONDS = 30

        val ON_EARS = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_HEARING_AID,
        )
    }
}
