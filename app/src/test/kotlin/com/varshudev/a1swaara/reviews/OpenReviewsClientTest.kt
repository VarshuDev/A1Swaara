package com.varshudev.a1swaara.reviews

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenReviewsClientTest {

    @Test
    fun `parses populated summary response from llms spec`() {
        val raw = """
            {
              "project": {
                "name": "oss-toolkit/core",
                "slug": "demo",
                "description": "Lightweight TypeScript utilities.",
                "repo_url": "https://github.com/oss-toolkit/core",
                "website_url": "https://example.com/oss-toolkit"
              },
              "stats": {
                "average_rating": 4.87,
                "total_reviews": 1242,
                "recommend_percent": 96,
                "top_tags": ["Reliable", "Fast", "Great Docs"]
              }
            }
        """.trimIndent()

        val summary = OpenReviewsClient.parseSummaryJson(raw)
        assertEquals("oss-toolkit/core", summary.project.name)
        assertEquals("demo", summary.project.slug)
        assertEquals("https://example.com/oss-toolkit", summary.project.websiteUrl)
        assertEquals(4.87, summary.stats.averageRating, 0.001)
        assertEquals(1242, summary.stats.totalReviews)
        assertEquals(96, summary.stats.recommendPercent)
        assertEquals(listOf("Reliable", "Fast", "Great Docs"), summary.stats.topTags)
    }

    @Test
    fun `parses empty live a1swaara summary and reviews responses`() {
        val summaryRaw = """
            {
              "project": {
                "name": "A1Swaara",
                "slug": "a1swaara",
                "description": "Music app",
                "repo_url": "https://github.com/VarshuDev/A1Swaara",
                "website_url": null
              },
              "stats": {
                "average_rating": 0,
                "total_reviews": 0,
                "recommend_percent": 0,
                "top_tags": []
              }
            }
        """.trimIndent()
        val summary = OpenReviewsClient.parseSummaryJson(summaryRaw)
        assertEquals("a1swaara", summary.project.slug)
        assertNull(summary.project.websiteUrl)
        assertEquals(0, summary.stats.totalReviews)
        assertTrue(summary.stats.topTags.isEmpty())

        val reviewsRaw = """
            {
              "slug": "a1swaara",
              "total": 0,
              "limit": 10,
              "offset": 0,
              "reviews": []
            }
        """.trimIndent()
        val page = OpenReviewsClient.parseReviewsJson(reviewsRaw)
        assertEquals("a1swaara", page.slug)
        assertEquals(0, page.total)
        assertTrue(page.reviews.isEmpty())
    }

    @Test
    fun `parses paginated reviews and builds review page URL`() {
        val raw = """
            {
              "slug": "demo",
              "total": 42,
              "limit": 10,
              "offset": 0,
              "reviews": [
                {
                  "id": "00000000-0000-4000-8000-000000000001",
                  "author_name": "Dan Morales",
                  "author_username": "dan_codes",
                  "author_avatar": null,
                  "rating": 5,
                  "tags": ["Easy Setup", "Fast"],
                  "comment": "Solved our setup pain in 5 minutes!",
                  "created_at": "2026-12-28T16:40:00.000Z"
                }
              ]
            }
        """.trimIndent()

        val page = OpenReviewsClient.parseReviewsJson(raw)
        assertEquals(42, page.total)
        assertEquals(1, page.reviews.size)
        val item = page.reviews.first()
        assertEquals("Dan Morales", item.authorName)
        assertEquals("dan_codes", item.authorUsername)
        assertNull(item.authorAvatar)
        assertEquals(5, item.rating)
        assertEquals(listOf("Easy Setup", "Fast"), item.tags)

        assertEquals("https://openreviews-nu.vercel.app/r/a1swaara", OpenReviewsClient.reviewPageUrl())
        assertEquals("https://openreviews-nu.vercel.app/r/a1swaara?rating=5", OpenReviewsClient.reviewPageUrl("a1swaara", 5))
    }
}
