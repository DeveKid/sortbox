package com.sortbox.sms.ai

/**
 * Pluggable Tier-3 adapter interface for optional on-device LLM inference
 * (e.g. LiteRT / Gemma 3 1B or Android AICore Gemini Nano when available on device).
 * Keeping this behind an interface ensures Sortbox stays ~7 MB out of the box
 * while supporting richer offline thread summaries on flagship hardware.
 */
interface LocalModelProvider {
    val name: String
    val isReady: Boolean
    suspend fun summarizeThread(messages: List<String>): String?
}

/**
 * Default ultra-lightweight extractive summarizer (0 MB extra download).
 */
class ExtractiveLocalSummarizer : LocalModelProvider {
    override val name: String = "Sortbox Extractive Micro-Engine (Built-in)"
    override val isReady: Boolean = true

    override suspend fun summarizeThread(messages: List<String>): String? {
        if (messages.isEmpty()) return null
        val joined = messages.takeLast(5).joinToString(" ")
        val sentences = joined.split(Regex("""(?<=[.!?])\s+"""))
            .map { it.trim() }
            .filter { it.length >= 16 }
        return when {
            sentences.isEmpty() -> messages.last().take(120)
            sentences.size == 1 -> sentences.first().take(140)
            else -> {
                val important = sentences.sortedByDescending { s ->
                    val l = s.lowercase()
                    var score = 0
                    if (l.contains("due") || l.contains("bill") || l.contains("otp")) score += 4
                    if (l.contains("debited") || l.contains("credited") || l.contains("refund")) score += 4
                    if (l.contains("pnr") || l.contains("flight") || l.contains("train")) score += 4
                    if (Regex("""\d""").containsMatchIn(l)) score += 2
                    score
                }
                important.take(2).joinToString(" ")
            }
        }
    }
}
