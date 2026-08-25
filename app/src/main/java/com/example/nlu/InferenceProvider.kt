package com.example.nlu

/**
 * Pluggable Inference Provider Interface per PRD §11 & IMPLEMENTATION.md §2.1
 */
interface InferenceProvider {
    /**
     * Takes a raw audio recording and returns a raw JSON string
     * matching one of the schemas. Must not throw on
     * model-side ambiguity — ambiguity goes into unresolved_fields.
     * May throw only on transport/network failure.
     */
    suspend fun transcribeAndExtract(
        audioBytes: ByteArray,
        audioFormat: AudioFormat,
        promptContext: PromptContext
    ): String // raw JSON, unvalidated

    /**
     * Extracts structured JSON from text transcript
     */
    suspend fun extractFromText(
        transcript: String,
        promptContext: PromptContext
    ): String

    val providerId: String // e.g. "openrouter-nemotron-omni"
    val isOffline: Boolean // false for MVP cloud provider
}
