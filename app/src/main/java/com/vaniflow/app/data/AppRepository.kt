package com.vaniflow.app.data

import android.content.Context
import android.content.SharedPreferences
import com.vaniflow.app.core.DictationStatsHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local persistence repository backed by two SharedPreferences files:
 * - `vaniflow_data`: settings (non-secret), history (capped at 500), dictionary, snippets, clipboard vault
 * - `vaniflow_secrets`: API keys (`groqApiKey`, `customApiKey`), excluded from Auto Backup
 */
class AppRepository(context: Context) {

    private val dataPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_DATA, Context.MODE_PRIVATE)
    private val secretPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_SECRETS, Context.MODE_PRIVATE)

    private val lock = Any()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<DictationItem>> = _history.asStateFlow()

    private val _dictionary = MutableStateFlow(loadOrSeedDictionary())
    val dictionary: StateFlow<List<DictionaryEntry>> = _dictionary.asStateFlow()

    private val _snippets = MutableStateFlow(loadOrSeedSnippets())
    val snippets: StateFlow<List<VoiceSnippet>> = _snippets.asStateFlow()

    private val _clipboardItems = MutableStateFlow(loadClipboard())
    val clipboardItems: StateFlow<List<ClipboardItem>> = _clipboardItems.asStateFlow()

    private val _stats = MutableStateFlow(DictationStatsHelper.computeStats(_history.value))
    val stats: StateFlow<UsageStats> = _stats.asStateFlow()

    fun updateSettings(newSettings: AppSettings) {
        synchronized(lock) {
            saveSettings(newSettings)
            _settings.value = newSettings
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        synchronized(lock) {
            val updated = transform(_settings.value)
            saveSettings(updated)
            _settings.value = updated
        }
    }

    fun addDictation(item: DictationItem) {
        synchronized(lock) {
            val updated = (listOf(item) + _history.value.filterNot { it.id == item.id })
                .sortedByDescending { it.timestampMs }
                .take(MAX_HISTORY_SIZE)
            saveHistory(updated)
            _history.value = updated
            _stats.value = DictationStatsHelper.computeStats(updated)
        }
    }

    fun deleteDictation(id: String) {
        synchronized(lock) {
            val updated = _history.value.filterNot { it.id == id }
            saveHistory(updated)
            _history.value = updated
            _stats.value = DictationStatsHelper.computeStats(updated)
        }
    }

    fun clearHistory() {
        synchronized(lock) {
            saveHistory(emptyList())
            _history.value = emptyList()
            _stats.value = UsageStats()
        }
    }

    fun upsertDictionary(entry: DictionaryEntry) {
        synchronized(lock) {
            val current = _dictionary.value.toMutableList()
            val index = current.indexOfFirst { it.id == entry.id }
            if (index >= 0) {
                current[index] = entry
            } else {
                current.add(entry)
            }
            saveDictionary(current)
            _dictionary.value = current
        }
    }

    fun deleteDictionary(id: String) {
        synchronized(lock) {
            val updated = _dictionary.value.filterNot { it.id == id }
            saveDictionary(updated)
            _dictionary.value = updated
        }
    }

    fun toggleDictionary(id: String) {
        synchronized(lock) {
            val updated = _dictionary.value.map { entry ->
                if (entry.id == id) entry.copy(enabled = !entry.enabled) else entry
            }
            saveDictionary(updated)
            _dictionary.value = updated
        }
    }

    fun upsertSnippet(snippet: VoiceSnippet) {
        synchronized(lock) {
            val current = _snippets.value.toMutableList()
            val index = current.indexOfFirst { it.id == snippet.id }
            if (index >= 0) {
                current[index] = snippet
            } else {
                current.add(snippet)
            }
            saveSnippets(current)
            _snippets.value = current
        }
    }

    fun deleteSnippet(id: String) {
        synchronized(lock) {
            val updated = _snippets.value.filterNot { it.id == id }
            saveSnippets(updated)
            _snippets.value = updated
        }
    }

    fun toggleSnippet(id: String) {
        synchronized(lock) {
            val updated = _snippets.value.map { snippet ->
                if (snippet.id == id) snippet.copy(enabled = !snippet.enabled) else snippet
            }
            saveSnippets(updated)
            _snippets.value = updated
        }
    }

    fun toggleExcludedPackage(packageName: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        synchronized(lock) {
            val current = _settings.value
            val updatedPackages = if (pkg in current.excludedPackages) {
                current.excludedPackages - pkg
            } else {
                current.excludedPackages + pkg
            }
            val updated = current.copy(excludedPackages = updatedPackages)
            saveSettings(updated)
            _settings.value = updated
        }
    }

    /**
     * Sets a tone override for [packageName], or clears the override back to the app default when [tone] is null.
     */
    fun setAppToneOverride(packageName: String, tone: ToneMode?) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        synchronized(lock) {
            val current = _settings.value
            val updatedOverrides = current.appToneOverrides.toMutableMap()
            if (tone == null) {
                updatedOverrides.remove(pkg)
            } else {
                updatedOverrides[pkg] = tone
            }
            val updated = current.copy(appToneOverrides = updatedOverrides)
            saveSettings(updated)
            _settings.value = updated
        }
    }

    /**
     * Saves copied text to the local clipboard vault.
     * Ignores blank entries, payloads >= [MAX_CLIPBOARD_LENGTH] chars, and exact saved API keys.
     * Duplicate text is moved to the top while preserving its pinned state.
     */
    fun addClipboardItem(text: String) {
        if (text.isBlank() || text.length >= MAX_CLIPBOARD_LENGTH) return
        synchronized(lock) {
            val currentSettings = _settings.value
            val matchesSecret =
                (currentSettings.groqApiKey.isNotBlank() && text == currentSettings.groqApiKey) ||
                    (currentSettings.customApiKey.isNotBlank() && text == currentSettings.customApiKey)
            if (matchesSecret) return

            val now = System.currentTimeMillis()
            val existing = _clipboardItems.value.firstOrNull { it.text == text }
            val updatedItem = if (existing != null) {
                existing.copy(timestampMs = now)
            } else {
                ClipboardItem(
                    id = UUID.randomUUID().toString(),
                    text = text,
                    pinned = false,
                    timestampMs = now
                )
            }
            val remaining = _clipboardItems.value.filterNot { it.text == text }
            val updated = capAndSortClipboard(listOf(updatedItem) + remaining)
            saveClipboard(updated)
            _clipboardItems.value = updated
        }
    }

    fun togglePinClipboard(id: String) {
        synchronized(lock) {
            val updated = capAndSortClipboard(
                _clipboardItems.value.map { item ->
                    if (item.id == id) item.copy(pinned = !item.pinned) else item
                }
            )
            saveClipboard(updated)
            _clipboardItems.value = updated
        }
    }

    fun deleteClipboardItem(id: String) {
        synchronized(lock) {
            val updated = _clipboardItems.value.filterNot { it.id == id }
            saveClipboard(updated)
            _clipboardItems.value = updated
        }
    }

    fun clearUnpinnedClipboard() {
        synchronized(lock) {
            val updated = _clipboardItems.value.filter { it.pinned }
            saveClipboard(updated)
            _clipboardItems.value = updated
        }
    }

    /**
     * Exports settings, dictionary, snippets, history, and clipboard vault as formatted JSON.
     * API keys are intentionally excluded for security.
     */
    fun exportBackupJson(): String {
        synchronized(lock) {
            val root = JSONObject()
                .put("app", "VaniFlow")
                .put("version", BACKUP_VERSION)
                .put("exportedAtMs", System.currentTimeMillis())
                .put("settings", settingsToJson(_settings.value))
                .put("dictionary", dictionaryToJson(_dictionary.value))
                .put("snippets", snippetsToJson(_snippets.value))
                .put("history", historyToJson(_history.value))
                .put("clipboard", clipboardToJson(_clipboardItems.value))
            return root.toString(2)
        }
    }

    /**
     * Imports a VaniFlow JSON backup (v1 or v2), merging records by ID while keeping local API keys untouched.
     * Returns the count of imported records inside a [Result].
     */
    fun importBackupJson(json: String): Result<Int> = runCatching {
        synchronized(lock) {
            val root = JSONObject(json)
            val hasAnySection = root.has("settings") ||
                root.has("dictionary") ||
                root.has("snippets") ||
                root.has("history") ||
                root.has("clipboard") ||
                root.has("clipboardItems")
            if (!hasAnySection) {
                throw IllegalArgumentException("Unrecognized VaniFlow backup format.")
            }

            var importedCount = 0

            val settingsObj = root.optJSONObject("settings")
            if (settingsObj != null) {
                val current = _settings.value
                val merged = parseSettings(
                    obj = settingsObj,
                    groqKey = current.groqApiKey,
                    customKey = current.customApiKey
                )
                saveSettings(merged)
                _settings.value = merged
                importedCount++
            }

            val dictArray = root.optJSONArray("dictionary")
            if (dictArray != null) {
                val incoming = parseDictionary(dictArray)
                    .filter { it.spoken.isNotBlank() && it.preferred.isNotBlank() }
                val mergedMap = LinkedHashMap<String, DictionaryEntry>()
                for (existing in _dictionary.value) {
                    mergedMap[existing.id] = existing
                }
                for (entry in incoming) {
                    mergedMap[entry.id] = entry
                }
                val mergedList = mergedMap.values.toList()
                saveDictionary(mergedList)
                _dictionary.value = mergedList
                importedCount += incoming.size
            }

            val snippetArray = root.optJSONArray("snippets")
            if (snippetArray != null) {
                val incoming = parseSnippets(snippetArray)
                    .filter { it.trigger.isNotBlank() && it.expansion.isNotBlank() }
                val mergedMap = LinkedHashMap<String, VoiceSnippet>()
                for (existing in _snippets.value) {
                    mergedMap[existing.id] = existing
                }
                for (snippet in incoming) {
                    mergedMap[snippet.id] = snippet
                }
                val mergedList = mergedMap.values.toList()
                saveSnippets(mergedList)
                _snippets.value = mergedList
                importedCount += incoming.size
            }

            val historyArray = root.optJSONArray("history")
            if (historyArray != null) {
                val incoming = parseHistory(historyArray)
                val mergedMap = LinkedHashMap<String, DictationItem>()
                for (existing in _history.value) {
                    mergedMap[existing.id] = existing
                }
                for (item in incoming) {
                    mergedMap[item.id] = item
                }
                val mergedList = mergedMap.values
                    .sortedByDescending { it.timestampMs }
                    .take(MAX_HISTORY_SIZE)
                saveHistory(mergedList)
                _history.value = mergedList
                _stats.value = DictationStatsHelper.computeStats(mergedList)
                importedCount += incoming.size
            }

            val clipboardArray = root.optJSONArray("clipboard") ?: root.optJSONArray("clipboardItems")
            if (clipboardArray != null) {
                val incoming = parseClipboard(clipboardArray)
                    .filter { it.text.isNotBlank() && it.text.length < MAX_CLIPBOARD_LENGTH }
                val mergedMap = LinkedHashMap<String, ClipboardItem>()
                for (existing in _clipboardItems.value) {
                    mergedMap[existing.id] = existing
                }
                for (item in incoming) {
                    mergedMap[item.id] = item
                }
                val mergedList = capAndSortClipboard(mergedMap.values.toList())
                saveClipboard(mergedList)
                _clipboardItems.value = mergedList
                importedCount += incoming.size
            }

            importedCount
        }
    }

    /**
     * Exports dictation history as RFC 4180 CSV text.
     */
    fun exportHistoryCsv(): String {
        synchronized(lock) {
            val sb = StringBuilder()
            sb.appendLine(
                "id,timestampMs,source,tone,engine,language,durationMs,processingMs,wordCount,wpm,fillersRemoved,rawText,polishedText"
            )
            for (item in _history.value) {
                sb.append(csvField(item.id)).append(',')
                sb.append(item.timestampMs).append(',')
                sb.append(csvField(item.source)).append(',')
                sb.append(csvField(item.tone.id)).append(',')
                sb.append(csvField(item.engineUsed.id)).append(',')
                sb.append(csvField(item.languageCode)).append(',')
                sb.append(item.durationMs).append(',')
                sb.append(item.processingMs).append(',')
                sb.append(item.wordCount).append(',')
                sb.append(item.wpm).append(',')
                sb.append(item.fillersRemoved).append(',')
                sb.append(csvField(item.rawText)).append(',')
                sb.append(csvField(item.polishedText))
                sb.append('\n')
            }
            return sb.toString()
        }
    }

    /**
     * Wipes all user data and API keys, then re-seeds default dictionary and snippet starters.
     */
    fun resetAllData() {
        synchronized(lock) {
            dataPrefs.edit().clear().apply()
            secretPrefs.edit().clear().apply()

            val defaults = AppSettings()
            val seededDict = DEFAULT_DICTIONARY
            val seededSnippets = DEFAULT_SNIPPETS

            saveSettings(defaults)
            saveHistory(emptyList())
            saveDictionary(seededDict)
            saveSnippets(seededSnippets)
            saveClipboard(emptyList())

            _settings.value = defaults
            _history.value = emptyList()
            _dictionary.value = seededDict
            _snippets.value = seededSnippets
            _clipboardItems.value = emptyList()
            _stats.value = UsageStats()
        }
    }

    private fun loadSettings(): AppSettings {
        val groqKey = secretPrefs.getString(KEY_GROQ_API_KEY, "") ?: ""
        val customKey = secretPrefs.getString(KEY_CUSTOM_API_KEY, "") ?: ""
        val raw = dataPrefs.getString(KEY_SETTINGS, null)
            ?: return AppSettings(groqApiKey = groqKey, customApiKey = customKey)

        return try {
            parseSettings(JSONObject(raw), groqKey, customKey)
        } catch (_: Exception) {
            AppSettings(groqApiKey = groqKey, customApiKey = customKey)
        }
    }

    private fun saveSettings(settings: AppSettings) {
        dataPrefs.edit()
            .putString(KEY_SETTINGS, settingsToJson(settings).toString())
            .apply()
        secretPrefs.edit()
            .putString(KEY_GROQ_API_KEY, settings.groqApiKey)
            .putString(KEY_CUSTOM_API_KEY, settings.customApiKey)
            .apply()
    }

    private fun loadHistory(): List<DictationItem> {
        val raw = dataPrefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            parseHistory(JSONArray(raw))
                .sortedByDescending { it.timestampMs }
                .take(MAX_HISTORY_SIZE)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveHistory(items: List<DictationItem>) {
        dataPrefs.edit()
            .putString(KEY_HISTORY, historyToJson(items).toString())
            .apply()
    }

    private fun loadOrSeedDictionary(): List<DictionaryEntry> {
        if (!dataPrefs.contains(KEY_DICTIONARY)) {
            saveDictionary(DEFAULT_DICTIONARY)
            return DEFAULT_DICTIONARY
        }
        val raw = dataPrefs.getString(KEY_DICTIONARY, null) ?: return emptyList()
        return try {
            parseDictionary(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveDictionary(entries: List<DictionaryEntry>) {
        dataPrefs.edit()
            .putString(KEY_DICTIONARY, dictionaryToJson(entries).toString())
            .apply()
    }

    private fun loadOrSeedSnippets(): List<VoiceSnippet> {
        if (!dataPrefs.contains(KEY_SNIPPETS)) {
            saveSnippets(DEFAULT_SNIPPETS)
            return DEFAULT_SNIPPETS
        }
        val raw = dataPrefs.getString(KEY_SNIPPETS, null) ?: return emptyList()
        return try {
            parseSnippets(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveSnippets(items: List<VoiceSnippet>) {
        dataPrefs.edit()
            .putString(KEY_SNIPPETS, snippetsToJson(items).toString())
            .apply()
    }

    private fun loadClipboard(): List<ClipboardItem> {
        val raw = dataPrefs.getString(KEY_CLIPBOARD, null) ?: return emptyList()
        return try {
            capAndSortClipboard(parseClipboard(JSONArray(raw)))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveClipboard(items: List<ClipboardItem>) {
        dataPrefs.edit()
            .putString(KEY_CLIPBOARD, clipboardToJson(items).toString())
            .apply()
    }

    private fun capAndSortClipboard(items: List<ClipboardItem>): List<ClipboardItem> {
        val pinned = items
            .filter { it.pinned }
            .sortedByDescending { it.timestampMs }
        val unpinned = items
            .filterNot { it.pinned }
            .sortedByDescending { it.timestampMs }
            .take(MAX_UNPINNED_CLIPBOARD)
        return pinned + unpinned
    }

    private fun settingsToJson(s: AppSettings): JSONObject {
        val excludedArr = JSONArray()
        for (pkg in s.excludedPackages.sorted()) {
            if (pkg.isNotBlank()) excludedArr.put(pkg)
        }
        val overridesObj = JSONObject()
        for ((pkg, tone) in s.appToneOverrides) {
            if (pkg.isNotBlank()) overridesObj.put(pkg, tone.id)
        }
        // Never persist or export API keys inside non-secret JSON
        return JSONObject()
            .put("engineType", s.engineType.id)
            .put("sttModel", s.sttModel)
            .put("llmModel", s.llmModel)
            .put("customBaseUrl", s.customBaseUrl)
            .put("customSttModel", s.customSttModel)
            .put("customLlmModel", s.customLlmModel)
            .put("activeTone", s.activeTone.id)
            .put("languageCode", s.languageCode)
            .put("removeFillers", s.removeFillers)
            .put("removeHinglishFillers", s.removeHinglishFillers)
            .put("resolveSelfCorrections", s.resolveSelfCorrections)
            .put("spokenPunctuation", s.spokenPunctuation)
            .put("autoCapitalize", s.autoCapitalize)
            .put("hapticFeedback", s.hapticFeedback)
            .put("autoCopyInStudio", s.autoCopyInStudio)
            .put("autoFallbackToLocal", s.autoFallbackToLocal)
            .put("darkTheme", s.darkTheme)
            .put("floatingPillEnabled", s.floatingPillEnabled)
            .put("autoShowBubbleOnKeyboard", s.autoShowBubbleOnKeyboard)
            .put("autoPasteViaAccessibility", s.autoPasteViaAccessibility)
            .put("perAppAutoTone", s.perAppAutoTone)
            .put("clipboardHistoryEnabled", s.clipboardHistoryEnabled)
            .put("excludedPackages", excludedArr)
            .put("appToneOverrides", overridesObj)
    }

    private fun parseSettings(obj: JSONObject, groqKey: String, customKey: String): AppSettings {
        val d = AppSettings()
        val excludedPackages = mutableSetOf<String>()
        val excludedArr = obj.optJSONArray("excludedPackages")
        if (excludedArr != null) {
            for (i in 0 until excludedArr.length()) {
                val pkg = excludedArr.optString(i, "").trim()
                if (pkg.isNotEmpty()) excludedPackages.add(pkg)
            }
        }
        val appToneOverrides = mutableMapOf<String, ToneMode>()
        val overridesObj = obj.optJSONObject("appToneOverrides")
        if (overridesObj != null) {
            val keys = overridesObj.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val pkg = rawKey.trim()
                val toneId = overridesObj.optString(rawKey, "")
                val tone = ToneMode.entries.firstOrNull { it.id == toneId }
                if (pkg.isNotEmpty() && tone != null) {
                    appToneOverrides[pkg] = tone
                }
            }
        }
        return AppSettings(
            engineType = EngineType.fromId(obj.optString("engineType", d.engineType.id)),
            groqApiKey = groqKey,
            sttModel = obj.optString("sttModel", d.sttModel).ifBlank { d.sttModel },
            llmModel = obj.optString("llmModel", d.llmModel).ifBlank { d.llmModel },
            customBaseUrl = obj.optString("customBaseUrl", d.customBaseUrl).ifBlank { d.customBaseUrl },
            customApiKey = customKey,
            customSttModel = obj.optString("customSttModel", d.customSttModel).ifBlank { d.customSttModel },
            customLlmModel = obj.optString("customLlmModel", d.customLlmModel).ifBlank { d.customLlmModel },
            activeTone = ToneMode.fromId(obj.optString("activeTone", d.activeTone.id)),
            languageCode = obj.optString("languageCode", d.languageCode).ifBlank { d.languageCode },
            removeFillers = obj.optBoolean("removeFillers", d.removeFillers),
            removeHinglishFillers = obj.optBoolean("removeHinglishFillers", d.removeHinglishFillers),
            resolveSelfCorrections = obj.optBoolean("resolveSelfCorrections", d.resolveSelfCorrections),
            spokenPunctuation = obj.optBoolean("spokenPunctuation", d.spokenPunctuation),
            autoCapitalize = obj.optBoolean("autoCapitalize", d.autoCapitalize),
            hapticFeedback = obj.optBoolean("hapticFeedback", d.hapticFeedback),
            autoCopyInStudio = obj.optBoolean("autoCopyInStudio", d.autoCopyInStudio),
            autoFallbackToLocal = obj.optBoolean("autoFallbackToLocal", d.autoFallbackToLocal),
            darkTheme = obj.optBoolean("darkTheme", d.darkTheme),
            floatingPillEnabled = obj.optBoolean("floatingPillEnabled", d.floatingPillEnabled),
            autoShowBubbleOnKeyboard = obj.optBoolean("autoShowBubbleOnKeyboard", d.autoShowBubbleOnKeyboard),
            autoPasteViaAccessibility = obj.optBoolean("autoPasteViaAccessibility", d.autoPasteViaAccessibility),
            perAppAutoTone = obj.optBoolean("perAppAutoTone", d.perAppAutoTone),
            clipboardHistoryEnabled = obj.optBoolean("clipboardHistoryEnabled", d.clipboardHistoryEnabled),
            excludedPackages = excludedPackages,
            appToneOverrides = appToneOverrides
        )
    }

    private fun clipboardToJson(items: List<ClipboardItem>): JSONArray {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("text", item.text)
                    .put("pinned", item.pinned)
                    .put("timestampMs", item.timestampMs)
            )
        }
        return arr
    }

    private fun parseClipboard(arr: JSONArray): List<ClipboardItem> {
        val result = mutableListOf<ClipboardItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            val text = obj.optString("text", "")
            if (id.isNotBlank() && text.isNotBlank()) {
                result.add(
                    ClipboardItem(
                        id = id,
                        text = text,
                        pinned = obj.optBoolean("pinned", false),
                        timestampMs = obj.optLong("timestampMs", 0L)
                    )
                )
            }
        }
        return result
    }

    private fun dictionaryToJson(entries: List<DictionaryEntry>): JSONArray {
        val arr = JSONArray()
        for (entry in entries) {
            arr.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("spoken", entry.spoken)
                    .put("preferred", entry.preferred)
                    .put("enabled", entry.enabled)
            )
        }
        return arr
    }

    private fun parseDictionary(arr: JSONArray): List<DictionaryEntry> {
        val result = mutableListOf<DictionaryEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            val spoken = obj.optString("spoken", "")
            val preferred = obj.optString("preferred", "")
            if (id.isNotBlank() && spoken.isNotBlank() && preferred.isNotBlank()) {
                result.add(
                    DictionaryEntry(
                        id = id,
                        spoken = spoken,
                        preferred = preferred,
                        enabled = obj.optBoolean("enabled", true)
                    )
                )
            }
        }
        return result
    }

    private fun snippetsToJson(items: List<VoiceSnippet>): JSONArray {
        val arr = JSONArray()
        for (snippet in items) {
            arr.put(
                JSONObject()
                    .put("id", snippet.id)
                    .put("trigger", snippet.trigger)
                    .put("expansion", snippet.expansion)
                    .put("enabled", snippet.enabled)
            )
        }
        return arr
    }

    private fun parseSnippets(arr: JSONArray): List<VoiceSnippet> {
        val result = mutableListOf<VoiceSnippet>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            val trigger = obj.optString("trigger", "")
            val expansion = obj.optString("expansion", "")
            if (id.isNotBlank() && trigger.isNotBlank() && expansion.isNotBlank()) {
                result.add(
                    VoiceSnippet(
                        id = id,
                        trigger = trigger,
                        expansion = expansion,
                        enabled = obj.optBoolean("enabled", true)
                    )
                )
            }
        }
        return result
    }

    private fun historyToJson(items: List<DictationItem>): JSONArray {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("rawText", item.rawText)
                    .put("polishedText", item.polishedText)
                    .put("tone", item.tone.id)
                    .put("engineUsed", item.engineUsed.id)
                    .put("languageCode", item.languageCode)
                    .put("durationMs", item.durationMs)
                    .put("processingMs", item.processingMs)
                    .put("wordCount", item.wordCount)
                    .put("wpm", item.wpm)
                    .put("fillersRemoved", item.fillersRemoved)
                    .put("timestampMs", item.timestampMs)
                    .put("source", item.source)
            )
        }
        return arr
    }

    private fun parseHistory(arr: JSONArray): List<DictationItem> {
        val result = mutableListOf<DictationItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            val polished = obj.optString("polishedText", "")
            if (id.isBlank()) continue
            result.add(
                DictationItem(
                    id = id,
                    rawText = obj.optString("rawText", polished),
                    polishedText = polished,
                    tone = ToneMode.fromId(obj.optString("tone", ToneMode.NATURAL.id)),
                    engineUsed = EngineType.fromId(obj.optString("engineUsed", EngineType.ON_DEVICE.id)),
                    languageCode = obj.optString("languageCode", "en-IN"),
                    durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
                    processingMs = obj.optLong("processingMs", 0L).coerceAtLeast(0L),
                    wordCount = obj.optInt("wordCount", 0).coerceAtLeast(0),
                    wpm = obj.optInt("wpm", 0).coerceAtLeast(0),
                    fillersRemoved = obj.optInt("fillersRemoved", 0).coerceAtLeast(0),
                    timestampMs = obj.optLong("timestampMs", 0L),
                    source = obj.optString("source", "studio").ifBlank { "studio" }
                )
            )
        }
        return result
    }

    private fun csvField(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    companion object {
        const val PREFS_DATA = "vaniflow_data"
        const val PREFS_SECRETS = "vaniflow_secrets"
        const val MAX_HISTORY_SIZE = 500
        const val MAX_UNPINNED_CLIPBOARD = 300
        const val MAX_CLIPBOARD_LENGTH = 4000
        private const val BACKUP_VERSION = 2

        private const val KEY_SETTINGS = "settings"
        private const val KEY_HISTORY = "history"
        private const val KEY_DICTIONARY = "dictionary"
        private const val KEY_SNIPPETS = "snippets"
        private const val KEY_CLIPBOARD = "clipboard_items"
        private const val KEY_GROQ_API_KEY = "groq_api_key"
        private const val KEY_CUSTOM_API_KEY = "custom_api_key"

        private val DEFAULT_DICTIONARY = listOf(
            DictionaryEntry("dict-vaniflow", "vaniflow", "VaniFlow", true),
            DictionaryEntry("dict-wispr-flow", "wispr flow", "Wispr Flow", true),
            DictionaryEntry("dict-nextjs", "nextjs", "Next.js", true),
            DictionaryEntry("dict-api-key", "api key", "API key", true),
            DictionaryEntry("dict-whatsapp", "whatsapp", "WhatsApp", true)
        )

        private val DEFAULT_SNIPPETS = listOf(
            VoiceSnippet(
                "snip-intro",
                "my intro",
                "Hi, I'm building voice-first workflows to turn spoken ideas into clean text in seconds.",
                true
            ),
            VoiceSnippet(
                "snip-meeting-followup",
                "meeting follow up",
                "Thanks for meeting today! Here is a quick recap of our next steps:\n- ",
                true
            ),
            VoiceSnippet(
                "snip-omw",
                "on my way",
                "On my way! I should be there in about 10 minutes.",
                true
            ),
            VoiceSnippet(
                "snip-signoff",
                "email sign off",
                "Best regards,\n",
                true
            )
        )
    }
}
