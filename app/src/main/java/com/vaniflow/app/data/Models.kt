package com.vaniflow.app.data

enum class ToneMode(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val systemInstruction: String
) {
    NATURAL(
        id = "natural",
        label = "Natural",
        shortLabel = "Auto",
        description = "Clean punctuation, zero filler words, keeps your natural voice.",
        systemInstruction = "Rewrite cleanly with exact punctuation and capitalization. Remove all filler words (um, uh, like, you know, basically, I mean), false starts, and stutters. Resolve self-corrections (keep only the corrected statement). Preserve the speaker's natural phrasing, tone, and language/script."
    ),
    CHAT(
        id = "chat",
        label = "Message",
        shortLabel = "Chat",
        description = "Crisp, warm, and ready for WhatsApp, Slack, or DM.",
        systemInstruction = "Format as a natural, concise chat message suitable for WhatsApp or Slack. Remove filler words and stutters, resolve self-corrections, keep it punchy and friendly without sounding stiff or overly formal. Avoid unnecessary trailing periods on very short one-line replies."
    ),
    EMAIL(
        id = "email",
        label = "Email",
        shortLabel = "Email",
        description = "Structured paragraphs, crisp greetings, polished sign-off.",
        systemInstruction = "Format as a clear, polite, well-structured email body with clean paragraph breaks. Put greetings (e.g. 'Hi Name,') on their own line and sign-offs on their own line. Remove filler words, resolve self-corrections, and fix grammar strictly without inventing facts."
    ),
    FORMAL(
        id = "formal",
        label = "Formal",
        shortLabel = "Formal",
        description = "Executive tone, no contractions, crisp grammar.",
        systemInstruction = "Polish into articulate, formal, executive-ready prose. Expand casual contractions (don't -> do not, can't -> cannot, I'm -> I am), eliminate filler words and repetition, and ensure impeccable grammar and clarity without changing meaning."
    ),
    NOTES(
        id = "notes",
        label = "Notes",
        shortLabel = "Notes",
        description = "Turns rambling ideas into structured bullet points.",
        systemInstruction = "Organize the dictation into crisp, scannable bullet points prefixed with '- ' whenever there are multiple ideas, items, or steps. Remove filler words and keep every factual detail intact."
    ),
    CODE(
        id = "code",
        label = "Code / Tech",
        shortLabel = "Code",
        description = "Preserves symbols, camelCase, snake_case, and dev terms.",
        systemInstruction = "Format accurately for a software engineer writing docs, PR comments, prompts, or code notes. Preserve exact technical identifiers, CLI commands, API names, camelCase, snake_case, and inline punctuation. Do not add conversational fluff."
    );

    companion object {
        fun fromId(id: String): ToneMode = entries.firstOrNull { it.id == id } ?: NATURAL
    }
}

enum class EngineType(
    val id: String,
    val label: String,
    val badge: String,
    val summary: String
) {
    ON_DEVICE(
        id = "on_device",
        label = "On-Device Free",
        badge = "OFFLINE",
        summary = "Zero setup, instant streaming via Android Speech + Smart Local Cleanup."
    ),
    GROQ_TURBO(
        id = "groq_turbo",
        label = "Groq Turbo AI",
        badge = "FASTEST",
        summary = "Free key from console.groq.com — Whisper Large v3 Turbo + Llama 3.3 (~0.3s)."
    ),
    CUSTOM_OPENAI(
        id = "custom_openai",
        label = "Custom Endpoint",
        badge = "PRO",
        summary = "Any free OpenAI-compatible server (Cerebras, OpenRouter, Ollama, whisper.cpp)."
    );

    companion object {
        fun fromId(id: String): EngineType = entries.firstOrNull { it.id == id } ?: ON_DEVICE
    }
}

data class LanguageOption(
    val code: String,
    val label: String,
    val shortLabel: String,
    val androidLocale: String,
    val whisperCode: String?
)

object SupportedLanguages {
    val ALL = listOf(
        LanguageOption("auto", "Auto Detect", "AUTO", "en-IN", null),
        LanguageOption("en-IN", "English (India)", "EN-IN", "en-IN", "en"),
        LanguageOption("en-US", "English (US)", "EN", "en-US", "en"),
        LanguageOption("hinglish", "Hinglish (Mix)", "HI+EN", "hi-IN", "hi"),
        LanguageOption("hi-IN", "Hindi (हिन्दी)", "HI", "hi-IN", "hi"),
        LanguageOption("ta-IN", "Tamil (தமிழ்)", "TA", "ta-IN", "ta"),
        LanguageOption("te-IN", "Telugu (తెలుగు)", "TE", "te-IN", "te"),
        LanguageOption("bn-IN", "Bengali (বাংলা)", "BN", "bn-IN", "bn"),
        LanguageOption("mr-IN", "Marathi (मराठी)", "MR", "mr-IN", "mr"),
        LanguageOption("gu-IN", "Gujarati (ગુજરાતી)", "GU", "gu-IN", "gu"),
        LanguageOption("kn-IN", "Kannada (ಕನ್ನಡ)", "KN", "kn-IN", "kn"),
        LanguageOption("ml-IN", "Malayalam (മലയാളം)", "ML", "ml-IN", "ml"),
        LanguageOption("pa-IN", "Punjabi (ਪੰਜਾਬੀ)", "PA", "pa-IN", "pa"),
        LanguageOption("es-ES", "Spanish", "ES", "es-ES", "es"),
        LanguageOption("fr-FR", "French", "FR", "fr-FR", "fr"),
        LanguageOption("de-DE", "German", "DE", "de-DE", "de"),
        LanguageOption("ja-JP", "Japanese", "JA", "ja-JP", "ja"),
        LanguageOption("pt-BR", "Portuguese", "PT", "pt-BR", "pt")
    )

    fun byCode(code: String): LanguageOption =
        ALL.firstOrNull { it.code == code } ?: ALL[1]
}

object GroqModels {
    val STT_MODELS = listOf(
        "whisper-large-v3-turbo" to "Whisper v3 Turbo (Fastest • ~0.3s)",
        "whisper-large-v3" to "Whisper v3 (Max Accuracy)",
        "distil-whisper-large-v3-en" to "Distil Whisper EN (Ultra-Light)"
    )

    val LLM_MODELS = listOf(
        "llama-3.1-8b-instant" to "Llama 3.1 8B Instant (~150ms)",
        "llama-3.3-70b-versatile" to "Llama 3.3 70B Versatile (Smartest)",
        "gemma2-9b-it" to "Gemma 2 9B (Balanced)",
        "none" to "Skip LLM (Use Instant Local Cleanup)"
    )
}

data class DictionaryEntry(
    val id: String,
    val spoken: String,
    val preferred: String,
    val enabled: Boolean = true
)

data class VoiceSnippet(
    val id: String,
    val trigger: String,
    val expansion: String,
    val enabled: Boolean = true
)

data class DictationItem(
    val id: String,
    val rawText: String,
    val polishedText: String,
    val tone: ToneMode,
    val engineUsed: EngineType,
    val languageCode: String,
    val durationMs: Long,
    val processingMs: Long,
    val wordCount: Int,
    val wpm: Int,
    val fillersRemoved: Int,
    val timestampMs: Long,
    val source: String = "studio"
)

data class AppSettings(
    val engineType: EngineType = EngineType.ON_DEVICE,
    val groqApiKey: String = "",
    val sttModel: String = "whisper-large-v3-turbo",
    val llmModel: String = "llama-3.1-8b-instant",
    val customBaseUrl: String = "https://api.groq.com/openai/v1",
    val customApiKey: String = "",
    val customSttModel: String = "whisper-large-v3-turbo",
    val customLlmModel: String = "llama-3.1-8b-instant",
    val activeTone: ToneMode = ToneMode.NATURAL,
    val languageCode: String = "en-IN",
    val removeFillers: Boolean = true,
    val removeHinglishFillers: Boolean = true,
    val resolveSelfCorrections: Boolean = true,
    val spokenPunctuation: Boolean = true,
    val autoCapitalize: Boolean = true,
    val hapticFeedback: Boolean = true,
    val autoCopyInStudio: Boolean = true,
    val autoFallbackToLocal: Boolean = true,
    val darkTheme: Boolean = false,
    val floatingPillEnabled: Boolean = false,
    val autoShowBubbleOnKeyboard: Boolean = false,
    val autoPasteViaAccessibility: Boolean = false,
    val perAppAutoTone: Boolean = true,
    val clipboardHistoryEnabled: Boolean = true,
    val excludedPackages: Set<String> = emptySet(),
    val appToneOverrides: Map<String, ToneMode> = emptyMap()
) {
    override fun toString(): String =
        "AppSettings(engineType=$engineType, sttModel=$sttModel, llmModel=$llmModel, activeTone=$activeTone, languageCode=$languageCode, groqApiKey=${if (groqApiKey.isBlank()) "<empty>" else "<redacted>"}, customApiKey=${if (customApiKey.isBlank()) "<empty>" else "<redacted>"}, darkTheme=$darkTheme, autoShow=$autoShowBubbleOnKeyboard, autoPaste=$autoPasteViaAccessibility, perAppAutoTone=$perAppAutoTone)"
}

data class ClipboardItem(
    val id: String,
    val text: String,
    val pinned: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AppRulePreset(
    val packageName: String,
    val label: String,
    val defaultTone: ToneMode
)

object CommonApps {
    val PRESETS = listOf(
        AppRulePreset("com.whatsapp", "WhatsApp", ToneMode.CHAT),
        AppRulePreset("com.google.android.gm", "Gmail", ToneMode.EMAIL),
        AppRulePreset("com.instagram.android", "Instagram", ToneMode.CHAT),
        AppRulePreset("org.telegram.messenger", "Telegram", ToneMode.CHAT),
        AppRulePreset("com.Slack", "Slack", ToneMode.CHAT),
        AppRulePreset("com.openai.chatgpt", "ChatGPT", ToneMode.NOTES),
        AppRulePreset("com.google.android.keep", "Google Keep", ToneMode.NOTES),
        AppRulePreset("com.microsoft.office.outlook", "Outlook", ToneMode.EMAIL),
        AppRulePreset("com.github.android", "GitHub", ToneMode.CODE)
    )

    fun defaultToneForPackage(pkg: String?): ToneMode? {
        if (pkg.isNullOrBlank()) return null
        return when {
            pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b" ||
                pkg == "org.telegram.messenger" || pkg == "com.instagram.android" ||
                pkg.equals("com.slack", ignoreCase = true) || pkg == "com.discord" ||
                pkg == "com.microsoft.teams" || pkg == "com.google.android.apps.messaging" -> ToneMode.CHAT
            pkg == "com.google.android.gm" || pkg == "com.microsoft.office.outlook" ||
                pkg == "com.yahoo.mobile.client.android.mail" -> ToneMode.EMAIL
            pkg == "com.google.android.keep" || pkg == "notion.id" ||
                pkg == "md.obsidian" || pkg == "com.openai.chatgpt" -> ToneMode.NOTES
            pkg == "com.github.android" || pkg == "com.termux" -> ToneMode.CODE
            else -> null
        }
    }
}

data class UsageStats(
    val totalDictations: Int = 0,
    val totalWords: Int = 0,
    val totalFillersRemoved: Int = 0,
    val totalDurationMs: Long = 0L,
    val totalProcessingMs: Long = 0L,
    val avgWpm: Int = 0,
    val timeSavedSeconds: Long = 0L,
    val streakDays: Int = 0
)

enum class DictationPhase {
    IDLE,
    LISTENING,
    PROCESSING,
    DONE,
    ERROR
}

data class DictationUiState(
    val phase: DictationPhase = DictationPhase.IDLE,
    val liveAmplitude: Float = 0f,
    val waveformHistory: List<Float> = List(28) { 0.08f },
    val interimText: String = "",
    val elapsedMs: Long = 0L,
    val lastResult: DictationItem? = null,
    val activeEngineLabel: String = "On-Device",
    val statusNote: String? = null,
    val errorMessage: String? = null
)

data class CleanupOutput(
    val text: String,
    val fillersRemoved: Int,
    val correctionsApplied: Int,
    val snippetsExpanded: Int,
    val dictionaryHits: Int
)
