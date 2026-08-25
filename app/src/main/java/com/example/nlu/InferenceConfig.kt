package com.example.nlu

object InferenceConfig {
    /**
     * Target OpenRouter model ID per PRD §11 & IMPLEMENTATION.md §10.
     * Single named constant for pluggable model swap.
     */
    const val MODEL_ID = "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free"

    const val OPENROUTER_API_URL = "https://openrouter.ai/api/v1/chat/completions"

    const val REQUEST_TIMEOUT_SECONDS = 10L
    const val MAX_RECORDING_DURATION_MS = 20_000L // 20-second hard cap
    const val SILENCE_DETECTION_THRESHOLD_MS = 1_500L // 1.5s silence auto-stop
    const val CONFIDENCE_THRESHOLD = 0.6f
}
