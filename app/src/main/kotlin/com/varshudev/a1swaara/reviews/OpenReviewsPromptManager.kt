package com.varshudev.a1swaara.reviews

import android.content.SharedPreferences

object OpenReviewsPromptManager {
    private const val KEY_LAUNCH_COUNT = "openreviews_launch_count"
    private const val KEY_SNOOZED_UNTIL_MS = "openreviews_prompt_snoozed_until_ms"
    private const val KEY_COMPLETED = "openreviews_prompt_completed"
    private const val KEY_BANNER_DISMISSED = "openreviews_banner_dismissed"

    const val MIN_LAUNCHES_FOR_DIALOG = 2
    const val SNOOZE_DURATION_MS = 3L * 24L * 60L * 60L * 1000L

    @Volatile
    private var countedThisProcess = false

    fun recordSessionStart(prefs: SharedPreferences): Int {
        val current = prefs.getInt(KEY_LAUNCH_COUNT, 0)
        if (countedThisProcess) return current
        countedThisProcess = true
        val next = current + 1
        prefs.edit().putInt(KEY_LAUNCH_COUNT, next).apply()
        return next
    }

    fun shouldShowDialog(
        prefs: SharedPreferences,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = shouldShowDialogForState(
        launchCount = prefs.getInt(KEY_LAUNCH_COUNT, 0),
        snoozedUntilMs = prefs.getLong(KEY_SNOOZED_UNTIL_MS, 0L),
        completed = prefs.getBoolean(KEY_COMPLETED, false),
        nowMs = nowMs
    )

    fun shouldShowHomeBanner(prefs: SharedPreferences): Boolean = shouldShowHomeBannerForState(
        completed = prefs.getBoolean(KEY_COMPLETED, false),
        bannerDismissed = prefs.getBoolean(KEY_BANNER_DISMISSED, false)
    )

    fun snoozeDialog(prefs: SharedPreferences, nowMs: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_SNOOZED_UNTIL_MS, nowMs + SNOOZE_DURATION_MS).apply()
    }

    fun markCompleted(prefs: SharedPreferences) {
        prefs.edit()
            .putBoolean(KEY_COMPLETED, true)
            .putBoolean(KEY_BANNER_DISMISSED, true)
            .apply()
    }

    fun dismissBanner(prefs: SharedPreferences) {
        prefs.edit().putBoolean(KEY_BANNER_DISMISSED, true).apply()
    }

    internal fun shouldShowDialogForState(
        launchCount: Int,
        snoozedUntilMs: Long,
        completed: Boolean,
        nowMs: Long
    ): Boolean {
        if (completed) return false
        if (launchCount < MIN_LAUNCHES_FOR_DIALOG) return false
        if (nowMs < snoozedUntilMs) return false
        return true
    }

    internal fun shouldShowHomeBannerForState(
        completed: Boolean,
        bannerDismissed: Boolean
    ): Boolean = !completed && !bannerDismissed

    internal fun resetProcessFlagForTest() {
        countedThisProcess = false
    }
}
