package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sin

object AudioSynth {
    // Generates a double-tone pluck sound mimicking high-pitched electronic pop notifications (e.g. Grindr-like beep pop)
    suspend fun playGrindrPop() = withContext(Dispatchers.Default) {
        val sampleRate = 44100
        val freq1 = 1480.0
        val dur1 = 0.08 // 80 ms
        val freq2 = 1960.0
        val dur2 = 0.12 // 120 ms
        val pauseDur = 0.015 // 15 ms pause between

        val numSamples1 = (sampleRate * dur1).toInt()
        val numSamples2 = (sampleRate * dur2).toInt()
        val numSamplesPause = (sampleRate * pauseDur).toInt()
        val totalLength = numSamples1 + numSamplesPause + numSamples2

        val buffer = ShortArray(totalLength)

        // Generate frequency 1 with dynamic decay window
        for (i in 0 until numSamples1) {
            val progress = i.toDouble() / numSamples1
            val angle = 2.0 * Math.PI * i / (sampleRate / freq1)
            // Linear decay factor + sine window to suppress click pop
            val envelope = (1.0 - progress) * sin(Math.PI * progress)
            buffer[i] = (sin(angle) * 32767.0 * 0.45 * envelope).toInt().toShort()
        }

        // Silent gap
        for (i in numSamples1 until (numSamples1 + numSamplesPause)) {
            buffer[i] = 0
        }

        // Generate frequency 2
        for (i in 0 until numSamples2) {
            val idx = numSamples1 + numSamplesPause + i
            val progress = i.toDouble() / numSamples2
            val angle = 2.0 * Math.PI * i / (sampleRate / freq2)
            val envelope = (1.0 - progress) * sin(Math.PI * progress)
            buffer[idx] = (sin(angle) * 32767.0 * 0.60 * envelope).toInt().toShort()
        }

        try {
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            audioTrack.write(buffer, 0, buffer.size)
            audioTrack.play()
            // Wait for audio track to stop playing physically before releasing resources
            kotlinx.coroutines.delay(((dur1 + pauseDur + dur2) * 1000 + 100).toLong())
            audioTrack.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
