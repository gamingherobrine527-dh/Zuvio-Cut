package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import com.example.model.AspectRatioPreset
import com.example.model.ExtensionAiEndpoint
import com.example.model.GeneratedAssetItem
import com.example.model.GeneratedAssetType
import com.example.model.TtsLanguageOption
import com.example.model.UserAiKeyConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Pure zero-login, zero-developer-key AI engine for Zuvio Cut.
 * Cloud AI requests use ONLY the end-user's own locally saved BYOK API key(s)
 * or active AI JSON Extension endpoint(s). Offline Voice / TTS runs locally on-device
 * via Android TextToSpeech with zero API key needed.
 */
class ZuvioAiEngine(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val aiDir: File
        get() = File(context.filesDir, "zuvio_ai").apply { if (!exists()) mkdirs() }

    suspend fun generateScriptOrHooks(
        prompt: String,
        aspectRatio: AspectRatioPreset,
        endpoint: ExtensionAiEndpoint?,
        byokKeys: UserAiKeyConfig,
        onStreamChunk: (String) -> Unit
    ): GeneratedAssetItem {
        val creatorPrompt = """
            You are a short-form video script & hook writer for Zuvio Cut (${aspectRatio.label} reel).
            Write a punchy, scroll-stopping short-form hook + 3 concise on-screen caption lines for:
            "$prompt"
            Keep it direct, energetic, and formatted cleanly without markdown symbols.
        """.trimIndent()

        val (fullText, provider) = when {
            endpoint != null -> {
                callJsonTextEndpoint(endpoint, prompt) to "JSON: ${endpoint.name}"
            }
            byokKeys.hasGeminiKey -> {
                callUserByokGeminiText(
                    apiKey = byokKeys.geminiApiKey.trim(),
                    model = byokKeys.customModel.trim().ifBlank { "gemini-2.5-flash" },
                    prompt = creatorPrompt
                ) to "Your Gemini Key (BYOK)"
            }
            byokKeys.hasOpenAiKey -> {
                callUserByokOpenAiText(
                    apiKey = byokKeys.openAiApiKey.trim(),
                    baseUrl = byokKeys.customBaseUrl.trim().ifBlank { "https://api.openai.com/v1" },
                    model = byokKeys.customModel.trim().ifBlank { "gpt-4o-mini" },
                    prompt = creatorPrompt
                ) to "Your OpenAI-Compatible Key (BYOK)"
            }
            else -> {
                throw IllegalStateException(
                    "No personal API key or AI JSON URL set. Paste your own key or AI JSON URL in \"User API Keys (BYOK) & AI JSON\" above."
                )
            }
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("AI returned an empty script. Try a more descriptive prompt.")
        }
        onStreamChunk(fullText)

        return GeneratedAssetItem(
            id = "ai_txt_${UUID.randomUUID().toString().take(8)}",
            type = GeneratedAssetType.SCRIPT_TEXT,
            title = prompt.take(28).ifBlank { "AI Script & Hooks" },
            prompt = prompt,
            aspectRatio = aspectRatio,
            localFilePath = null,
            textContent = fullText,
            durationMs = 4500L,
            providerName = provider,
            createdAt = System.currentTimeMillis()
        )
    }

    suspend fun generateImage(
        prompt: String,
        aspectRatio: AspectRatioPreset,
        endpoint: ExtensionAiEndpoint?,
        byokKeys: UserAiKeyConfig
    ): GeneratedAssetItem {
        val (bitmap, provider) = when {
            endpoint != null -> {
                callJsonImageEndpoint(endpoint, prompt, aspectRatio) to "JSON: ${endpoint.name}"
            }
            byokKeys.hasGeminiKey -> {
                callUserByokGeminiImage(
                    apiKey = byokKeys.geminiApiKey.trim(),
                    prompt = prompt,
                    aspectRatio = aspectRatio
                ) to "Your Gemini Key (BYOK)"
            }
            byokKeys.hasOpenAiKey -> {
                callUserByokOpenAiImage(
                    apiKey = byokKeys.openAiApiKey.trim(),
                    baseUrl = byokKeys.customBaseUrl.trim().ifBlank { "https://api.openai.com/v1" },
                    prompt = prompt,
                    aspectRatio = aspectRatio
                ) to "Your OpenAI-Compatible Key (BYOK)"
            }
            else -> {
                throw IllegalStateException(
                    "Paste your own Gemini/OpenAI API key or an AI JSON Image URL in \"User API Keys (BYOK) & AI JSON\" to generate images."
                )
            }
        }

        val outFile = withContext(Dispatchers.IO) {
            val file = File(aiDir, "img_${UUID.randomUUID().toString().take(8)}.png")
            FileOutputStream(file).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            file
        }

        return GeneratedAssetItem(
            id = "ai_img_${UUID.randomUUID().toString().take(8)}",
            type = GeneratedAssetType.IMAGE,
            title = prompt.take(28).ifBlank { "AI Image" },
            prompt = prompt,
            aspectRatio = aspectRatio,
            localFilePath = outFile.absolutePath,
            textContent = null,
            durationMs = 4000L,
            providerName = provider,
            createdAt = System.currentTimeMillis()
        )
    }

    suspend fun generateVoiceTts(
        script: String,
        language: TtsLanguageOption,
        aspectRatio: AspectRatioPreset,
        endpoint: ExtensionAiEndpoint?
    ): GeneratedAssetItem {
        val cleanScript = script.trim()
        if (cleanScript.isBlank()) {
            throw IllegalArgumentException("Enter voiceover text first.")
        }

        val (audioFile, provider) = if (endpoint != null) {
            callJsonAudioEndpoint(endpoint, cleanScript, language) to "JSON: ${endpoint.name}"
        } else {
            synthesizeOfflineTtsWav(cleanScript, language) to "Offline On-Device TTS (${language.label})"
        }

        val durationMs = measureAudioDurationMs(audioFile)
            ?: ((cleanScript.split(Regex("\\s+")).size * 420L).coerceIn(2200L, 30_000L))

        return GeneratedAssetItem(
            id = "ai_tts_${UUID.randomUUID().toString().take(8)}",
            type = GeneratedAssetType.VOICE_TTS,
            title = "Voice: ${cleanScript.take(22)}",
            prompt = cleanScript,
            aspectRatio = aspectRatio,
            localFilePath = audioFile.absolutePath,
            textContent = cleanScript,
            durationMs = durationMs,
            providerName = provider,
            createdAt = System.currentTimeMillis()
        )
    }

    suspend fun generateVideoClip(
        prompt: String,
        aspectRatio: AspectRatioPreset,
        endpoint: ExtensionAiEndpoint?,
        byokKeys: UserAiKeyConfig
    ): GeneratedAssetItem {
        if (endpoint != null) {
            val videoFile = callJsonVideoEndpoint(endpoint, prompt, aspectRatio)
            val durMs = measureAudioDurationMs(videoFile) ?: 5000L
            return GeneratedAssetItem(
                id = "ai_vid_${UUID.randomUUID().toString().take(8)}",
                type = GeneratedAssetType.VIDEO_CLIP,
                title = "Video: ${prompt.take(22)}",
                prompt = prompt,
                aspectRatio = aspectRatio,
                localFilePath = videoFile.absolutePath,
                textContent = null,
                durationMs = durMs,
                providerName = "JSON: ${endpoint.name}",
                createdAt = System.currentTimeMillis()
            )
        }

        if (!byokKeys.hasAnyKey) {
            throw IllegalStateException(
                "Paste your own Gemini/OpenAI API key or an AI JSON Video URL in \"User API Keys (BYOK) & AI JSON\" to generate clips."
            )
        }

        val cinemaPrompt = "Cinematic dynamic video still frame for short-form reel, dramatic lighting, high motion energy: $prompt"
        val generated = generateImage(cinemaPrompt, aspectRatio, endpoint = null, byokKeys = byokKeys)
        return generated.copy(
            id = "ai_vid_${UUID.randomUUID().toString().take(8)}",
            type = GeneratedAssetType.VIDEO_CLIP,
            title = "AI Motion: ${prompt.take(20)}",
            durationMs = 4500L,
            providerName = "${generated.providerName} • Motion"
        )
    }

    private suspend fun callUserByokGeminiText(
        apiKey: String,
        model: String,
        prompt: String
    ): String = withContext(Dispatchers.IO) {
        val safeModel = model.removePrefix("models/").ifBlank { "gemini-2.5-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent?key=$apiKey"
        val payload = JSONObject().put(
            "contents",
            JSONArray().put(
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", prompt))
                )
            )
        )
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gemini BYOK error (${resp.code}): ${extractErrorDetail(raw)}")
            }
            val obj = JSONObject(raw)
            val parts = obj.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val txt = parts.optJSONObject(i)?.optString("text").orEmpty()
                        if (txt.isNotBlank()) append(txt)
                    }
                }
            }.trim()
        }
    }

    private suspend fun callUserByokGeminiImage(
        apiKey: String,
        prompt: String,
        aspectRatio: AspectRatioPreset
    ): Bitmap = withContext(Dispatchers.IO) {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash-exp-image-generation:generateContent?key=$apiKey"
        val ratioPrompt = "$prompt (Aspect ratio: ${aspectRatio.label}, crisp high quality)"
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", ratioPrompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().put("responseModalities", JSONArray().put("TEXT").put("IMAGE"))
            )
        }
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gemini Image BYOK error (${resp.code}): ${extractErrorDetail(raw)}")
            }
            val obj = JSONObject(raw)
            val parts = obj.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            var decoded: Bitmap? = null
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val inline = parts.optJSONObject(i)?.optJSONObject("inlineData")
                    val b64 = inline?.optString("data").orEmpty()
                    if (b64.isNotBlank()) {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (decoded != null) break
                    }
                }
            }
            decoded ?: throw IllegalStateException("Gemini BYOK response did not contain image bytes.")
        }
    }

    private suspend fun callUserByokOpenAiText(
        apiKey: String,
        baseUrl: String,
        model: String,
        prompt: String
    ): String = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val url = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"
        val payload = JSONObject().apply {
            put("model", model)
            put(
                "messages",
                JSONArray().put(
                    JSONObject().put("role", "user").put("content", prompt)
                )
            )
        }
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("OpenAI BYOK error (${resp.code}): ${extractErrorDetail(raw)}")
            }
            val obj = JSONObject(raw)
            obj.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
                .trim()
        }
    }

    private suspend fun callUserByokOpenAiImage(
        apiKey: String,
        baseUrl: String,
        prompt: String,
        aspectRatio: AspectRatioPreset
    ): Bitmap = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val url = if (cleanBase.endsWith("/images/generations")) cleanBase else "$cleanBase/images/generations"
        val sizeStr = when (aspectRatio) {
            AspectRatioPreset.RATIO_16_9 -> "1792x1024"
            AspectRatioPreset.RATIO_1_1 -> "1024x1024"
            else -> "1024x1792"
        }
        val payload = JSONObject().apply {
            put("model", "dall-e-3")
            put("prompt", prompt)
            put("n", 1)
            put("size", sizeStr)
            put("response_format", "b64_json")
        }
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Image BYOK error (${resp.code}): ${extractErrorDetail(raw)}")
            }
            val obj = JSONObject(raw)
            val first = obj.optJSONArray("data")?.optJSONObject(0)
            val b64 = first?.optString("b64_json").orEmpty()
            if (b64.isNotBlank()) {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalStateException("Invalid image bytes returned.")
            }
            val imgUrl = first?.optString("url").orEmpty()
            if (imgUrl.startsWith("http")) {
                httpClient.newCall(Request.Builder().url(imgUrl).build()).execute().use { imgResp ->
                    val bytes = imgResp.body?.bytes() ?: throw IllegalStateException("Empty image download")
                    return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: throw IllegalStateException("Could not decode downloaded image")
                }
            }
            throw IllegalStateException("Image response did not include b64_json or url.")
        }
    }

    private fun extractErrorDetail(raw: String): String {
        val parsed = runCatching {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message").orEmpty()
                .ifBlank { obj.optString("message").orEmpty() }
        }.getOrNull()
        return parsed?.ifBlank { null }?.take(140) ?: raw.take(120).ifBlank { "Request failed" }
    }

    private suspend fun synthesizeOfflineTtsWav(
        script: String,
        language: TtsLanguageOption
    ): File = withContext(Dispatchers.IO) {
        val outFile = File(aiDir, "tts_${UUID.randomUUID().toString().take(8)}.wav")
        val targetLocale = Locale.forLanguageTag(language.localeTag)

        suspendCancellableCoroutine { cont ->
            var ttsRef: TextToSpeech? = null
            val utteranceId = "zuvio_tts_${UUID.randomUUID()}"
            ttsRef = TextToSpeech(context) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    ttsRef?.shutdown()
                    if (cont.isActive) {
                        cont.resumeWith(Result.failure(IllegalStateException("On-device TTS engine unavailable.")))
                    }
                    return@TextToSpeech
                }
                val engine = ttsRef ?: return@TextToSpeech
                val langResult = engine.setLanguage(targetLocale)
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
                engine.setSpeechRate(1.02f)
                engine.setPitch(1.0f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        engine.shutdown()
                        if (cont.isActive) cont.resume(outFile)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        engine.shutdown()
                        if (cont.isActive) cont.resumeWith(Result.failure(IllegalStateException("TTS synthesis failed.")))
                    }
                    override fun onError(id: String?, errorCode: Int) {
                        engine.shutdown()
                        if (cont.isActive) cont.resumeWith(Result.failure(IllegalStateException("TTS error ($errorCode)")))
                    }
                })
                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                }
                val synthCode = engine.synthesizeToFile(script, params, outFile, utteranceId)
                if (synthCode != TextToSpeech.SUCCESS) {
                    engine.shutdown()
                    if (cont.isActive) {
                        cont.resumeWith(Result.failure(IllegalStateException("Could not synthesize WAV file.")))
                    }
                }
            }
            cont.invokeOnCancellation {
                ttsRef?.stop()
                ttsRef?.shutdown()
            }
        }
    }

    private fun measureAudioDurationMs(file: File): Long? {
        if (!file.exists()) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private suspend fun callJsonTextEndpoint(endpoint: ExtensionAiEndpoint, prompt: String): String =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().apply {
                put("prompt", prompt)
                if (endpoint.model.isNotBlank()) put("model", endpoint.model)
            }
            val request = buildEndpointRequest(endpoint, payload)
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("AI JSON endpoint failed (HTTP ${resp.code})")
                }
                val raw = resp.body?.string().orEmpty()
                runCatching {
                    val obj = JSONObject(raw)
                    obj.optString("text")
                        .ifBlank { obj.optString("output") }
                        .ifBlank { obj.optString("content") }
                        .ifBlank {
                            obj.optJSONArray("choices")
                                ?.optJSONObject(0)
                                ?.optJSONObject("message")
                                ?.optString("content")
                                .orEmpty()
                        }
                        .ifBlank { raw }
                }.getOrDefault(raw)
            }
        }

    private suspend fun callJsonImageEndpoint(
        endpoint: ExtensionAiEndpoint,
        prompt: String,
        aspectRatio: AspectRatioPreset
    ): Bitmap = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("prompt", prompt)
            put("aspect_ratio", aspectRatio.label)
            if (endpoint.model.isNotBlank()) put("model", endpoint.model)
        }
        val request = buildEndpointRequest(endpoint, payload)
        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Image JSON endpoint failed (HTTP ${resp.code})")
            }
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            if (contentType.startsWith("image/")) {
                val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty image response")
                return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalStateException("Could not decode image bytes")
            }
            val raw = resp.body?.string().orEmpty()
            val obj = JSONObject(raw)
            val b64 = obj.optString("image_base64")
                .ifBlank { obj.optString("b64_json") }
                .ifBlank { obj.optJSONArray("data")?.optJSONObject(0)?.optString("b64_json").orEmpty() }
            if (b64.isNotBlank()) {
                val clean = b64.substringAfter("base64,", b64)
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalStateException("Invalid base64 image returned")
            }
            val imgUrl = obj.optString("image_url")
                .ifBlank { obj.optString("url") }
                .ifBlank { obj.optJSONArray("data")?.optJSONObject(0)?.optString("url").orEmpty() }
            if (imgUrl.startsWith("http")) {
                httpClient.newCall(Request.Builder().url(imgUrl).build()).execute().use { imgResp ->
                    val bytes = imgResp.body?.bytes() ?: throw IllegalStateException("Empty image download")
                    return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: throw IllegalStateException("Could not decode downloaded image")
                }
            }
            throw IllegalStateException("AI JSON response did not include image bytes, image_base64, or image_url.")
        }
    }

    private suspend fun callJsonAudioEndpoint(
        endpoint: ExtensionAiEndpoint,
        script: String,
        language: TtsLanguageOption
    ): File = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("text", script)
            put("prompt", script)
            put("language", language.localeTag)
            if (endpoint.model.isNotBlank()) put("model", endpoint.model)
        }
        val request = buildEndpointRequest(endpoint, payload)
        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Voice JSON endpoint failed (HTTP ${resp.code})")
            }
            val outFile = File(aiDir, "ext_tts_${UUID.randomUUID().toString().take(8)}.mp3")
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            if (contentType.startsWith("audio/") || contentType.contains("octet-stream")) {
                outFile.writeBytes(resp.body?.bytes() ?: throw IllegalStateException("Empty audio response"))
                return@withContext outFile
            }
            val obj = JSONObject(resp.body?.string().orEmpty())
            val b64 = obj.optString("audio_base64").ifBlank { obj.optString("b64_audio") }
            if (b64.isNotBlank()) {
                outFile.writeBytes(Base64.decode(b64.substringAfter("base64,", b64), Base64.DEFAULT))
                return@withContext outFile
            }
            val audioUrl = obj.optString("audio_url").ifBlank { obj.optString("url") }
            if (audioUrl.startsWith("http")) {
                httpClient.newCall(Request.Builder().url(audioUrl).build()).execute().use { dl ->
                    outFile.writeBytes(dl.body?.bytes() ?: throw IllegalStateException("Empty audio download"))
                    return@withContext outFile
                }
            }
            throw IllegalStateException("Voice JSON response did not return audio data or audio_url.")
        }
    }

    private suspend fun callJsonVideoEndpoint(
        endpoint: ExtensionAiEndpoint,
        prompt: String,
        aspectRatio: AspectRatioPreset
    ): File = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("prompt", prompt)
            put("aspect_ratio", aspectRatio.label)
            if (endpoint.model.isNotBlank()) put("model", endpoint.model)
        }
        val request = buildEndpointRequest(endpoint, payload)
        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Video JSON endpoint failed (HTTP ${resp.code})")
            }
            val outFile = File(aiDir, "ext_vid_${UUID.randomUUID().toString().take(8)}.mp4")
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            if (contentType.startsWith("video/")) {
                outFile.writeBytes(resp.body?.bytes() ?: throw IllegalStateException("Empty video response"))
                return@withContext outFile
            }
            val obj = JSONObject(resp.body?.string().orEmpty())
            val videoUrl = obj.optString("video_url").ifBlank { obj.optString("url") }
            if (videoUrl.startsWith("http")) {
                httpClient.newCall(Request.Builder().url(videoUrl).build()).execute().use { dl ->
                    outFile.writeBytes(dl.body?.bytes() ?: throw IllegalStateException("Empty video download"))
                    return@withContext outFile
                }
            }
            throw IllegalStateException("Video JSON response did not return MP4 bytes or video_url.")
        }
    }

    private fun buildEndpointRequest(
        endpoint: ExtensionAiEndpoint,
        payload: JSONObject
    ): Request {
        val builder = Request.Builder()
            .url(endpoint.url)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (endpoint.apiKey.isNotBlank()) {
            val headerName = endpoint.apiKeyHeader.ifBlank { "Authorization" }
            val headerValue = if (headerName.equals("Authorization", true) && !endpoint.apiKey.startsWith("Bearer ", true)) {
                "Bearer ${endpoint.apiKey}"
            } else {
                endpoint.apiKey
            }
            builder.header(headerName, headerValue)
        }
        return builder.build()
    }
}
