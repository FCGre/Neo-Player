package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class AudioTelemetry(
    val spectrumBands: List<Float> = List(32) { 0f },
    val peakHoldBands: List<Float> = List(32) { 0f },
    val oscilloscopeLeft: List<Float> = List(96) { 0f },
    val oscilloscopeRight: List<Float> = List(96) { 0f },
    val vuLeft: Float = 0f,
    val vuRight: Float = 0f,
    val peakClipLeft: Boolean = false,
    val peakClipRight: Boolean = false,
    val bassEnergy: Float = 0f,
    val activeSampleRateHz: Int = 48000,
    val activeChannels: Int = 2,
    val processingPath: String = "FLOAT32 DSP",
    val activeCodec: String = "FLAC",
    val activeReplayGainDb: Float = 0f,
    val outputDeviceLabel: String = "SPEAKER",
    val phaseCorrelation: Float = 1f
)
