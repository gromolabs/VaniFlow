package com.vaniflow.app.core

import com.vaniflow.app.data.AppSettings
import com.vaniflow.app.data.CleanupOutput
import com.vaniflow.app.data.DictionaryEntry
import com.vaniflow.app.data.ToneMode
import com.vaniflow.app.data.VoiceSnippet

/**
 * Pure Kotlin local dictation cleanup engine.
 *
 * Intentionally has zero `android.*` or `org.json.*` dependencies so it runs
 * identically on device and in fast JVM JUnit tests.
 */
object SmartTextProcessor {

    private const val OPEN_QUOTE_SENTINEL = "\u0001"
    private const val CLOSE_QUOTE_SENTINEL = "\u0002"
    private const val DICT_PLACEHOLDER_START = "\u0003"
    private const val DICT_PLACEHOLDER_END = "\u0004"
    private const val CODE_LPAREN = "\u0005"
    private const val CODE_RPAREN = "\u0006"
    private const val CODE_LBRACKET = "\u0007"
    private const val CODE_RBRACKET = "\u0008"
    private const val CODE_LBRACE = "\u000E"
    private const val CODE_RBRACE = "\u000F"

    private val NON_PERIOD_PRECEDING_MODIFIERS = setOf(
        "time", "grace", "trial", "waiting", "notice", "pay", "billing", "probation",
        "return", "cooling", "short", "long", "brief", "certain", "fixed", "given",
        "extended", "specific", "entire", "whole", "same", "next", "last", "first",
        "second", "third", "that", "this", "a", "an", "the", "my", "her", "his",
        "your", "our", "their", "its", "one", "two", "three", "class", "free",
        "study", "open", "closed", "active", "peak", "quiet", "busy", "recovery",
        "gestation", "incubation", "retention", "warranty", "holding", "transition",
        "adjustment", "reporting", "accounting", "fiscal", "tax", "review", "booking",
        "renewal", "enrollment", "registration", "application", "blackout", "cooldown",
        "warmup", "test", "demo", "history", "ancient", "modern", "colonial", "baroque",
        "medieval", "renaissance", "victorian", "week", "day", "month", "year", "hour",
        "minute", "over", "during", "for", "in", "after", "before", "per", "each",
        "every", "any", "no", "some", "another", "different"
    )

    private val NON_PERIOD_FOLLOWING_WORDS = setOf(
        "of", "drama", "piece", "pain", "cramps", "poverty", "track", "tracker",
        "cycle", "table", "is", "was", "are", "were", "has", "had", "will", "would",
        "can", "could", "may", "might", "should", "must", "ends", "ended", "ending",
        "lasts", "lasted", "starts", "started", "began", "begins", "from", "between",
        "until", "till", "when", "where", "during", "for", "with", "without", "after",
        "before", "per"
    )

    private val NON_DASH_PRECEDING_WORDS = setOf(
        "a", "the", "quick", "short", "mad", "meter", "yard", "door", "little",
        "tiny", "small", "big", "great", "final", "last", "first", "sprint",
        "don't", "dont", "will", "would", "could", "should", "can", "to", "just",
        "let's", "lets"
    )

    private val NON_DASH_FOLLOWING_WORDS = setOf(
        "of", "to", "out", "off", "through", "into", "across", "away", "back",
        "down", "over", "board", "cam"
    )

    private val NON_COLON_FOLLOWING_WORDS = setOf(
        "cancer", "health", "cleanse", "surgery", "polyp", "polyps", "screen",
        "screening", "infection", "issue", "issues", "disease"
    )

    private val DAY_WORDS = setOf(
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "today", "tomorrow", "yesterday"
    )

    private val MONTH_WORDS = setOf(
        "january", "february", "march", "april", "may", "june", "july",
        "august", "september", "october", "november", "december",
        "jan", "feb", "mar", "apr", "jun", "jul", "aug", "sep", "sept", "oct", "nov", "dec"
    )

    private val NUMBER_WORDS = setOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen", "twenty", "thirty", "forty", "fifty",
        "sixty", "seventy", "eighty", "ninety", "hundred", "thousand"
    )

    private val CODE_CASE_STOP_WORDS = setOf(
        "and", "or", "but", "so", "if", "else", "then", "that", "this", "these", "those",
        "is", "are", "was", "were", "be", "to", "in", "on", "at", "by", "for", "of",
        "with", "from", "into", "as", "when", "where", "which", "while", "before",
        "after", "until", "will", "would", "can", "could", "should", "must",
        "return", "returns", "equal", "equals", "take", "takes", "accept", "accepts",
        "call", "calls", "set", "using", "via", "than", "because"
    )

    private val NON_STUTTER_WORDS = setOf(
        "had", "that", "can", "will", "very", "really", "so", "too", "far", "long",
        "bye", "ha", "no", "wait", "go", "boom", "knock", "well", "many", "much", "oh"
    )

    private val KEEP_BEFORE_TWO_WORD_REPLACE = setOf(
        "to", "at", "on", "in", "for", "with", "from", "by", "of", "the", "a", "an",
        "my", "our", "your", "his", "her", "their", "grab", "buy", "send", "call",
        "email", "get", "have", "make", "take", "give", "meet", "see", "ask", "tell",
        "bring", "is", "are", "was", "were", "be", "do", "did", "will", "would",
        "can", "could", "should", "eat", "drink", "book", "open", "close", "use"
    )

    private val CORRECTION_CLAUSE_BREAK_WORDS = setOf(
        "and", "but", "so", "because", "then", "please", "or"
    )

    private val I_MEAN_BLOCKED_PREV = setOf(
        "what", "that", "when", "if", "you", "they", "we", "who", "which"
    )

    private val I_MEAN_BLOCKED_NEXT = setOf(
        "it", "well", "to", "no", "business", "that", "is", "was", "this", "not",
        "nothing", "anything", "something", "everything", "really", "actually",
        "just", "very", "so", "we", "you", "they", "he", "she"
    )

    private val FORMAL_CONTRACTIONS = listOf(
        "don't" to "do not",
        "can't" to "cannot",
        "won't" to "will not",
        "isn't" to "is not",
        "aren't" to "are not",
        "didn't" to "did not",
        "doesn't" to "does not",
        "couldn't" to "could not",
        "shouldn't" to "should not",
        "wouldn't" to "would not",
        "haven't" to "have not",
        "hasn't" to "has not",
        "i'm" to "I am",
        "you're" to "you are",
        "we're" to "we are",
        "they're" to "they are",
        "it's" to "it is",
        "that's" to "that is",
        "there's" to "there is",
        "i'll" to "I will",
        "we'll" to "we will",
        "i've" to "I have",
        "we've" to "we have",
        "gonna" to "going to",
        "wanna" to "want to",
        "gotta" to "have to",
        "kinda" to "somewhat"
    )

    private val NOTES_CUE_WORDS = listOf("first", "second", "third", "next", "also", "finally")
    private val NOTES_BLOCKED_PREV = setOf(
        "the", "a", "an", "my", "our", "your", "his", "her", "their", "this", "that",
        "at", "in", "on", "for", "of", "to"
    )

    private val DIGIT_OR_TIME_REGEX = Regex("""^\d+(?::\d{2})?(?:[.,]\d+)?(?:am|pm)?$""", RegexOption.IGNORE_CASE)
    private val WORD_TOKEN_REGEX = Regex("""[\p{L}\p{M}\p{N}_'-]+(?::\d{2})?""")

    private val EMAIL_GREETING_WITH_COMMA = Regex(
        """^(Hi|Hello|Hey|Dear|Good\s+morning|Good\s+afternoon|Good\s+evening)([ \t]+[^\n,.:;!?]{1,40})?,[ \t]+(.+)$""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val EMAIL_GREETING_NO_COMMA = Regex(
        """^(Hi|Hello|Hey|Dear)[ \t]+([A-Z][a-z]+|team|everyone|all|folks|there|sir|madam|ma'am)[ \t]+(?!and\b|or\b|is\b|was\b|are\b)([A-Za-z].+)$""",
        setOf(RegexOption.DOT_MATCHES_ALL)
    )

    private val EMAIL_GREETING_NO_COMMA_LOWER = Regex(
        """^(hi|hello|hey|dear)[ \t]+(team|everyone|all|folks|there|sir|madam|ma'am)[ \t]+([A-Za-z].+)$""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val EMAIL_SIGNOFF_REGEX = Regex(
        """(?:^|[.!?,][ \t]*|\n+)[ \t]*(Best\s+regards|Warm\s+regards|Kind\s+regards|Thank\s+you|Thanks|Best|Regards|Cheers|Sincerely|Yours\s+truly|Yours\s+sincerely|Talk\s+soon|Take\s+care)(?:(,[ \t]*([^\n]{1,40})?)|([ \t]*$))""",
        RegexOption.IGNORE_CASE
    )

    private val SCRATCH_THAT_REGEX = Regex(
        """(?:,[ \t]*|[ \t]+)?\bscratch\s+that\b[.,!]?""",
        RegexOption.IGNORE_CASE
    )

    private val INLINE_CORRECTION_REGEX = Regex(
        """(?:,[ \t]*|[ \t]+)(no,?[ \t]+wait|wait,?[ \t]+no|actually,?[ \t]+no|sorry,?[ \t]+i\s+mean|i\s+mean|actually)(?:,[ \t]*|[ \t]+)""",
        RegexOption.IGNORE_CASE
    )

    private val HESITATION_FILLER_REGEX = Regex(
        """(?<![\p{L}\p{M}\p{N}_])(um+|uh+|erm+|hmm+|ah+|er)(?![\p{L}\p{M}\p{N}_])""",
        RegexOption.IGNORE_CASE
    )

    private val STUTTER_REGEX = Regex(
        """(?<![\p{L}\p{M}\p{N}_])([A-Za-z]+)([ \t]+\1)+(?![\p{L}\p{M}\p{N}_])""",
        RegexOption.IGNORE_CASE
    )

    private val YOU_KNOW_BLOCKED_PREV = setOf(
        "do", "don't", "dont", "did", "didn't", "didnt", "if", "as", "that", "what",
        "all", "let", "will", "would", "should", "could", "can", "must", "may", "might",
        "how", "when", "where", "why", "before", "once", "unless", "until"
    )

    private val YOU_KNOW_BLOCKED_NEXT = setOf(
        "what", "that", "how", "why", "where", "when", "who", "if", "whether", "about",
        "this", "these", "those", "the", "a", "an", "my", "your", "his", "her", "our",
        "their", "him", "me", "us", "them", "it", "someone", "anyone", "everyone",
        "anything", "nothing", "something"
    )

    private val COMMA_YOU_KNOW_REGEX = Regex(
        """,[ \t]*you\s+know[ \t]*,""",
        RegexOption.IGNORE_CASE
    )

    private val YOU_KNOW_REGEX = Regex(
        """(?<![\p{L}\p{M}\p{N}_])you\s+know(?![\p{L}\p{M}\p{N}_])""",
        RegexOption.IGNORE_CASE
    )

    private val COMMA_HEDGE_REGEX = Regex(
        """,[ \t]*(sort\s+of|kind\s+of)[ \t]*,""",
        RegexOption.IGNORE_CASE
    )

    private val ADJACENT_HEDGE_FILLER_REGEX = Regex(
        """(?<![\p{L}\p{M}\p{N}_])(sort\s+of|kind\s+of)[ \t]+(?=um+|uh+|erm+|hmm+|ah+|er\b)""",
        RegexOption.IGNORE_CASE
    )

    private val LEADING_I_MEAN_REGEX = Regex(
        """(?:^|(?<=[.!?\n][ \t]*))i\s+mean,[ \t]*""",
        RegexOption.IGNORE_CASE
    )

    private val COMMA_I_MEAN_REGEX = Regex(
        """,[ \t]*i\s+mean,[ \t]*""",
        RegexOption.IGNORE_CASE
    )

    private val LEADING_BASICALLY_REGEX = Regex(
        """(?:^|(?<=[.!?\n][ \t]*))basically,[ \t]*""",
        RegexOption.IGNORE_CASE
    )

    private val COMMA_BASICALLY_REGEX = Regex(
        """,[ \t]*basically,[ \t]*""",
        RegexOption.IGNORE_CASE
    )

    private val HINGLISH_ARRE_START_REGEX = Regex(
        """(?:^|(?<=[.!?\n][ \t]*))(?:arre|arey|are)\s+yaar(?:,[ \t]*|[ \t]+)""",
        RegexOption.IGNORE_CASE
    )

    private val HINGLISH_ARRE_COMMA_REGEX = Regex(
        """,[ \t]*(?:arre|arey|are)\s+yaar[ \t]*(?=,|[.!?]|$)""",
        RegexOption.IGNORE_CASE
    )

    private val HINGLISH_MATLAB_START_REGEX = Regex(
        """(?:^|(?<=[.!?\n][ \t]*))matlab,[ \t]*""",
        RegexOption.IGNORE_CASE
    )

    private val HINGLISH_MATLAB_COMMA_REGEX = Regex(
        """,[ \t]*matlab[ \t]*,""",
        RegexOption.IGNORE_CASE
    )

    private val SPOKEN_CODE_CASE_REGEX = Regex(
        """(?<![\p{L}\p{M}\p{N}_])(camel|snake|kebab|constant)\s+case\s+([^\n,.;:!?()\[\]{}=\u0001-\u000F]+)""",
        RegexOption.IGNORE_CASE
    )

    fun process(
        rawText: String,
        settings: AppSettings,
        tone: ToneMode = settings.activeTone,
        dictionary: List<DictionaryEntry> = emptyList(),
        snippets: List<VoiceSnippet> = emptyList()
    ): CleanupOutput {
        if (rawText.isBlank()) {
            return CleanupOutput("", 0, 0, 0, 0)
        }

        var text = rawText.replace("\r\n", "\n").replace("\r", "\n").trim()
        var fillersRemoved = 0
        var correctionsApplied = 0
        val snippetsExpanded: Int
        val dictionaryHits: Int

        // Step 1: Voice snippets (single-pass longest trigger first)
        val snippetResult = expandSnippets(text, snippets)
        text = snippetResult.first
        snippetsExpanded = snippetResult.second

        // Step 2: Spoken punctuation & formatting
        if (settings.spokenPunctuation) {
            text = applySpokenPunctuation(text, tone)
        }

        // Step 3: Self-corrections
        if (settings.resolveSelfCorrections) {
            val correctionResult = resolveSelfCorrections(text)
            text = correctionResult.first
            correctionsApplied = correctionResult.second
        }

        // Step 4: Filler word removal
        if (settings.removeFillers) {
            val fillerResult = removeFillers(text, settings.removeHinglishFillers)
            text = fillerResult.first
            fillersRemoved = fillerResult.second
        }

        // Step 5: Custom dictionary replacements (protected with placeholders)
        val dictResult = applyDictionary(text, dictionary)
        text = dictResult.first
        dictionaryHits = dictResult.second

        // Step 6: Tone formatting (restores dictionary placeholders after casing/contraction rules)
        text = applyToneFormatting(text, tone, settings.autoCapitalize, dictResult.third)

        // Step 7: Final whitespace, quotes, code symbols, and punctuation normalization
        text = normalizeFinal(text, tone)

        return CleanupOutput(
            text = text,
            fillersRemoved = fillersRemoved,
            correctionsApplied = correctionsApplied,
            snippetsExpanded = snippetsExpanded,
            dictionaryHits = dictionaryHits
        )
    }

    fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        return text.trim()
            .split(Regex("\\s+"))
            .count { token -> token.any { it.isLetterOrDigit() } }
    }

    fun buildPromptGlossary(dictionary: List<DictionaryEntry>): String {
        val terms = dictionary
            .asSequence()
            .filter { it.enabled && it.spoken.isNotBlank() && it.preferred.isNotBlank() }
            .map { it.preferred.trim() }
            .distinct()
            .toList()
        return terms.joinToString(", ")
    }

    private fun expandSnippets(
        input: String,
        snippets: List<VoiceSnippet>
    ): Pair<String, Int> {
        val enabled = snippets
            .filter { it.enabled && it.trigger.isNotBlank() }
            .sortedByDescending { it.trigger.trim().length }
        if (enabled.isEmpty()) return input to 0

        val pattern = enabled.joinToString("|") { Regex.escape(it.trigger.trim()) }
        val regex = Regex(
            """(?<![\p{L}\p{M}\p{N}_])(?:$pattern)(?![\p{L}\p{M}\p{N}_])""",
            RegexOption.IGNORE_CASE
        )
        val map = LinkedHashMap<String, String>()
        for (entry in enabled) {
            val key = entry.trigger.trim().lowercase()
            if (!map.containsKey(key)) {
                map[key] = entry.expansion
            }
        }

        var count = 0
        val replaced = regex.replace(input) { match ->
            val replacement = map[match.value.lowercase()]
            if (replacement != null) {
                count++
                replacement
            } else {
                match.value
            }
        }
        return replaced to count
    }

    private fun applySpokenPunctuation(input: String, tone: ToneMode): String {
        var text = input

        // Structural commands first so "period new paragraph" leaves "period" right before \n
        text = replacePhrase(text, "new paragraph", "\n\n")
        text = replacePhrase(text, "new line", "\n")
        text = replacePhrase(text, "bullet point", "\n- ")

        // Multi-word punctuation
        text = replacePhrase(text, "question mark", "? ")
        text = replacePhrase(text, "exclamation mark", "! ")
        text = replacePhrase(text, "exclamation point", "! ")
        text = replacePhrase(text, "full stop", ". ")
        text = replacePhrase(text, "semi colon", "; ")
        text = replacePhrase(text, "open quote", " $OPEN_QUOTE_SENTINEL")
        text = replacePhrase(text, "close quote", "$CLOSE_QUOTE_SENTINEL ")
        text = replacePhrase(text, "em dash", " — ")

        // Single-word unambiguous punctuation
        text = replacePhrase(text, "semicolon", "; ")
        text = replacePhrase(text, "comma", ", ")
        text = replacePhrase(text, "ellipsis", "...")

        // Guarded "colon"
        val colonRegex = Regex("""(?<![\p{L}\p{M}\p{N}_])colon(?![\p{L}\p{M}\p{N}_])""", RegexOption.IGNORE_CASE)
        text = colonRegex.replace(text) { match ->
            val next = nextWord(text, match.range.last + 1)?.lowercase()
            if (next != null && next in NON_COLON_FOLLOWING_WORDS) match.value else ": "
        }

        // Guarded "dash"
        val dashRegex = Regex("""(?<![\p{L}\p{M}\p{N}_])dash(?![\p{L}\p{M}\p{N}_])""", RegexOption.IGNORE_CASE)
        text = dashRegex.replace(text) { match ->
            val prev = prevWord(text, match.range.first)?.lowercase()
            val next = nextWord(text, match.range.last + 1)?.lowercase()
            if (prev in NON_DASH_PRECEDING_WORDS || next in NON_DASH_FOLLOWING_WORDS) {
                match.value
            } else {
                " — "
            }
        }

        // Guarded "period"
        val periodRegex = Regex("""(?<![\p{L}\p{M}\p{N}_])period(?![\p{L}\p{M}\p{N}_])""", RegexOption.IGNORE_CASE)
        text = periodRegex.replace(text) { match ->
            val beforeSlice = text.substring(0, match.range.first)
            val afterSlice = text.substring(match.range.last + 1)
            val beforeTrimmed = beforeSlice.trimEnd(' ', '\t')
            val afterTrimmed = afterSlice.trimStart(' ', '\t')

            if (beforeTrimmed.isEmpty()) return@replace match.value

            val precededByPunct = beforeTrimmed.last() in ",.;:!?-—"
            val prev = prevWord(text, match.range.first)?.lowercase()
            val next = nextWord(text, match.range.last + 1)?.lowercase()
            val atEndOrNewline = afterTrimmed.isEmpty() || afterTrimmed.startsWith('\n')

            val isModifier = !precededByPunct && (
                prev == null ||
                    prev in NON_PERIOD_PRECEDING_MODIFIERS ||
                    prev.endsWith("-day") || prev.endsWith("-week") ||
                    prev.endsWith("-month") || prev.endsWith("-year") ||
                    prev.endsWith("-hour") || prev.endsWith("-minute") ||
                    prev.all { it.isDigit() }
                )

            val isContinuation = next != null && next in NON_PERIOD_FOLLOWING_WORDS

            if (precededByPunct || (!isModifier && !isContinuation && (atEndOrNewline || next != null))) {
                ". "
            } else {
                match.value
            }
        }

        // Code-mode spoken tokens
        if (tone == ToneMode.CODE) {
            text = replacePhrase(text, "arrow function", " => ")
            text = replacePhrase(text, "equals equals equals", " === ")
            text = replacePhrase(text, "equals equals", " === ")
            text = replacePhrase(text, "open parenthesis", CODE_LPAREN)
            text = replacePhrase(text, "open paren", CODE_LPAREN)
            text = replacePhrase(text, "close parenthesis", CODE_RPAREN)
            text = replacePhrase(text, "close paren", CODE_RPAREN)
            text = replacePhrase(text, "open bracket", CODE_LBRACKET)
            text = replacePhrase(text, "close bracket", CODE_RBRACKET)
            text = replacePhrase(text, "open curly brace", CODE_LBRACE)
            text = replacePhrase(text, "open brace", CODE_LBRACE)
            text = replacePhrase(text, "close curly brace", CODE_RBRACE)
            text = replacePhrase(text, "close brace", CODE_RBRACE)

            text = applyCodeCasingCommands(text)
        }

        return text
    }

    private fun applyCodeCasingCommands(input: String): String {
        return SPOKEN_CODE_CASE_REGEX.replace(input) { match ->
            val mode = match.groupValues[1].lowercase()
            val tail = match.groupValues[2]
            val rawTokens = Regex("""[\p{L}\p{N}]+""").findAll(tail).toList()
            if (rawTokens.isEmpty()) return@replace match.value

            val consumed = mutableListOf<MatchResult>()
            for (tok in rawTokens) {
                val lower = tok.value.lowercase()
                if (consumed.isNotEmpty() && lower in CODE_CASE_STOP_WORDS) {
                    break
                }
                if (consumed.isEmpty() && lower in CODE_CASE_STOP_WORDS) {
                    return@replace match.value
                }
                consumed.add(tok)
                if (consumed.size >= 5) break
            }

            if (consumed.isEmpty()) return@replace match.value
            val words = consumed.map { it.value }
            val formatted = when (mode) {
                "camel" -> words.first().lowercase() + words.drop(1).joinToString("") { w ->
                    w.lowercase().replaceFirstChar { capitalizeAscii(it) }
                }
                "snake" -> words.joinToString("_") { it.lowercase() }
                "kebab" -> words.joinToString("-") { it.lowercase() }
                "constant" -> words.joinToString("_") { it.uppercase() }
                else -> return@replace match.value
            }

            val lastEnd = consumed.last().range.last + 1
            val remainder = tail.substring(lastEnd)
            formatted + remainder
        }
    }

    private fun replacePhrase(text: String, phrase: String, replacement: String): String {
        val pattern = Regex(
            """(?<![\p{L}\p{M}\p{N}_])${Regex.escape(phrase)}(?![\p{L}\p{M}\p{N}_])""",
            RegexOption.IGNORE_CASE
        )
        return pattern.replace(text) { replacement }
    }

    private fun resolveSelfCorrections(input: String): Pair<String, Int> {
        var text = input
        var corrections = 0

        // Pass 1: "scratch that"
        var guard = 0
        while (guard++ < 40) {
            val match = SCRATCH_THAT_REGEX.find(text) ?: break
            val before = text.substring(0, match.range.first)
            val after = text.substring(match.range.last + 1)
            val trimmedAfter = after.trimStart(' ', '\t')
            val afterClauseEmpty = trimmedAfter.isEmpty() ||
                trimmedAfter.startsWith('\n') ||
                trimmedAfter.first() in ".!?"

            if (afterClauseEmpty) {
                val cutIdx = findPrecedingSentenceCutIndex(before)
                val keptBefore = before.substring(0, cutIdx).trimEnd(' ', '\t')
                val rest = if (trimmedAfter.startsWith('\n')) trimmedAfter else trimmedAfter.trimStart('.', '!', '?', ' ', '\t')
                text = joinClean(keptBefore, rest)
                corrections++
            } else {
                val beforeTrimmed = before.trimEnd(' ', '\t')
                val cutIdx = if (beforeTrimmed.isNotEmpty() && beforeTrimmed.last() in ".!?") {
                    findPrecedingSentenceCutIndex(before)
                } else {
                    findInlineReplacementCutIndex(before, trimmedAfter)
                }
                if (cutIdx < 0) {
                    // Safely drop just the trigger if we can't confidently cut preceding content
                    text = joinClean(before.trimEnd(' ', '\t'), trimmedAfter)
                } else {
                    val keptBefore = before.substring(0, cutIdx).trimEnd(' ', '\t')
                    text = joinClean(keptBefore, trimmedAfter)
                    corrections++
                }
            }
        }

        // Pass 2: inline correction markers ("no wait", "wait no", "actually no", "I mean", category-matched "actually")
        var searchFrom = 0
        guard = 0
        while (guard++ < 40 && searchFrom < text.length) {
            val match = INLINE_CORRECTION_REGEX.find(text, searchFrom) ?: break
            val marker = match.groupValues[1].lowercase().replace(Regex("""[,\s]+"""), " ")
            val before = text.substring(0, match.range.first)
            val after = text.substring(match.range.last + 1)

            val beforeTrimmed = before.trimEnd(' ', '\t')
            val afterTrimmed = after.trimStart(' ', '\t')

            if (beforeTrimmed.isEmpty() || afterTrimmed.isEmpty() ||
                beforeTrimmed.last() in ".!?\n" || afterTrimmed.first() in ".!?\n"
            ) {
                searchFrom = match.range.last + 1
                continue
            }

            // Guard literal "no wait for/until/here..."
            if (marker.contains("wait")) {
                val firstAfter = nextWord(afterTrimmed, 0)?.lowercase()
                if (firstAfter in setOf("for", "until", "till", "here", "there", "inside", "outside", "by")) {
                    searchFrom = match.range.last + 1
                    continue
                }
            }

            val shouldApply = when (marker) {
                "no wait", "wait no", "actually no" -> true
                "actually" -> isSameCorrectionCategory(beforeTrimmed, afterTrimmed)
                "i mean", "sorry i mean" -> shouldApplyIMeanCorrection(beforeTrimmed, afterTrimmed, marker == "sorry i mean")
                else -> false
            }

            if (!shouldApply) {
                searchFrom = match.range.last + 1
                continue
            }

            val cutIdx = findInlineReplacementCutIndex(before, afterTrimmed)
            if (cutIdx < 0) {
                searchFrom = match.range.last + 1
                continue
            }

            val keptBefore = before.substring(0, cutIdx).trimEnd(' ', '\t')
            text = joinClean(keptBefore, afterTrimmed)
            corrections++
            searchFrom = keptBefore.length
        }

        return text to corrections
    }

    private fun shouldApplyIMeanCorrection(
        before: String,
        after: String,
        hasSorry: Boolean
    ): Boolean {
        val prevTok = prevWord(before, before.length)?.lowercase() ?: return false
        if (prevTok in I_MEAN_BLOCKED_PREV) return false

        if (isSameCorrectionCategory(before, after)) return true
        if (hasSorry) return true

        val afterClauseWords = extractClauseWords(after)
        if (afterClauseWords.isEmpty()) return false
        val firstAfterLower = afterClauseWords.first().lowercase()
        if (firstAfterLower in I_MEAN_BLOCKED_NEXT) return false

        // Allow short direct replacements (1-2 words before boundary) or matching prefix restart
        if (afterClauseWords.size <= 2) return true
        val beforeWords = WORD_TOKEN_REGEX.findAll(before).map { it.value.lowercase() }.toList().takeLast(6)
        return firstAfterLower in beforeWords
    }

    private fun isSameCorrectionCategory(before: String, after: String): Boolean {
        val prevMatch = findLastWordToken(before) ?: return false
        val nextMatch = WORD_TOKEN_REGEX.find(after) ?: return false
        val prevRaw = prevMatch.value
        val nextRaw = nextMatch.value
        val prevLower = prevRaw.lowercase()
        val nextLower = nextRaw.lowercase()

        // Both day words
        if (prevLower in DAY_WORDS && nextLower in DAY_WORDS) return true
        // Both month words
        if (prevLower in MONTH_WORDS && nextLower in MONTH_WORDS) return true
        // Both numbers / times
        if (isNumberOrTime(prevRaw) && isNumberOrTime(nextRaw)) return true
        // Both mid-sentence capitalized proper names (avoid matching sentence start)
        if (prevRaw.first().isUpperCase() && nextRaw.first().isUpperCase() &&
            prevLower !in setOf("i", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday") &&
            prevMatch.range.first > 0
        ) {
            val precedingChars = before.substring(0, prevMatch.range.first).trimEnd(' ', '\t')
            if (precedingChars.isNotEmpty() && precedingChars.last() !in ".!?\n") {
                return true
            }
        }
        return false
    }

    private fun isNumberOrTime(token: String): Boolean {
        return token.lowercase() in NUMBER_WORDS || DIGIT_OR_TIME_REGEX.matches(token)
    }

    private fun findPrecedingSentenceCutIndex(before: String): Int {
        val trimmed = before.trimEnd(' ', '\t')
        if (trimmed.isEmpty()) return 0

        var end = trimmed.length
        // If directly preceded by sentence/clause end punctuation, step back past it to remove the preceding sentence
        if (trimmed[end - 1] in ".!?,;") {
            end--
            while (end > 0 && trimmed[end - 1] in " \t") {
                end--
            }
        }

        var idx = end - 1
        while (idx >= 0) {
            val ch = trimmed[idx]
            if (ch == '\n' || ch == '.' || ch == '!' || ch == '?') {
                return idx + 1
            }
            idx--
        }
        return 0
    }

    private fun findInlineReplacementCutIndex(before: String, after: String): Int {
        val beforeTokens = WORD_TOKEN_REGEX.findAll(before).toList()
        if (beforeTokens.isEmpty()) return -1

        val afterClauseWords = extractClauseWords(after)
        if (afterClauseWords.isEmpty()) return -1

        // 1. Category-matched trailing token (handles "meet at 3 pm no wait 4 pm tomorrow")
        val lastBefore = beforeTokens.last()
        val firstAfter = afterClauseWords.first()
        if (isTimeUnit(lastBefore.value) && beforeTokens.size >= 2 &&
            isNumberOrTime(beforeTokens[beforeTokens.size - 2].value) &&
            isNumberOrTime(firstAfter)
        ) {
            return beforeTokens[beforeTokens.size - 2].range.first
        }
        if (isSameCorrectionCategory(before, after)) {
            return lastBefore.range.first
        }

        // 2. Repeated prefix restart within last 6 words of same sentence ("meet at 5 no wait meet at 6")
        val sentenceStart = findCurrentSentenceStart(before)
        val sentenceTokens = beforeTokens.filter { it.range.first >= sentenceStart }
        val tailTokens = sentenceTokens.takeLast(8)
        val firstAfterLower = firstAfter.lowercase()
        val matchedIndex = tailTokens.indexOfLast { it.value.lowercase() == firstAfterLower }
        if (matchedIndex >= 0) {
            return tailTokens[matchedIndex].range.first
        }

        // 3. Short replacement (1-2 words)
        if (afterClauseWords.size == 1) {
            return lastBefore.range.first
        }
        if (afterClauseWords.size == 2) {
            if (sentenceTokens.size >= 2) {
                val secondLastLower = sentenceTokens[sentenceTokens.size - 2].value.lowercase()
                if (secondLastLower in KEEP_BEFORE_TWO_WORD_REPLACE) {
                    return lastBefore.range.first
                }
                return sentenceTokens[sentenceTokens.size - 2].range.first
            }
            return lastBefore.range.first
        }

        // 4. Multi-word replacement: only drop short clause (<= 8 words) back to clause boundary
        val clauseStart = findCurrentClauseStart(before)
        val clauseTokens = beforeTokens.filter { it.range.first >= clauseStart }
        if (clauseTokens.size in 1..8) {
            return clauseTokens.first().range.first
        }

        return -1
    }

    private fun isTimeUnit(token: String): Boolean {
        val lower = token.lowercase()
        return lower == "am" || lower == "pm" || lower == "a.m" || lower == "p.m" ||
            lower == "o'clock" || lower == "oclock"
    }

    private fun extractClauseWords(text: String): List<String> {
        val stopIdx = text.indexOfFirst { it in ",.;:!?\n" }
        val slice = if (stopIdx >= 0) text.substring(0, stopIdx) else text
        val result = mutableListOf<String>()
        for (match in WORD_TOKEN_REGEX.findAll(slice)) {
            val w = match.value
            if (result.isNotEmpty() && w.lowercase() in CORRECTION_CLAUSE_BREAK_WORDS) {
                break
            }
            result.add(w)
            if (result.size >= 8) break
        }
        return result
    }

    private fun findCurrentSentenceStart(before: String): Int {
        for (i in before.length - 1 downTo 0) {
            if (before[i] in ".!?\n") return i + 1
        }
        return 0
    }

    private fun findCurrentClauseStart(before: String): Int {
        for (i in before.length - 1 downTo 0) {
            if (before[i] in ".!?\n,;") return i + 1
        }
        return 0
    }

    private fun removeFillers(
        input: String,
        removeHinglishFillers: Boolean
    ): Pair<String, Int> {
        var text = input
        var removed = 0

        // Multi-word safe fillers adjacent to hesitation fillers or wrapped in commas
        text = ADJACENT_HEDGE_FILLER_REGEX.replace(text) {
            removed++
            ""
        }
        text = COMMA_HEDGE_REGEX.replace(text) {
            removed++
            " "
        }

        // Safe "you know" filler (guarded against literal usage like "do you know the...")
        text = COMMA_YOU_KNOW_REGEX.replace(text) { match ->
            val prev = prevWord(text, match.range.first)?.lowercase()
            val next = nextWord(text, match.range.last + 1)?.lowercase()
            if (prev in YOU_KNOW_BLOCKED_PREV || next in YOU_KNOW_BLOCKED_NEXT) {
                match.value
            } else {
                removed++
                " "
            }
        }
        text = YOU_KNOW_REGEX.replace(text) { match ->
            val prev = prevWord(text, match.range.first)?.lowercase()
            val next = nextWord(text, match.range.last + 1)?.lowercase()
            if (prev in YOU_KNOW_BLOCKED_PREV || next in YOU_KNOW_BLOCKED_NEXT) {
                match.value
            } else {
                removed++
                " "
            }
        }

        // Leading / comma-bounded "I mean," and "basically,"
        text = LEADING_I_MEAN_REGEX.replace(text) {
            removed++
            ""
        }
        text = COMMA_I_MEAN_REGEX.replace(text) {
            removed++
            ","
        }
        text = LEADING_BASICALLY_REGEX.replace(text) {
            removed++
            ""
        }
        text = COMMA_BASICALLY_REGEX.replace(text) {
            removed++
            ","
        }

        // Hinglish conversational pause fillers (standalone / comma-bounded / sentence-start only)
        if (removeHinglishFillers) {
            text = HINGLISH_ARRE_START_REGEX.replace(text) {
                removed++
                ""
            }
            text = HINGLISH_ARRE_COMMA_REGEX.replace(text) {
                removed++
                ""
            }
            text = HINGLISH_MATLAB_START_REGEX.replace(text) {
                removed++
                ""
            }
            text = HINGLISH_MATLAB_COMMA_REGEX.replace(text) {
                removed++
                " "
            }
        }

        // Hesitation fillers ("um", "uh", "uhh", "umm", "er", "erm", "hmm", "ah", "ahh")
        text = HESITATION_FILLER_REGEX.replace(text) { match ->
            // Preserve uppercase acronym "ER" (Emergency Room)
            if (match.value == "ER") {
                match.value
            } else {
                removed++
                " "
            }
        }

        // Clean collapsed comma runs left by filler removal before stutter pass so "I, um, I want" collapses
        text = text.replace(Regex("""[ \t]+"""), " ")
        text = text.replace(Regex("""(,[ \t]*){2,}"""), ", ")
        text = text.replace(Regex("""^[ \t]*,[ \t]*"""), "")
        text = text.replace(Regex("""([.!?\n])[ \t]*,[ \t]*"""), "$1 ")

        // Immediate duplicate word stutters ("I I want", "the the", "we we", "is is")
        text = STUTTER_REGEX.replace(text) { match ->
            val firstWord = match.groupValues[1]
            val lower = firstWord.lowercase()
            val isAllCapsAcronym = firstWord.length > 1 && firstWord.all { it.isUpperCase() }
            if (lower in NON_STUTTER_WORDS || isAllCapsAcronym) {
                match.value
            } else {
                val count = match.value.split(Regex("[ \t]+")).size
                removed += (count - 1).coerceAtLeast(1)
                firstWord
            }
        }

        return text to removed
    }

    private fun applyDictionary(
        input: String,
        dictionary: List<DictionaryEntry>
    ): Triple<String, Int, Map<String, String>> {
        val enabled = dictionary
            .filter { it.enabled && it.spoken.isNotBlank() }
            .sortedByDescending { it.spoken.trim().length }
        if (enabled.isEmpty()) return Triple(input, 0, emptyMap())

        var text = input
        var hits = 0
        val placeholders = LinkedHashMap<String, String>()
        var placeholderIndex = 0

        for (entry in enabled) {
            val spoken = entry.spoken.trim()
            val isAscii = spoken.all { it.code < 128 }
            val startBoundary = if (spoken.first().isLetterOrDigit() || spoken.first() == '_') {
                """(?<![\p{L}\p{M}\p{N}_])"""
            } else ""
            val endBoundary = if (spoken.last().isLetterOrDigit() || spoken.last() == '_') {
                """(?![\p{L}\p{M}\p{N}_])"""
            } else ""

            val regex = if (isAscii) {
                Regex(startBoundary + Regex.escape(spoken) + endBoundary, RegexOption.IGNORE_CASE)
            } else {
                Regex(startBoundary + Regex.escape(spoken) + endBoundary)
            }

            text = regex.replace(text) { match ->
                if (match.value != entry.preferred) {
                    hits++
                }
                val token = "$DICT_PLACEHOLDER_START${placeholderIndex++}$DICT_PLACEHOLDER_END"
                placeholders[token] = entry.preferred
                token
            }
        }

        return Triple(text, hits, placeholders)
    }

    private fun restorePlaceholders(text: String, placeholders: Map<String, String>): String {
        if (placeholders.isEmpty()) return text
        var result = text
        for ((token, value) in placeholders) {
            result = result.replace(token, value)
        }
        return result
    }

    private fun applyToneFormatting(
        input: String,
        tone: ToneMode,
        autoCapitalize: Boolean,
        placeholders: Map<String, String>
    ): String {
        var text = normalizeSpacingLight(input)
        if (text.isBlank()) return ""

        return when (tone) {
            ToneMode.NATURAL -> {
                text = restorePlaceholders(capitalizeProse(text, autoCapitalize), placeholders)
                if (countWords(text) >= 3) {
                    text = ensureTerminalPunctuation(text)
                }
                text
            }
            ToneMode.CHAT -> {
                text = restorePlaceholders(capitalizeProse(text, autoCapitalize), placeholders)
                val isSingleSentence = !text.contains('\n') &&
                    text.count { it == '.' || it == '?' || it == '!' } == 0
                if (!isSingleSentence || countWords(text) > 7) {
                    text = ensureTerminalPunctuation(text)
                }
                text
            }
            ToneMode.EMAIL -> formatEmail(text, autoCapitalize, placeholders)
            ToneMode.FORMAL -> {
                text = expandContractions(text)
                text = restorePlaceholders(capitalizeProse(text, autoCapitalize), placeholders)
                ensureTerminalPunctuation(text)
            }
            ToneMode.NOTES -> formatNotes(text, autoCapitalize, placeholders)
            ToneMode.CODE -> {
                // Leave casing of camelCase, snake_case, kebab-case, CONSTANT_CASE and terminal symbols untouched
                restorePlaceholders(text, placeholders)
            }
        }
    }

    private fun formatEmail(
        input: String,
        autoCapitalize: Boolean,
        placeholders: Map<String, String>
    ): String {
        val text = input.trim()
        var greetingLine: String? = null
        var body = text
        var signOffBlock: String? = null

        val gComma = EMAIL_GREETING_WITH_COMMA.matchEntire(body)
        if (gComma != null) {
            val greet = gComma.groupValues[1].trim()
            val name = gComma.groupValues[2].trim()
            greetingLine = restorePlaceholders(
                (if (name.isNotEmpty()) "$greet $name," else "$greet,")
                    .replaceFirstChar { capitalizeAscii(it) },
                placeholders
            )
            body = gComma.groupValues[3].trim()
        } else {
            val gNoComma = EMAIL_GREETING_NO_COMMA.matchEntire(body)
                ?: EMAIL_GREETING_NO_COMMA_LOWER.matchEntire(body)
            if (gNoComma != null) {
                val greet = gNoComma.groupValues[1].trim()
                val name = gNoComma.groupValues[2].trim()
                greetingLine = restorePlaceholders(
                    "$greet $name,".replaceFirstChar { capitalizeAscii(it) },
                    placeholders
                )
                body = gNoComma.groupValues[3].trim()
            }
        }

        val signMatches = EMAIL_SIGNOFF_REGEX.findAll(body).toList()
        if (signMatches.isNotEmpty()) {
            val lastSign = signMatches.last()
            val tailAfter = body.substring(lastSign.range.last + 1).trim()
            if (tailAfter.isEmpty()) {
                val phrase = lastSign.groupValues[1].trim()
                    .replaceFirstChar { capitalizeAscii(it) }
                val namePart = lastSign.groupValues[3].trim()
                val signWords = namePart.split(Regex("\\s+")).filter { it.isNotBlank() }
                val looksLikeName = signWords.size <= 3 &&
                    namePart.none { it in ".!?" } &&
                    (signWords.isEmpty() || signWords.first().lowercase() !in setOf(
                        "for", "a", "again", "to", "so", "in", "very", "much", "everyone", "all"
                    ))
                if (looksLikeName) {
                    val beforeSign = body.substring(0, lastSign.range.first).trimEnd(' ', '\t', '\n', ',')
                    val leadingDelim = lastSign.value.trimStart().firstOrNull()
                    val punct = if (leadingDelim != null && leadingDelim in ".!?") leadingDelim.toString() else ""
                    body = (beforeSign + punct).trim()
                    signOffBlock = if (namePart.isNotEmpty()) {
                        val cleanName = if (autoCapitalize) {
                            namePart.split(Regex("\\s+")).joinToString(" ") { w ->
                                restorePlaceholders(
                                    w.replaceFirstChar { capitalizeAscii(it) },
                                    placeholders
                                )
                            }
                        } else {
                            restorePlaceholders(namePart, placeholders)
                        }
                        "$phrase,\n$cleanName"
                    } else {
                        "$phrase,"
                    }
                }
            }
        }

        val paragraphs = body
            .split(Regex("""\n{2,}"""))
            .map { p ->
                val trimmed = p.trim()
                if (trimmed.isEmpty()) {
                    ""
                } else {
                    val restored = restorePlaceholders(capitalizeProse(trimmed, autoCapitalize), placeholders)
                    ensureTerminalPunctuation(restored)
                }
            }
            .filter { it.isNotEmpty() }

        val parts = mutableListOf<String>()
        if (greetingLine != null) parts.add(greetingLine)
        parts.addAll(paragraphs)
        if (signOffBlock != null) parts.add(signOffBlock)

        return parts.joinToString("\n\n")
    }

    private fun expandContractions(input: String): String {
        var text = input
        for ((contraction, expansion) in FORMAL_CONTRACTIONS) {
            val patternStr = contraction.replace("'", "['’]")
            val regex = Regex("""(?<![\p{L}\p{M}\p{N}_])$patternStr(?![\p{L}\p{M}\p{N}_])""", RegexOption.IGNORE_CASE)
            text = regex.replace(text) { match ->
                val first = match.value.first()
                if (first.isUpperCase() || expansion.startsWith("I ")) {
                    expansion.replaceFirstChar { capitalizeAscii(it) }
                } else {
                    expansion
                }
            }
        }
        return text
    }

    private fun formatNotes(
        input: String,
        autoCapitalize: Boolean,
        placeholders: Map<String, String>
    ): String {
        val outputLines = mutableListOf<String>()
        val rawLines = input.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

        for (line in rawLines) {
            // Case 1: Inline "- item - item" bullets
            val inlineBulletParts = line.split(Regex("""(?:^|[ \t]+)-[ \t]+"""))
                .map { it.trim().trimEnd(',', ';') }
                .filter { it.isNotEmpty() }
            if (line.startsWith("- ") || inlineBulletParts.size >= 2) {
                for (part in inlineBulletParts) {
                    outputLines.add("- ${restorePlaceholders(capitalizeProse(part, autoCapitalize), placeholders)}")
                }
                continue
            }

            // Case 2: Multiple explicit cue markers ("first", "second", "third", "next", "also", "finally")
            val cueRegex = Regex(
                """(?<![\p{L}\p{M}\p{N}_])(${NOTES_CUE_WORDS.joinToString("|")}),?[ \t]+""",
                RegexOption.IGNORE_CASE
            )
            val cues = cueRegex.findAll(line).filter { match ->
                val prevSlice = line.substring(0, match.range.first).trimEnd(' ', '\t')
                if (prevSlice.isEmpty() || prevSlice.last() in ".!?,;:") {
                    true
                } else {
                    val prevTok = prevWord(line, match.range.first)?.lowercase()
                    prevTok !in NOTES_BLOCKED_PREV
                }
            }.toList()

            if (cues.size >= 2) {
                val preamble = line.substring(0, cues.first().range.first).trim().trimEnd(',', ';')
                if (preamble.isNotEmpty() && countWords(restorePlaceholders(preamble, placeholders)) >= 2) {
                    outputLines.add(restorePlaceholders(capitalizeProse(preamble, autoCapitalize), placeholders))
                }
                for (i in cues.indices) {
                    val start = cues[i].range.last + 1
                    val end = if (i + 1 < cues.size) cues[i + 1].range.first else line.length
                    val item = line.substring(start, end)
                        .trim()
                        .trimEnd(',', ';', '.')
                    if (item.isNotEmpty()) {
                        outputLines.add("- ${restorePlaceholders(capitalizeProse(item, autoCapitalize), placeholders)}")
                    }
                }
                continue
            }

            outputLines.add(restorePlaceholders(capitalizeProse(line, autoCapitalize), placeholders))
        }

        val joined = outputLines.joinToString("\n")
        return if (outputLines.size == 1 && !joined.startsWith("- ") && countWords(joined) >= 3) {
            ensureTerminalPunctuation(joined)
        } else {
            joined
        }
    }

    private fun capitalizeProse(input: String, autoCapitalize: Boolean): String {
        var text = input
        // Always normalize standalone English pronoun "i" -> "I" when autoCapitalize is enabled
        if (autoCapitalize) {
            text = Regex("""(?<![\p{L}\p{M}\p{N}_])i(?=(?:['’](?:m|ll|ve|d))?(?![\p{L}\p{M}\p{N}_]))""")
                .replace(text) { "I" }

            val chars = text.toCharArray()
            var capNext = true
            for (i in chars.indices) {
                val ch = chars[i]
                if (capNext) {
                    if (ch in 'a'..'z') {
                        chars[i] = ch.uppercaseChar()
                        capNext = false
                    } else if (ch.isLetterOrDigit() || ch == DICT_PLACEHOLDER_START[0]) {
                        capNext = false
                    }
                }
                if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') {
                    capNext = true
                }
            }
            text = String(chars)
        }
        return text
    }

    private fun ensureTerminalPunctuation(input: String): String {
        val trimmed = input.trimEnd(' ', '\t')
        if (trimmed.isEmpty()) return ""
        var idx = trimmed.lastIndex
        while (idx >= 0 && (trimmed[idx] == CLOSE_QUOTE_SENTINEL[0] || trimmed[idx] == '"' || trimmed[idx] == ' ' || trimmed[idx] == '\t')) {
            idx--
        }
        val lastVisible = if (idx >= 0) trimmed[idx] else trimmed.last()
        if (lastVisible in ".?!:;…") return trimmed
        // Don't append period right after a bullet header ending with ':' or '-'
        if (trimmed.endsWith("-")) return trimmed
        return "$trimmed."
    }

    private fun normalizeSpacingLight(input: String): String {
        return input
            .replace(Regex("""[ \t]+"""), " ")
            .replace(Regex("""[ \t]*\n[ \t]*"""), "\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    private fun normalizeFinal(input: String, tone: ToneMode): String {
        var text = input

        // Restore quote sentinels cleanly
        text = text.replace(Regex("""[ \t]*$OPEN_QUOTE_SENTINEL[ \t]*""")) { match ->
            if (match.range.first == 0) "\"" else " \""
        }
        text = text.replace(Regex("""[ \t]*$CLOSE_QUOTE_SENTINEL[ \t]*""")) { "\"" }

        // Restore code symbol sentinels cleanly when in CODE mode
        if (tone == ToneMode.CODE) {
            text = text.replace(Regex("""[ \t]*$CODE_LPAREN[ \t]*""")) { match ->
                val prevChar = if (match.range.first > 0) text[match.range.first - 1] else '\u0000'
                if (prevChar.isLetterOrDigit() || prevChar == '_' || prevChar == ')' || prevChar == ']' ||
                    prevChar == CODE_RPAREN[0] || prevChar == CODE_RBRACKET[0]
                ) {
                    val prevTok = prevWord(text, match.range.first)?.lowercase()
                    if (prevTok in setOf("if", "for", "while", "equals", "return", "and", "or", "is", "to")) " (" else "("
                } else if (match.range.first == 0 || prevChar == '\n' || prevChar == '(' || prevChar == '[' ||
                    prevChar == CODE_LPAREN[0] || prevChar == CODE_LBRACKET[0]
                ) {
                    "("
                } else {
                    " ("
                }
            }
            text = text.replace(Regex("""[ \t]*$CODE_RPAREN"""), ")")
            text = text.replace(Regex("""[ \t]*$CODE_LBRACKET[ \t]*"""), "[")
            text = text.replace(Regex("""[ \t]*$CODE_RBRACKET"""), "]")
            text = text.replace(Regex("""[ \t]*$CODE_LBRACE[ \t]*""")) { match ->
                if (match.range.first == 0 || text[match.range.first - 1] == '\n') "{" else " {"
            }
            text = text.replace(Regex("""[ \t]*$CODE_RBRACE"""), "}")
            // Collapse empty code pair interiors
            text = text.replace(Regex("""\(\s+\)"""), "()")
            text = text.replace(Regex("""\[\s+\]"""), "[]")
            text = text.replace(Regex("""\{\s+\}"""), "{}")
            // Ensure space after closing quote/paren only when followed by word char
            text = text.replace(Regex("""\)(?==>|\{)"""), ") ")
        }

        // Collapse duplicate horizontal whitespace while preserving newlines
        text = text.replace(Regex("""[ \t]+"""), " ")
        text = text.replace(Regex("""[ \t]*\n[ \t]*"""), "\n")
        text = text.replace(Regex("""\n{3,}"""), "\n\n")

        // Remove spaces before punctuation
        text = text.replace(Regex("""[ \t]+([,.?!:;])"""), "$1")

        // Resolve duplicate punctuation artifacts while preserving ellipsis (...)
        text = text.replace(Regex("""([!?])\."""), "$1")
        text = text.replace(Regex("""([!?])\s*,"""), "$1")
        text = text.replace(Regex("""\.([,])"""), ".")
        text = text.replace(Regex("""(,)\."""), ".")
        text = text.replace(Regex(""",{2,}"""), ",")
        text = text.replace(Regex("""(?<!\.)\.{2}(?!\.)"""), ".")

        // Ensure single space after , ? ! ; when followed directly by a Unicode letter
        // (avoids touching domains like Next.js, decimals like 3.14, or times like 10:30)
        text = text.replace(Regex("""([,?!;])([\p{L}])"""), "$1 $2")

        // Ensure space after closing quote when followed by word char
        text = text.replace(Regex("""(?<=[^\s"(])"(?=[\p{L}\p{N}])"""), "\" ")

        // Strip stray leading comma/semicolon/period (preserve ellipsis and "- " bullets)
        text = text.replace(Regex("""^[ \t]*[,;][ \t]*"""), "")
        text = text.replace(Regex("""^[ \t]*\.(?!\.\.)[ \t]*"""), "")
        text = text.replace(Regex("""\n[ \t]*[,;][ \t]*"""), "\n")

        // Clean blank line punctuation edges
        text = text.replace(Regex("""[ \t]+"""), " ")
        text = text.replace(Regex("""[ \t]*\n[ \t]*"""), "\n")
        text = text.replace(Regex("""\n{3,}"""), "\n\n")

        return text.trim()
    }

    private fun joinClean(before: String, after: String): String {
        return when {
            before.isEmpty() -> after
            after.isEmpty() -> before
            after.first() in ",.;:!?\n" -> "$before$after"
            before.last() == '\n' -> "$before$after"
            else -> "$before $after"
        }
    }

    private fun prevWord(text: String, beforeIndex: Int): String? {
        if (beforeIndex <= 0) return null
        return findLastWordToken(text.substring(0, beforeIndex))?.value
    }

    private fun findLastWordToken(text: String): MatchResult? {
        return WORD_TOKEN_REGEX.findAll(text).lastOrNull()
    }

    private fun nextWord(text: String, fromIndex: Int): String? {
        if (fromIndex >= text.length) return null
        return WORD_TOKEN_REGEX.find(text, fromIndex)?.value
    }

    private fun capitalizeAscii(c: Char): Char {
        return if (c in 'a'..'z') c.uppercaseChar() else c
    }
}
