package com.varshudev.a1swaara.cloud

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwaaraRemoteConfigUiTest {

    @Test fun invalidJsonFallsBackSafelyToDefaults() {
        val cfg = SwaaraRemoteConfig.parseFrontendUiConfig("{broken json")
        assertEquals(0, cfg.patchVersion)
        assertTrue(cfg.showSpotlightCarousel)
        assertTrue(cfg.showHolidayCard)
        assertEquals(SwaaraFrontendUiConfig.DEFAULT_HOME_SECTION_ORDER, cfg.sectionOrder)
        assertNull(cfg.promoCard)
        assertTrue(cfg.customMixes.isEmpty())
    }

    @Test fun parsesPromoCardCustomOrderAndMixes() {
        val raw = """
            {
              "patchVersion": 4,
              "homeBadgeText": "WINTER STAGE",
              "greetingTemplate": "Hey {name}",
              "accentPrimaryHex": "#20CFFF",
              "showHolidayCard": false,
              "forceShowWrapBanner": true,
              "promoCard": {
                "enabled": true,
                "id": "winter_drop",
                "badge": "NEW DROP",
                "title": "Midnight Acoustic",
                "subtitle": "Handpicked 320 kbps",
                "ctaText": "Listen",
                "accentColorHex": "#8B35FF",
                "actionType": "search",
                "actionValue": "midnight acoustic"
              },
              "sectionOrder": ["trending", "trending", "jump_back_in", "top_artists"],
              "customMixes": [
                {
                  "id": "rainy",
                  "title": "Rainy Drive",
                  "description": "Calm melodies",
                  "query": "rainy drive songs",
                  "primaryColorHex": "#143642",
                  "secondaryColorHex": "#20CFFF"
                }
              ]
            }
        """.trimIndent()

        val cfg = SwaaraRemoteConfig.parseFrontendUiConfig(raw)
        assertEquals(4, cfg.patchVersion)
        assertEquals("WINTER STAGE", cfg.homeBadgeText)
        assertEquals("Hey {name}", cfg.greetingTemplate)
        assertEquals("#20CFFF", cfg.accentPrimaryHex)
        assertFalse(cfg.showHolidayCard)
        assertTrue(cfg.forceShowWrapBanner)
        assertEquals(listOf("trending", "jump_back_in", "top_artists"), cfg.sectionOrder)

        assertNotNull(cfg.promoCard)
        assertEquals("winter_drop", cfg.promoCard?.id)
        assertEquals("Midnight Acoustic", cfg.promoCard?.title)
        assertEquals("search", cfg.promoCard?.actionType)

        assertEquals(1, cfg.customMixes.size)
        assertEquals("Rainy Drive", cfg.customMixes[0].title)
    }

    @Test fun disabledPromoCardIsOmitted() {
        val raw = """{"promoCard": {"enabled": false, "title": "Hidden"}}"""
        val cfg = SwaaraRemoteConfig.parseFrontendUiConfig(raw)
        assertNull(cfg.promoCard)
    }

    @Test fun parsesHexColorsAndFallsBackCleanly() {
        val fallback = Color(0xFFFF2DAA)
        assertEquals(Color(0xFF20CFFF), SwaaraRemoteConfig.parseHexColorOrDefault("#20CFFF", fallback))
        assertEquals(Color(0x8020CFFF), SwaaraRemoteConfig.parseHexColorOrDefault("8020CFFF", fallback))
        assertEquals(fallback, SwaaraRemoteConfig.parseHexColorOrDefault("not-a-color", fallback))
        assertEquals(fallback, SwaaraRemoteConfig.parseHexColorOrDefault(null, fallback))
    }
}
