package com.kirill.musiclibrary

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented navigation smoke tests. They make no network calls: a minimal catalogue is
 * seeded into the app's cache before the activity launches, so the app is in the Ready state.
 *
 * Require a device/emulator: `./gradlew :app:connectedDebugAndroidTest` (not part of pre-commit).
 */
@RunWith(AndroidJUnit4::class)
class AppNavigationTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeRendersAndListsArtists() {
        rule.onNodeWithText("Your offline catalogue").assertIsDisplayed()
        rule.onNodeWithText("Artists").performClick()
        // Any artist row renders an "N albums" label; content-independent.
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasText("albums", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun opensUsbDestination() {
        rule.onNodeWithText("On USB").performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("On USB").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun opensSettings() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("Dynamic colour").assertIsDisplayed()
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun seedCatalogueCache() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val dir = File(context.filesDir, "catalogue").apply { mkdirs() }
            File(dir, "library.json").writeText(FIXTURE_LIBRARY, Charsets.UTF_8)
            File(dir, "lyrics.json").writeText("{}", Charsets.UTF_8)
        }

        private const val FIXTURE_LIBRARY =
            """{"schemaVersion":1,"generatedAt":"2026-12-04T00:00:00Z","sourceHash":"sha256:test",""" +
                """"counts":{"artists":1,"albums":1,"discs":1,"tracks":1,"lyrics":0,"covers":0,""" +
                """"durationSeconds":1.0},"artists":[{"id":"test-artist","name":"Test Artist",""" +
                """"albums":[{"id":"test-artist-2000-album","folder":"Test Artist - 2000 - Album",""" +
                """"title":"Album","year":2000,"trackCount":1,"durationSeconds":1.0,""" +
                """"coverAsset":null,"discs":[{"name":null,"tracks":[{"id":"t-000000000000",""" +
                """"title":"Track","n":1,"durationSeconds":1.0,"sizeBytes":1,""" +
                """"file":"Test/01.flac","usb":null,"hasLyrics":false}]}]}]}]}"""
    }
}
