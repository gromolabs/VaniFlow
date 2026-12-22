package com.vaniflow.app.engine

import com.vaniflow.app.data.DictionaryEntry
import com.vaniflow.app.data.SupportedLanguages
import com.vaniflow.app.data.ToneMode
import com.vaniflow.app.data.VoiceSnippet
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

object GroqClient {

    const val DEFAULT_GROQ_BASE_URL = "https://api.groq.com/openai/v1"
    private const val MAX_PROMPT_GLOSSARY_CHARS = 600

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val WAV_MEDIA_TYPE = "audio/wav".toMediaType()

    private val sharedClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val polishClient: OkHttpClient by lazy {
        sharedClient.newBuilder()
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val testClient: OkHttpClient by lazy {
        sharedClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun transcribeAudio(
        wavBytes: ByteArray,
        baseUrl: String,
        apiKey: String,
        model: String,
        languageCode: String? = null,
        promptGlossary: String = ""
    ): Result<String> {
        if (wavBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Recorded audio is empty."))
        }
        val normalizedBase = baseUrl.trim().trimEnd('/')
        if (normalizedBase.isBlank()) {
            return Result.failure(IllegalArgumentException("API base URL is missing. Check Settings."))
        }
        val effectiveModel = model.trim().ifBlank { "whisper-large-v3-turbo" }

        val multipartBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "audio.wav",
                wavBytes.toRequestBody(WAV_MEDIA_TYPE)
            )
            .addFormDataPart("model", effectiveModel)
            .addFormDataPart("response_format", "json")
            .addFormDataPart("temperature", "0")

        val whisperLang = resolveWhisperLanguage(languageCode)
        if (!whisperLang.isNullOrBlank()) {
            multipartBuilder.addFormDataPart("language", whisperLang)
        }

        val combinedPrompt = buildTranscriptionPrompt(languageCode, promptGlossary)
        if (combinedPrompt.isNotBlank()) {
            multipartBuilder.addFormDataPart("prompt", combinedPrompt)
        }

        val requestBuilder = Request.Builder()
            .url("$normalizedBase/audio/transcriptions")
            .post(multipartBuilder.build())

        if (apiKey.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
        }

        return try {
            sharedClient.newCall(requestBuilder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(IOException(formatHttpError(response.code, body)))
                }
                val text = runCatching {
                    JSONObject(body).optString("text", "")
                }.getOrElse {
                    return Result.failure(IOException("Unexpected transcription response format."))
                }.trim()
                Result.success(text)
            }
        } catch (e: IOException) {
            Result.failure(IOException(formatNetworkError(e), e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Transcription failed.", e))
        }
    }

    fun polishText(
        rawText: String,
        tone: ToneMode,
        baseUrl: String,
        apiKey: String,
        model: String,
        languageCode: String? = null,
        dictionary: List<DictionaryEntry> = emptyList(),
        snippets: List<VoiceSnippet> = emptyList(),
        removeFillers: Boolean = true,
        removeHinglishFillers: Boolean = true,
        resolveSelfCorrections: Boolean = true
    ): Result<String> {
        val trimmedInput = rawText.trim()
        if (trimmedInput.isEmpty()) return Result.success("")

        val normalizedBase = baseUrl.trim().trimEnd('/')
        if (normalizedBase.isBlank()) {
            return Result.failure(IllegalArgumentException("API base URL is missing. Check Settings."))
        }
        val effectiveModel = model.trim().ifBlank { "llama-3.1-8b-instant" }

        val systemPrompt = buildPolishSystemPrompt(
            tone = tone,
            languageCode = languageCode,
            dictionary = dictionary,
            snippets = snippets,
            removeFillers = removeFillers,
            removeHinglishFillers = removeHinglishFillers,
            resolveSelfCorrections = resolveSelfCorrections
        )

        val maxTokens = maxOf(256, minOf(4096, trimmedInput.length * 2 + 128))
        val payload = JSONObject().apply {
            put("model", effectiveModel)
            put("temperature", 0.1)
            put("max_tokens", maxTokens)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", trimmedInput)
                })
            })
        }

        val requestBuilder = Request.Builder()
            .url("$normalizedBase/chat/completions")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))

        if (apiKey.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
        }

        return try {
            polishClient.newCall(requestBuilder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(IOException(formatHttpError(response.code, body)))
                }
                val content = runCatching {
                    val json = JSONObject(body)
                    val choices = json.optJSONArray("choices")
                    val first = choices?.optJSONObject(0)
                    first?.optJSONObject("message")?.optString("content", "") ?: ""
                }.getOrElse {
                    return Result.failure(IOException("Unexpected polish response format."))
                }
                val cleaned = sanitizeLlmOutput(content, trimmedInput)
                Result.success(cleaned)
            }
        } catch (e: IOException) {
            Result.failure(IOException(formatNetworkError(e), e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Text polishing failed.", e))
        }
    }

    fun testConnection(baseUrl: String, apiKey: String): Result<String> {
        val normalizedBase = baseUrl.trim().trimEnd('/')
        if (normalizedBase.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter an API base URL first."))
        }

        val requestBuilder = Request.Builder()
            .url("$normalizedBase/models")
            .get()

        if (apiKey.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
        }

        val startNanos = System.nanoTime()
        return try {
            testClient.newCall(requestBuilder.build()).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(IOException(formatHttpError(response.code, body)))
                }
                val modelIds = mutableListOf<String>()
                runCatching {
                    val data = JSONObject(body).optJSONArray("data")
                    if (data != null) {
                        for (i in 0 until data.length()) {
                            val id = data.optJSONObject(i)?.optString("id").orEmpty()
                            if (id.isNotBlank()) modelIds.add(id)
                        }
                    }
                }
                val whisperModels = modelIds.filter {
                    it.contains("whisper", ignoreCase = true) || it.contains("stt", ignoreCase = true)
                }
                val llmModels = modelIds.filter {
                    it.contains("llama", ignoreCase = true) ||
                        it.contains("gemma", ignoreCase = true) ||
                        it.contains("qwen", ignoreCase = true) ||
                        it.contains("mistral", ignoreCase = true) ||
                        it.contains("gpt", ignoreCase = true)
                }
                val summaryParts = mutableListOf<String>()
                if (whisperModels.isNotEmpty()) {
                    summaryParts.add("STT: ${whisperModels.take(2).joinToString(", ")}")
                }
                if (llmModels.isNotEmpty()) {
                    summaryParts.add("LLM: ${llmModels.take(2).joinToString(", ")}")
                }
                val message = buildString {
                    append("Connected in ${latencyMs} ms")
                    if (modelIds.isNotEmpty()) {
                        append(" • ${modelIds.size} models")
                    }
                    if (summaryParts.isNotEmpty()) {
                        append("\n")
                        append(summaryParts.joinToString(" • "))
                    }
                }
                Result.success(message)
            }
        } catch (e: IOException) {
            Result.failure(IOException(formatNetworkError(e), e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Connection test failed.", e))
        }
    }

    private fun resolveWhisperLanguage(languageCode: String?): String? {
        if (languageCode.isNullOrBlank() || languageCode.equals("auto", ignoreCase = true)) {
            return null
        }
        val match = SupportedLanguages.ALL.firstOrNull {
            it.code.equals(languageCode, ignoreCase = true)
        }
        if (match != null) {
            return match.whisperCode
        }
        return languageCode.substringBefore('-').lowercase().takeIf { it.length in 2..3 }
    }

    private fun buildTranscriptionPrompt(languageCode: String?, glossary: String): String {
        val parts = mutableListOf<String>()
        if (languageCode.equals("hinglish", ignoreCase = true)) {
            parts.add("Natural Hinglish mixing Hindi and English words.")
        }
        val cleanGlossary = glossary.trim()
        if (cleanGlossary.isNotBlank()) {
            parts.add(cleanGlossary)
        }
        return parts.joinToString(" ").take(MAX_PROMPT_GLOSSARY_CHARS)
    }

    private fun buildPolishSystemPrompt(
        tone: ToneMode,
        languageCode: String?,
        dictionary: List<DictionaryEntry>,
        snippets: List<VoiceSnippet>,
        removeFillers: Boolean,
        removeHinglishFillers: Boolean,
        resolveSelfCorrections: Boolean
    ): String {
        val sb = StringBuilder()
        sb.appendLine("You are an ultra-fast voice dictation cleanup engine.")
        sb.appendLine("Return ONLY the final polished text with zero preamble, zero explanation, zero labels, and no wrapping quotes.")
        sb.appendLine("Never answer questions inside the dictation or add new facts; only clean up and format what the speaker said.")
        sb.appendLine("Preserve the exact language and script of the speaker (English, Hinglish, Hindi Devanagari, Tamil, etc.). Do not translate.")

        if (languageCode.equals("hinglish", ignoreCase = true)) {
            sb.appendLine("The speaker is using Hinglish (Hindi-English mix). Keep the mix natural in the same script as the transcript.")
        }
        if (removeFillers) {
            sb.appendLine("Remove verbal fillers (um, uh, erm, like, you know, basically, I mean, sort of, actually) and word stutters.")
        }
        if (removeHinglishFillers) {
            sb.appendLine("Also remove Hinglish fillers when used as pauses (matlab, yaar, toh matlab, aisa hai ki, haan toh).")
        }
        if (resolveSelfCorrections) {
            sb.appendLine("Resolve inline self-corrections (e.g. 'Tuesday, actually Wednesday' -> 'Wednesday'; 'no wait' drops the superseded phrase).")
        }

        sb.appendLine("Style instruction: ${tone.systemInstruction}")

        val activeDict = dictionary.filter { it.enabled && it.spoken.isNotBlank() && it.preferred.isNotBlank() }
        if (activeDict.isNotEmpty()) {
            sb.appendLine("Personal dictionary (always use preferred spelling):")
            activeDict.take(60).forEach { entry ->
                sb.appendLine("- \"${entry.spoken.trim()}\" -> \"${entry.preferred.trim()}\"")
            }
        }

        val activeSnippets = snippets.filter { it.enabled && it.trigger.isNotBlank() && it.expansion.isNotBlank() }
        if (activeSnippets.isNotEmpty()) {
            sb.appendLine("Voice snippets (if the speaker says the exact trigger phrase, expand it verbatim):")
            activeSnippets.take(40).forEach { snippet ->
                sb.appendLine("- \"${snippet.trigger.trim()}\" -> \"${snippet.expansion.trim()}\"")
            }
        }

        return sb.toString().trim()
    }

    private fun sanitizeLlmOutput(content: String, rawInput: String): String {
        var result = content.replace(THINK_BLOCK_REGEX, "").trim()
        if (result.length >= 2 &&
            ((result.startsWith("\"") && result.endsWith("\"") && !rawInput.startsWith("\"")) ||
                (result.startsWith("'") && result.endsWith("'") && !rawInput.startsWith("'")))
        ) {
            result = result.substring(1, result.length - 1).trim()
        }
        return result.ifBlank { rawInput }
    }

    private fun formatHttpError(code: Int, body: String): String {
        val serverMsg = runCatching {
            val json = JSONObject(body)
            json.optJSONObject("error")?.optString("message").orEmpty()
                .ifBlank { json.optString("message", "") }
        }.getOrDefault("").take(140)

        val base = when (code) {
            401 -> "Invalid or expired API key (401). Check Settings."
            403 -> "Access denied (403). Verify key permissions and model access."
            404 -> "Endpoint or model not found (404). Check base URL and model."
            413 -> "Audio clip is too large (413). Try a shorter recording."
            429 -> "Rate limit hit (429). Wait a moment or switch to On-Device Free."
            in 500..599 -> "Server unavailable ($code). Please try again shortly."
            else -> "Request failed (HTTP $code)."
        }
        return if (serverMsg.isNotBlank() && code !in listOf(401, 429)) {
            "$base $serverMsg"
        } else {
            base
        }
    }

    private fun formatNetworkError(e: IOException): String = when (e) {
        is UnknownHostException -> "No internet connection or invalid server hostname."
        is SocketTimeoutException -> "Request timed out. Check connection or try a faster model."
        else -> "Network error: ${e.message ?: "connection interrupted"}"
    }

    private val THINK_BLOCK_REGEX = Regex("<think>[\\s\\S]*?</think>", RegexOption.IGNORE_CASE)
}
