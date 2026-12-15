package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessorChain
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor

/**
 * Custom Media3 [AudioProcessorChain] that places [CyberDspAudioProcessor] **LAST** in the
 * processing pipeline:
 *
 *   [SilenceSkippingAudioProcessor] -> [SonicAudioProcessor] -> [CyberDspAudioProcessor]
 *
 * Why this ordering is critical in Media3 1.11+:
 * 1. Media3's default `DefaultAudioSink.Builder.setAudioProcessors(arrayOf(dsp))` places custom
 *    processors *before* [SilenceSkippingAudioProcessor]. Whenever a custom processor outputs
 *    `C.ENCODING_PCM_FLOAT`, `SilenceSkippingAudioProcessor.onConfigure()` unconditionally throws
 *    `UnhandledAudioFormatException` (even when skip-silence is disabled!).
 * 2. Placing [CyberDspAudioProcessor] LAST guarantees `SilenceSkippingAudioProcessor` and
 *    `SonicAudioProcessor` always receive standard `C.ENCODING_PCM_16BIT` from Media3's upstream
 *    `ToInt16PcmAudioProcessor`, while [CyberDspAudioProcessor] runs on 100% of decoded audio
 *    streams (16-bit MP3/AAC/OGG/OPUS, 24-bit FLAC, 32-bit WAV, mono, stereo, Pure Direct, and
 *    Chronos speed/pitch) — feeding real-time FFT Visualizer, Stereo VU, and CRT Oscilloscope
 *    telemetry without ever being bypassed or throwing format exceptions.
 */
@OptIn(UnstableApi::class)
class WalkmanAudioProcessorChain(
    private val dspProcessor: CyberDspAudioProcessor,
    private val silenceSkippingAudioProcessor: SilenceSkippingAudioProcessor = SilenceSkippingAudioProcessor(),
    private val sonicAudioProcessor: SonicAudioProcessor = SonicAudioProcessor()
) : AudioProcessorChain {

    private val processors: Array<AudioProcessor> = arrayOf(
        silenceSkippingAudioProcessor,
        sonicAudioProcessor,
        dspProcessor
    )

    override fun getAudioProcessors(): Array<AudioProcessor> = processors

    override fun applyPlaybackParameters(playbackParameters: PlaybackParameters): PlaybackParameters {
        sonicAudioProcessor.setSpeed(playbackParameters.speed)
        sonicAudioProcessor.setPitch(playbackParameters.pitch)
        return playbackParameters
    }

    override fun applySkipSilenceEnabled(skipSilenceEnabled: Boolean): Boolean {
        silenceSkippingAudioProcessor.setEnabled(skipSilenceEnabled)
        return skipSilenceEnabled
    }

    override fun getMediaDuration(playoutDuration: Long): Long {
        return if (sonicAudioProcessor.isActive()) {
            sonicAudioProcessor.getMediaDuration(playoutDuration)
        } else {
            playoutDuration
        }
    }

    override fun getSkippedOutputFrameCount(): Long {
        return silenceSkippingAudioProcessor.skippedFrames
    }
}
