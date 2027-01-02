package com.varshudev.a1swaara.reviews

import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

data class OpenReviewsProject(
    val name: String,
    val slug: String,
    val description: String,
    val repoUrl: String?,
    val websiteUrl: String?
)

data class OpenReviewsStats(
    val averageRating: Double,
    val totalReviews: Int,
    val recommendPercent: Int,
    val topTags: List<String>
)

data class OpenReviewsSummary(
    val project: OpenReviewsProject,
    val stats: OpenReviewsStats
)

data class OpenReviewsItem(
    val id: String,
    val authorName: String,
    val authorUsername: String?,
    val authorAvatar: String?,
    val rating: Int,
    val tags: List<String>,
    val comment: String,
    val createdAt: String
)

data class OpenReviewsPage(
    val slug: String,
    val total: Int,
    val limit: Int,
    val offset: Int,
    val reviews: List<OpenReviewsItem>
)

object OpenReviewsClient {
    const val BASE_URL = "https://openreviews-nu.vercel.app"
    const val DEFAULT_SLUG = "a1swaara"

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun reviewPageUrl(slug: String = DEFAULT_SLUG, rating: Int? = null): String {
        val base = "$BASE_URL/r/$slug"
        return if (rating != null && rating in 1..5) "$base?rating=$rating" else base
    }

    suspend fun fetchSummary(slug: String = DEFAULT_SLUG): Result<OpenReviewsSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = executeGet("$BASE_URL/api/v1/projects/$slug/summary")
                parseSummaryJson(body)
            }
        }

    suspend fun fetchReviews(
        slug: String = DEFAULT_SLUG,
        limit: Int = 10,
        offset: Int = 0
    ): Result<OpenReviewsPage> = withContext(Dispatchers.IO) {
        runCatching {
            val safeLimit = limit.coerceIn(1, 50)
            val safeOffset = offset.coerceAtLeast(0)
            val body = executeGet("$BASE_URL/api/v1/projects/$slug/reviews?limit=$safeLimit&offset=$safeOffset")
            parseReviewsJson(body)
        }
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "A1Swaara-Android")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("OpenReviews HTTP ${response.code}")
            }
            return response.body.string()
        }
    }

    internal fun parseSummaryJson(raw: String): OpenReviewsSummary {
        val root = JsonParser.`object`().from(raw)
        val projObj = root.getObject("project") ?: JsonObject()
        val statsObj = root.getObject("stats") ?: JsonObject()

        val tagsArray = statsObj.getArray("top_tags")
        val topTags = buildList {
            if (tagsArray != null) {
                for (i in 0 until tagsArray.size) {
                    val tag = tagsArray.getString(i, "").orEmpty().trim()
                    if (tag.isNotEmpty()) add(tag)
                }
            }
        }

        return OpenReviewsSummary(
            project = OpenReviewsProject(
                name = projObj.getString("name", "A1Swaara").orEmpty().ifBlank { "A1Swaara" },
                slug = projObj.getString("slug", DEFAULT_SLUG).orEmpty().ifBlank { DEFAULT_SLUG },
                description = projObj.getString("description", "").orEmpty(),
                repoUrl = projObj.optNullableString("repo_url"),
                websiteUrl = projObj.optNullableString("website_url")
            ),
            stats = OpenReviewsStats(
                averageRating = statsObj.getDouble("average_rating", 0.0).let { if (it.isNaN()) 0.0 else it },
                totalReviews = statsObj.getInt("total_reviews", 0).coerceAtLeast(0),
                recommendPercent = statsObj.getInt("recommend_percent", 0).coerceIn(0, 100),
                topTags = topTags
            )
        )
    }

    internal fun parseReviewsJson(raw: String): OpenReviewsPage {
        val root = JsonParser.`object`().from(raw)
        val arr = root.getArray("reviews")
        val items = buildList {
            if (arr != null) {
                for (i in 0 until arr.size) {
                    val obj = arr.getObject(i) ?: continue
                    val tagArr = obj.getArray("tags")
                    val tags = buildList {
                        if (tagArr != null) {
                            for (j in 0 until tagArr.size) {
                                val t = tagArr.getString(j, "").orEmpty().trim()
                                if (t.isNotEmpty()) add(t)
                            }
                        }
                    }
                    add(
                        OpenReviewsItem(
                            id = obj.getString("id", "").orEmpty(),
                            authorName = obj.getString("author_name", "Anonymous").orEmpty().ifBlank { "Anonymous" },
                            authorUsername = obj.optNullableString("author_username"),
                            authorAvatar = obj.optNullableString("author_avatar"),
                            rating = obj.getInt("rating", 0).coerceIn(0, 5),
                            tags = tags,
                            comment = obj.getString("comment", "").orEmpty(),
                            createdAt = obj.getString("created_at", "").orEmpty()
                        )
                    )
                }
            }
        }
        return OpenReviewsPage(
            slug = root.getString("slug", DEFAULT_SLUG).orEmpty().ifBlank { DEFAULT_SLUG },
            total = root.getInt("total", items.size).coerceAtLeast(0),
            limit = root.getInt("limit", 10),
            offset = root.getInt("offset", 0),
            reviews = items
        )
    }

    private fun JsonObject.optNullableString(key: String): String? {
        val value = get(key) as? String ?: return null
        return value.takeIf { it.isNotBlank() && it != "null" }
    }
}
