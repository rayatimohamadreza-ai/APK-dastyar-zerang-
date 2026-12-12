package com.example.model

enum class LiveConversationPhase(val labelFa: String) {
  IDLE("آماده شروع"),
  LISTENING("در حال گوش دادن..."),
  THINKING("در حال پردازش و پاسخ..."),
  SPEAKING("در حال خواندن پاسخ..."),
  PAUSED("مکالمه متوقف موقت شد"),
}

enum class WakeWordMode(val key: String, val labelFa: String, val descFa: String) {
  BOTH(
    key = "both",
    labelFa = "هر دو فرمان بیدارباش",
    descFa = "«مشتی چه خبر؟» یا «دستیار»",
  ),
  MASHTI(
    key = "mashti",
    labelFa = "فقط «مشتی چه خبر؟»",
    descFa = "عبارت صمیمی و اختصاصی",
  ),
  DASTYAR(
    key = "dastyar",
    labelFa = "فقط «دستیار»",
    descFa = "«دستیار» یا «دستیار زرنگ»",
  );

  companion object {
    fun fromKey(key: String?): WakeWordMode =
      entries.firstOrNull { it.key == key } ?: BOTH
  }
}

data class WakeWordServiceUiState(
  val isServiceRunning: Boolean = false,
  val isListeningForWakeWord: Boolean = false,
  val activeMode: WakeWordMode = WakeWordMode.BOTH,
  val statusTextFa: String = "سرویس بیدارباش خاموش است",
  val lastHeardSnippet: String = "",
  val lastTriggeredPhrase: String? = null,
  val triggerCount: Int = 0,
  val errorMessage: String? = null,
)

data class WakeWordTriggerEvent(
  val matchedPhrase: String,
  val followUpCommand: String,
  val timestampMs: Long,
)

object WakeWordMatcher {
  private val mashtiVariants =
    listOf(
      "مشتی چه خبر",
      "مشتی چخبر",
      "مشتی چ خبر",
      "چه خبر مشتی",
      "مشتی چطوری",
    )

  private val dastyarVariants =
    listOf(
      "دستیار زرنگ",
      "سلام دستیار",
      "های دستیار",
      "دستیار",
    )

  fun normalizePersian(raw: String): String {
    if (raw.isBlank()) return ""
    val sb = StringBuilder(raw.length)
    for (ch in raw.lowercase()) {
      when (ch) {
        'ي', 'ى', 'ئ' -> sb.append('ی')
        'ك' -> sb.append('ک')
        'ة', 'ۀ' -> sb.append('ه')
        'أ', 'إ', 'آ' -> sb.append('ا')
        '\u200C' -> sb.append(' ')
        in '\u064B'..'\u065F', '\u0670' -> Unit
        '؟', '?', '!', '،', ',', '.', ':', '؛', '"', '\'', '«', '»', '-', '_' -> sb.append(' ')
        else -> sb.append(ch)
      }
    }
    return sb.toString().trim().replace(Regex("\\s+"), " ")
  }

  fun matchesWakeWord(transcript: String, mode: WakeWordMode): String? {
    val normalized = normalizePersian(transcript)
    if (normalized.isEmpty()) return null

    if (mode == WakeWordMode.BOTH || mode == WakeWordMode.MASHTI) {
      for (variant in mashtiVariants) {
        if (containsPhrase(normalized, variant)) {
          return "مشتی چه خبر؟"
        }
      }
    }

    if (mode == WakeWordMode.BOTH || mode == WakeWordMode.DASTYAR) {
      for (variant in dastyarVariants) {
        if (containsPhrase(normalized, variant)) {
          return if (variant == "دستیار زرنگ") "دستیار زرنگ" else "دستیار"
        }
      }
    }

    return null
  }

  fun extractFollowUpCommand(transcript: String, matchedLabel: String): String {
    val normalized = normalizePersian(transcript)
    if (normalized.isEmpty()) return ""
    val allCandidates =
      when (matchedLabel) {
        "مشتی چه خبر؟" -> mashtiVariants
        "دستیار زرنگ" -> listOf("دستیار زرنگ", "سلام دستیار", "های دستیار", "دستیار")
        else -> dastyarVariants + mashtiVariants
      }
    for (candidate in allCandidates) {
      val idx = normalized.indexOf(candidate)
      if (idx >= 0) {
        val tail = normalized.substring(idx + candidate.length).trim()
        if (tail.isNotEmpty()) return tail
      }
    }
    return ""
  }

  private fun containsPhrase(normalizedText: String, phrase: String): Boolean {
    if (normalizedText == phrase) return true
    val paddedText = " $normalizedText "
    val paddedPhrase = " $phrase "
    return paddedText.contains(paddedPhrase)
  }
}
