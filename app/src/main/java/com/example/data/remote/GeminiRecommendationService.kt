package com.example.data.remote

import com.example.data.local.DismissedRecommendationEntity
import com.example.data.local.MediaEntity
import com.example.data.local.UserStatus
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GeminiModelOption(
    val id: String,
    val label: String,
    val tierBadge: String
)

data class GeminiRecommendationPick(
    @SerializedName("title") val title: String = "",
    @SerializedName("year") val year: Int? = null,
    @SerializedName("media_type") val mediaType: String = "movie",
    @SerializedName("reason") val reason: String = ""
)

data class GeminiRecommendationsResponse(
    @SerializedName("taste_summary") val tasteSummary: String = "",
    @SerializedName("picks") val picks: List<GeminiRecommendationPick> = emptyList()
)

class GeminiRecommendationService {
    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(24, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val INTERACTIONS_URL = "https://generativelanguage.googleapis.com/v1beta/interactions"

        val SUPPORTED_MODELS = listOf(
            GeminiModelOption("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Fast • Default"),
            GeminiModelOption("gemini-3.8-flash", "Gemini 3.8 Flash", "Free Tier"),
            GeminiModelOption("gemini-4-hydrogen", "Gemini 4 Hydrogen", "Free Tier • Deep"),
            GeminiModelOption("gemini-4-neon", "Gemini 4 Neon", "Paid Tier")
        )

        val MOOD_PRESETS = listOf(
            "Dark serious thrillers",
            "Prestige crime dramas",
            "Mind-bending sci-fi films",
            "Critically acclaimed hidden gems",
            "Mature psychological anime"
        )

        /**
         * Extracts the model's final text payload from an Interactions API REST response.
         * Prefers the current `steps` array (`type == "model_output"` -> `content` -> `type == "text"`),
         * with a defensive fallback for any `outputs` shape.
         */
        fun extractTextFromInteractionsResponse(responseBody: String): String {
            val root = JsonParser.parseString(responseBody).asJsonObject
            val steps = root.getAsJsonArray("steps")
            if (steps != null && steps.size() > 0) {
                val sb = StringBuilder()
                for (i in steps.size() - 1 downTo 0) {
                    val step = steps.get(i).takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    val stepType = step.get("type")?.takeIf { !it.isJsonNull }?.asString
                    if (stepType == "model_output") {
                        val content = step.getAsJsonArray("content")
                        if (content != null) {
                            for (c in content) {
                                val block = c.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                                if (block.get("type")?.asString == "text") {
                                    val txt = block.get("text")?.takeIf { !it.isJsonNull }?.asString
                                    if (!txt.isNullOrBlank()) {
                                        sb.append(txt)
                                    }
                                }
                            }
                        }
                        if (sb.isNotEmpty()) return sb.toString().trim()
                    }
                }
            }

            // Fallback if any proxy returns outputs array
            val outputs = root.getAsJsonArray("outputs")
            if (outputs != null && outputs.size() > 0) {
                val last = outputs.get(outputs.size() - 1).asJsonObject
                val txt = last.get("text")?.takeIf { !it.isJsonNull }?.asString
                if (!txt.isNullOrBlank()) return txt.trim()
            }

            throw IOException("Gemini API returned an empty response payload.")
        }

        fun parseRecommendationsJson(rawJson: String): GeminiRecommendationsResponse {
            var cleaned = rawJson
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val firstBrace = cleaned.indexOf('{')
            val lastBrace = cleaned.lastIndexOf('}')
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                cleaned = cleaned.substring(firstBrace, lastBrace + 1)
            }
            val parsed = Gson().fromJson(cleaned, GeminiRecommendationsResponse::class.java)
                ?: throw IOException("Could not parse Gemini recommendations JSON.")
            val safePicks = parsed.picks.orEmpty()
                .filter { it.title.isNotBlank() }
                .map { pick ->
                    val normalizedType = if (pick.mediaType.equals("tv", ignoreCase = true) ||
                        pick.mediaType.equals("series", ignoreCase = true) ||
                        pick.mediaType.equals("anime", ignoreCase = true)
                    ) "tv" else "movie"
                    pick.copy(
                        title = pick.title.trim(),
                        mediaType = normalizedType,
                        reason = pick.reason.trim()
                    )
                }
            return GeminiRecommendationsResponse(
                tasteSummary = parsed.tasteSummary.orEmpty().trim(),
                picks = safePicks
            )
        }
    }

    fun buildTasteProfilePrompt(
        libraryItems: List<MediaEntity>,
        dismissedItems: List<DismissedRecommendationEntity>,
        moodPrompt: String,
        targetCount: Int = 18
    ): String {
        val topRated = libraryItems
            .filter { it.userRating >= 7.5f && it.parsedUserStatus != UserStatus.DROPPED }
            .sortedByDescending { it.userRating }
            .take(35)

        val completedMovies = libraryItems
            .filter { it.isMovie && it.parsedUserStatus == UserStatus.COMPLETED && it.userRating < 7.5f }
            .sortedByDescending { it.lastUpdated }
            .take(25)

        val activeAndCompletedShows = libraryItems
            .filter { !it.isMovie && (it.parsedUserStatus == UserStatus.WATCHING || it.parsedUserStatus == UserStatus.COMPLETED) && it.userRating < 7.5f }
            .sortedByDescending { it.lastUpdated }
            .take(25)

        val dropped = libraryItems
            .filter { it.parsedUserStatus == UserStatus.DROPPED || (it.userRating in 0.5f..5.0f) }
            .take(15)

        val notesHighlights = libraryItems
            .filter { it.userNotes.isNotBlank() }
            .take(10)

        val allTrackedTitles = libraryItems.map { "${it.title} (${it.releaseDate.take(4)})" }.take(180)
        val dismissedTitles = dismissedItems.map { it.title }.filter { it.isNotBlank() }.take(40)

        return buildString {
            appendLine("You are an expert film, prestige television, and anime curator advising a discerning viewer.")
            appendLine("Recommend exactly $targetCount DISTINCT, RELEASED, high-quality movies and/or TV series/anime tailored tightly to the user's real taste.")
            appendLine("Strictly avoid: kids cartoons, variety/talk/late-night shows (e.g. SNL), documentaries unless specifically asked, unreleased future titles, and anything already in the user's library or dismissed list.")
            appendLine("Prefer acclaimed, well-crafted, mature/serious storytelling when the user's request or history leans that way. Return real exact TMDB English titles and accurate release years.")
            appendLine()

            if (moodPrompt.isNotBlank()) {
                appendLine("USER REQUEST / CURRENT MOOD: \"${moodPrompt.trim()}\"")
                appendLine()
            }

            if (topRated.isNotEmpty()) {
                appendLine("FAVORITE HIGHLY RATED TITLES:")
                topRated.forEach { item ->
                    val kind = if (item.isMovie) "Movie" else item.parsedMediaType.displayName
                    appendLine("- ${item.title} (${item.releaseDate.take(4)}, $kind) — ${String.format(Locale.US, "%.1f", item.userRating)}/10 [${item.genres}]")
                }
                appendLine()
            }

            if (completedMovies.isNotEmpty()) {
                appendLine("RECENTLY COMPLETED MOVIES:")
                appendLine(completedMovies.joinToString("; ") { "${it.title} (${it.releaseDate.take(4)})" })
                appendLine()
            }

            if (activeAndCompletedShows.isNotEmpty()) {
                appendLine("ACTIVE & COMPLETED SERIES/ANIME:")
                appendLine(activeAndCompletedShows.joinToString("; ") { "${it.title} (${it.releaseDate.take(4)})" })
                appendLine()
            }

            if (notesHighlights.isNotEmpty()) {
                appendLine("USER PERSONAL NOTES (taste signals):")
                notesHighlights.forEach { item ->
                    appendLine("- ${item.title}: \"${item.userNotes.replace("\n", " ").take(120)}\"")
                }
                appendLine()
            }

            if (dropped.isNotEmpty()) {
                appendLine("DROPPED / LOW-RATED (AVOID SIMILAR TONES):")
                appendLine(dropped.joinToString("; ") { "${it.title} (${it.userRating}/10)" })
                appendLine()
            }

            if (dismissedTitles.isNotEmpty()) {
                appendLine("DISMISSED BY USER (DO NOT SUGGEST):")
                appendLine(dismissedTitles.joinToString("; "))
                appendLine()
            }

            if (allTrackedTitles.isNotEmpty()) {
                appendLine("ALREADY IN LIBRARY (DO NOT SUGGEST):")
                appendLine(allTrackedTitles.joinToString("; "))
            }
        }
    }

    suspend fun requestRecommendations(
        apiKey: String,
        model: String,
        libraryItems: List<MediaEntity>,
        dismissedItems: List<DismissedRecommendationEntity>,
        moodPrompt: String = ""
    ): Result<GeminiRecommendationsResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw IllegalStateException("Gemini API Key is missing. Add it in Settings or .env.")
            }
            val primaryModel = model.trim().ifBlank { "gemini-3.5-flash-lite" }
            val prompt = buildTasteProfilePrompt(
                libraryItems = libraryItems,
                dismissedItems = dismissedItems,
                moodPrompt = moodPrompt
            )
            val schema = JsonObject().apply {
                addProperty("type", "object")
                add("properties", JsonObject().apply {
                    add("taste_summary", JsonObject().apply {
                        addProperty("type", "string")
                        addProperty("description", "A concise 1-sentence summary of the user's taste profile or mood match.")
                    })
                    add("picks", JsonObject().apply {
                        addProperty("type", "array")
                        add("items", JsonObject().apply {
                            addProperty("type", "object")
                            add("properties", JsonObject().apply {
                                add("title", JsonObject().apply { addProperty("type", "string") })
                                add("year", JsonObject().apply { addProperty("type", "integer") })
                                add("media_type", JsonObject().apply {
                                    addProperty("type", "string")
                                    add("enum", JsonArray().apply { add("movie"); add("tv") })
                                })
                                add("reason", JsonObject().apply {
                                    addProperty("type", "string")
                                    addProperty("description", "1 crisp sentence explaining why this matches the user's taste.")
                                })
                            })
                            add("required", JsonArray().apply {
                                add("title"); add("media_type"); add("reason")
                            })
                        })
                    })
                })
                add("required", JsonArray().apply { add("taste_summary"); add("picks") })
            }
            val fallbackModels = buildList {
                add(primaryModel)
                listOf("gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.1-flash-lite")
                    .forEach { if (!contains(it)) add(it) }
            }

            var lastError: Throwable? = null
            for ((idx, candidateModel) in fallbackModels.withIndex()) {
                val attempt = runCatching {
                    executeRecommendationCall(
                        cleanKey = cleanKey,
                        selectedModel = candidateModel,
                        prompt = prompt,
                        schema = schema
                    )
                }
                if (attempt.isSuccess) {
                    val res = attempt.getOrThrow()
                    return@runCatching if (idx > 0 && res.tasteSummary.isNotBlank()) {
                        res.copy(tasteSummary = "${res.tasteSummary} (via $candidateModel)")
                    } else {
                        res
                    }
                }
                val err = attempt.exceptionOrNull()!!
                lastError = err
                if (!isRetryableOverloadError(err)) {
                    throw err
                }
            }
            throw lastError ?: IOException("Gemini API is currently busy. Please retry in a moment.")
        }
    }

    private fun isRetryableOverloadError(err: Throwable): Boolean {
        val msg = (err.message ?: "").lowercase(Locale.US)
        return msg.contains("(503)") ||
            msg.contains("(429)") ||
            msg.contains("(500)") ||
            msg.contains("high demand") ||
            msg.contains("overloaded") ||
            msg.contains("unavailable") ||
            msg.contains("resource_exhausted") ||
            msg.contains("timeout") ||
            err is java.net.SocketTimeoutException
    }

    private fun executeRecommendationCall(
        cleanKey: String,
        selectedModel: String,
        prompt: String,
        schema: JsonObject
    ): GeminiRecommendationsResponse {
        val thinkingLevel = if (selectedModel.contains("flash-lite", ignoreCase = true)) "minimal" else "low"
        val payload = JsonObject().apply {
            addProperty("model", selectedModel)
            addProperty("store", false)
            addProperty("input", prompt)
            add("generation_config", JsonObject().apply {
                addProperty("thinking_level", thinkingLevel)
            })
            add("response_format", JsonObject().apply {
                addProperty("type", "text")
                addProperty("mime_type", "application/json")
                add("schema", schema)
            })
        }

        val request = Request.Builder()
            .url(INTERACTIONS_URL)
            .addHeader("x-goog-api-key", cleanKey)
            .addHeader("Content-Type", "application/json")
            .post(gson.toJson(payload).toRequestBody(jsonMediaType))
            .build()

        return httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Gemini API error (${response.code}): ${extractApiErrorMessage(body)}")
            }
            val text = extractTextFromInteractionsResponse(body)
            parseRecommendationsJson(text)
        }
    }

    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw IllegalStateException("Enter a Gemini API Key first.")
            }
            val selectedModel = model.trim().ifBlank { "gemini-4-hydrogen" }
            val start = System.currentTimeMillis()
            val thinkingLevel = if (selectedModel.contains("flash-lite", ignoreCase = true)) "minimal" else "low"
            val payload = JsonObject().apply {
                addProperty("model", selectedModel)
                addProperty("store", false)
                addProperty("input", "Reply with OK only.")
                add("generation_config", JsonObject().apply {
                    addProperty("thinking_level", thinkingLevel)
                })
            }
            val request = Request.Builder()
                .url(INTERACTIONS_URL)
                .addHeader("x-goog-api-key", cleanKey)
                .addHeader("Content-Type", "application/json")
                .post(gson.toJson(payload).toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${extractApiErrorMessage(body)}")
                }
                val elapsed = System.currentTimeMillis() - start
                "Connected to $selectedModel (${elapsed}ms)"
            }
        }
    }

    private fun extractApiErrorMessage(rawBody: String): String {
        if (rawBody.isBlank()) return "Empty response"
        return runCatching {
            val obj = JsonParser.parseString(rawBody).asJsonObject
            val err = obj.getAsJsonObject("error")
            err?.get("message")?.asString?.take(220) ?: rawBody.take(180)
        }.getOrDefault(rawBody.take(180))
    }
}
