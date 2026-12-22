package com.vaniflow.app

import com.vaniflow.app.core.SmartTextProcessor
import com.vaniflow.app.data.AppSettings
import com.vaniflow.app.data.DictionaryEntry
import com.vaniflow.app.data.ToneMode
import com.vaniflow.app.data.VoiceSnippet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartTextProcessorTest {

    private val defaultSettings = AppSettings()

    @Test
    fun blankAndWhitespaceInputReturnsEmptyCleanupOutput() {
        val empty = SmartTextProcessor.process("", defaultSettings)
        assertEquals("", empty.text)
        assertEquals(0, empty.fillersRemoved)
        assertEquals(0, empty.correctionsApplied)
        assertEquals(0, empty.snippetsExpanded)
        assertEquals(0, empty.dictionaryHits)

        val spaces = SmartTextProcessor.process("   \n\t  ", defaultSettings)
        assertEquals("", spaces.text)
        assertEquals(0, spaces.fillersRemoved)
    }

    @Test
    fun countWordsHandlesPunctuationUnicodeAndCodeTokens() {
        assertEquals(0, SmartTextProcessor.countWords(""))
        assertEquals(0, SmartTextProcessor.countWords("   - ... ! ?  "))
        assertEquals(4, SmartTextProcessor.countWords("Hello, world! It's 2026."))
        assertEquals(3, SmartTextProcessor.countWords("नमस्ते दुनिया आज"))
        assertEquals(3, SmartTextProcessor.countWords("update user_id => userId"))
    }

    @Test
    fun buildPromptGlossaryReturnsEnabledPreferredTermsOnly() {
        val dict = listOf(
            DictionaryEntry("1", "vaniflow", "VaniFlow", enabled = true),
            DictionaryEntry("2", "nextjs", "Next.js", enabled = true),
            DictionaryEntry("3", "old", "DisabledTerm", enabled = false),
            DictionaryEntry("4", "vani", "VaniFlow", enabled = true)
        )
        val glossary = SmartTextProcessor.buildPromptGlossary(dict)
        assertEquals("VaniFlow, Next.js", glossary)
        assertFalse(glossary.contains("DisabledTerm"))
    }

    @Test
    fun voiceSnippetsExpandCaseInsensitivelyWithoutPartialWordMatches() {
        val snippets = listOf(
            VoiceSnippet("s1", "omw", "On my way!", enabled = true),
            VoiceSnippet("s2", "my intro", "Hi, I build voice apps.", enabled = true),
            VoiceSnippet("s3", "off", "Should not expand", enabled = false)
        )
        val out = SmartTextProcessor.process(
            rawText = "OMW fromwhere my intro off",
            settings = defaultSettings,
            snippets = snippets
        )
        assertTrue(out.text.contains("On my way!"))
        assertTrue(out.text.contains("fromwhere", ignoreCase = true))
        assertFalse(out.text.contains("frOn my way!here", ignoreCase = true))
        assertTrue(out.text.contains("Hi, I build voice apps."))
        assertFalse(out.text.contains("Should not expand"))
        assertEquals(2, out.snippetsExpanded)
    }

    @Test
    fun spokenPunctuationConvertsCommandsAndPreservesTimePeriodAndDashPhrases() {
        val out = SmartTextProcessor.process(
            rawText = "hello comma how are you question mark i am great exclamation mark new paragraph next item full stop",
            settings = defaultSettings.copy(spokenPunctuation = true)
        )
        assertEquals("Hello, how are you? I am great!\n\nNext item.", out.text)

        val preserved = SmartTextProcessor.process(
            rawText = "during the grace period we had a quick dash of luck in this time period",
            settings = defaultSettings.copy(spokenPunctuation = true)
        )
        assertTrue(preserved.text.contains("grace period"))
        assertTrue(preserved.text.contains("quick dash of luck"))
        assertTrue(preserved.text.contains("time period"))
        assertFalse(preserved.text.contains("—"))

        val spokenPeriodEnd = SmartTextProcessor.process(
            rawText = "we ship tomorrow period",
            settings = defaultSettings.copy(spokenPunctuation = true)
        )
        assertEquals("We ship tomorrow.", spokenPeriodEnd.text)

        val quotes = SmartTextProcessor.process(
            rawText = "he said open quote ship it close quote period",
            settings = defaultSettings.copy(spokenPunctuation = true)
        )
        assertEquals("He said \"ship it\".", quotes.text)
    }

    @Test
    fun codeModeHandlesSymbolsAndIdentifierCasingWithoutTrailingPeriod() {
        val out = SmartTextProcessor.process(
            rawText = "camel case get user data open paren snake case user id close paren arrow function open brace return constant case max retry count close brace",
            settings = defaultSettings,
            tone = ToneMode.CODE
        )
        assertEquals("getUserData(user_id) => {return MAX_RETRY_COUNT}", out.text)

        val kebabAndEq = SmartTextProcessor.process(
            rawText = "kebab case nav bar item equals equals open paren close paren",
            settings = defaultSettings,
            tone = ToneMode.CODE
        )
        assertEquals("nav-bar-item === ()", kebabAndEq.text)
    }

    @Test
    fun selfCorrectionsResolveScratchThatAndInlineMarkersWithoutOverDeleting() {
        val numFix = SmartTextProcessor.process("meet at 3 no wait 4", defaultSettings)
        assertEquals("Meet at 4.", numFix.text)
        assertEquals(1, numFix.correctionsApplied)

        val dayFix = SmartTextProcessor.process("on Tuesday actually Wednesday", defaultSettings)
        assertEquals("On Wednesday", dayFix.text)
        assertEquals(1, dayFix.correctionsApplied)

        val nameFix = SmartTextProcessor.process("send it to Bob I mean Alice", defaultSettings)
        assertEquals("Send it to Alice.", nameFix.text)
        assertEquals(1, nameFix.correctionsApplied)

        val scratchInline = SmartTextProcessor.process("let's grab coffee scratch that tea", defaultSettings)
        assertEquals("Let's grab tea.", scratchInline.text)
        assertEquals(1, scratchInline.correctionsApplied)

        val scratchAll = SmartTextProcessor.process("let's go tomorrow. scratch that", defaultSettings)
        assertEquals("", scratchAll.text)
        assertEquals(1, scratchAll.correctionsApplied)

        val scratchLastSentence = SmartTextProcessor.process("Keep this. let's go tomorrow. scratch that", defaultSettings)
        assertEquals("Keep this.", scratchLastSentence.text)
        assertEquals(1, scratchLastSentence.correctionsApplied)

        val nonDestructive = SmartTextProcessor.process(
            "We will finish the migration by Friday. No wait, we can demo the API first.",
            defaultSettings
        )
        assertTrue(nonDestructive.text.contains("We will finish the migration by Friday."))
    }

    @Test
    fun selfCorrectionsRespectFalsePositiveGuards() {
        val literalActually = SmartTextProcessor.process(
            "i actually really liked the presentation today",
            defaultSettings
        )
        assertEquals("I actually really liked the presentation today.", literalActually.text)
        assertEquals(0, literalActually.correctionsApplied)

        val literalWhatIMean = SmartTextProcessor.process(
            "do you see what i mean about the layout",
            defaultSettings
        )
        assertEquals("Do you see what I mean about the layout.", literalWhatIMean.text)
        assertEquals(0, literalWhatIMean.correctionsApplied)

        val literalWaitFor = SmartTextProcessor.process(
            "hold on no wait for the build to finish",
            defaultSettings
        )
        assertTrue(literalWaitFor.text.contains("wait for the build"))
    }

    @Test
    fun fillerRemovalStripsHesitationsStuttersAndRespectsHinglishToggle() {
        val out = SmartTextProcessor.process(
            rawText = "um, uhh I I want the the report, you know, hmm to ship",
            settings = defaultSettings.copy(removeFillers = true)
        )
        assertEquals("I want the report to ship.", out.text)
        assertTrue(out.fillersRemoved >= 5)

        val keptYouKnow = SmartTextProcessor.process(
            rawText = "do you know the answer to this",
            settings = defaultSettings.copy(removeFillers = true)
        )
        assertEquals("Do you know the answer to this.", keptYouKnow.text)
        assertEquals(0, keptYouKnow.fillersRemoved)

        val hinglishRemoved = SmartTextProcessor.process(
            rawText = "arre yaar, we need to, matlab, ship this today",
            settings = defaultSettings.copy(removeFillers = true, removeHinglishFillers = true)
        )
        assertEquals("We need to ship this today.", hinglishRemoved.text)
        assertEquals(2, hinglishRemoved.fillersRemoved)

        val hinglishKeptMeaning = SmartTextProcessor.process(
            rawText = "iska matlab kya hai",
            settings = defaultSettings.copy(removeFillers = true, removeHinglishFillers = true)
        )
        assertEquals("Iska matlab kya hai.", hinglishKeptMeaning.text)
        assertEquals(0, hinglishKeptMeaning.fillersRemoved)

        val hinglishToggleOff = SmartTextProcessor.process(
            rawText = "arre yaar, we are late",
            settings = defaultSettings.copy(removeFillers = true, removeHinglishFillers = false)
        )
        assertTrue(hinglishToggleOff.text.startsWith("Arre yaar"))
        assertEquals(0, hinglishToggleOff.fillersRemoved)

        val unicodeSafe = SmartTextProcessor.process(
            rawText = "नमस्ते um मैं कल सुबह आऊंगा",
            settings = defaultSettings.copy(removeFillers = true)
        )
        assertTrue(unicodeSafe.text.contains("नमस्ते"))
        assertTrue(unicodeSafe.text.contains("आऊंगा"))
        assertFalse(unicodeSafe.text.contains("um"))
        assertEquals(1, unicodeSafe.fillersRemoved)
    }

    @Test
    fun dictionaryPrefersLongestPhraseAndProtectsCaseAndUnicode() {
        val dict = listOf(
            DictionaryEntry("1", "flow", "FLOW_SHORT", enabled = true),
            DictionaryEntry("2", "wispr flow", "Wispr Flow", enabled = true),
            DictionaryEntry("3", "nextjs", "Next.js", enabled = true),
            DictionaryEntry("4", "वनिफ्लो", "VaniFlow", enabled = true),
            DictionaryEntry("5", "api", "API_OFF", enabled = false)
        )
        val out = SmartTextProcessor.process(
            rawText = "use wispr flow with nextjs and वनिफ्लो api",
            settings = defaultSettings,
            dictionary = dict
        )
        assertEquals("Use Wispr Flow with Next.js and VaniFlow api.", out.text)
        assertEquals(3, out.dictionaryHits)
    }

    @Test
    fun dictionaryMultiWordEntryCountsProperlyForNaturalPeriod() {
        val dict = listOf(DictionaryEntry("1", "wispr flow", "Wispr Flow", enabled = true))
        val out = SmartTextProcessor.process(
            rawText = "use wispr flow",
            settings = defaultSettings,
            tone = ToneMode.NATURAL,
            dictionary = dict
        )
        assertEquals("Use Wispr Flow.", out.text)
    }

    @Test
    fun toneModesFormatChatEmailFormalAndNotesDistinctly() {
        val chatShort = SmartTextProcessor.process("sounds good to me", defaultSettings, ToneMode.CHAT)
        assertEquals("Sounds good to me", chatShort.text)

        val chatQuestion = SmartTextProcessor.process("are you free tonight?", defaultSettings, ToneMode.CHAT)
        assertEquals("Are you free tonight?", chatQuestion.text)

        val email = SmartTextProcessor.process(
            "hi rahul, please review the attached deck today. thanks, arjun",
            defaultSettings,
            ToneMode.EMAIL
        )
        assertEquals("Hi rahul,\n\nPlease review the attached deck today.\n\nThanks,\nArjun", email.text)

        val formal = SmartTextProcessor.process(
            "i'm gonna check why it doesn't work because we can't wait",
            defaultSettings,
            ToneMode.FORMAL
        )
        assertEquals("I am going to check why it does not work because we cannot wait.", formal.text)

        val notes = SmartTextProcessor.process(
            "first buy groceries second call the plumber finally send the report",
            defaultSettings,
            ToneMode.NOTES
        )
        assertEquals("- Buy groceries\n- Call the plumber\n- Send the report", notes.text)

        val singleCueStaysProse = SmartTextProcessor.process(
            "we should also check the metrics before launching",
            defaultSettings,
            ToneMode.NOTES
        )
        assertEquals("We should also check the metrics before launching.", singleCueStaysProse.text)
    }

    @Test
    fun autoCapitalizeFalseLeavesLeadingCaseUntouched() {
        val out = SmartTextProcessor.process(
            rawText = "um hello world",
            settings = defaultSettings.copy(autoCapitalize = false)
        )
        assertEquals("hello world", out.text)
    }
}
