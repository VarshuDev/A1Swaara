package com.varshudev.a1swaara.reviews

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenReviewsPromptManagerTest {
    @Test
    fun `dialog waits until second launch and respects snooze and completion`() {
        val now = 1_000_000_000L

        assertFalse(
            OpenReviewsPromptManager.shouldShowDialogForState(
                launchCount = 1,
                snoozedUntilMs = 0L,
                completed = false,
                nowMs = now
            )
        )

        assertTrue(
            OpenReviewsPromptManager.shouldShowDialogForState(
                launchCount = 2,
                snoozedUntilMs = 0L,
                completed = false,
                nowMs = now
            )
        )

        assertFalse(
            OpenReviewsPromptManager.shouldShowDialogForState(
                launchCount = 4,
                snoozedUntilMs = now + 60_000L,
                completed = false,
                nowMs = now
            )
        )

        assertTrue(
            OpenReviewsPromptManager.shouldShowDialogForState(
                launchCount = 4,
                snoozedUntilMs = now - 1L,
                completed = false,
                nowMs = now
            )
        )

        assertFalse(
            OpenReviewsPromptManager.shouldShowDialogForState(
                launchCount = 10,
                snoozedUntilMs = 0L,
                completed = true,
                nowMs = now
            )
        )
    }

    @Test
    fun `home banner hides when dismissed or completed`() {
        assertTrue(OpenReviewsPromptManager.shouldShowHomeBannerForState(completed = false, bannerDismissed = false))
        assertFalse(OpenReviewsPromptManager.shouldShowHomeBannerForState(completed = false, bannerDismissed = true))
        assertFalse(OpenReviewsPromptManager.shouldShowHomeBannerForState(completed = true, bannerDismissed = false))
        assertFalse(OpenReviewsPromptManager.shouldShowHomeBannerForState(completed = true, bannerDismissed = true))
    }
}
