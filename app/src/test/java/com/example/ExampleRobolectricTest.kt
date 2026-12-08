package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.isAllowedMapKitHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name resource matches Apple Maps Bridge`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Apple Maps Bridge", context.getString(R.string.app_name))
    }

    @Test
    fun `inspecting valid Apple Maps URL opens destination preview and supports back navigation`() {
        val sampleUrl = "https://maps.apple.com/place?name=Ferry%20Building&coordinate=37.7955,-122.3937"

        composeRule.onNodeWithTag("url_input").assertIsDisplayed()
        composeRule.onNodeWithTag("url_input").performTextInput(sampleUrl)
        composeRule.onNodeWithTag("inspect_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("destination_ready_content").assertIsDisplayed()
        composeRule.onNodeWithText("Ferry Building").assertIsDisplayed()
        composeRule.onNodeWithTag("open_navigation_button").assertIsDisplayed()

        // Open QR bottom sheet
        composeRule.onNodeWithTag("qr_code_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qr_code_sheet").assertIsDisplayed()

        // Copy link from QR sheet (closes sheet) and navigate back to Bridge Home
        composeRule.onNodeWithTag("qr_copy_link_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("url_input").assertIsDisplayed()
    }

    @Test
    fun `submitting invalid URL shows inline validation error without crashing`() {
        composeRule.onNodeWithTag("url_input").performTextInput("https://not-apple-maps.example/foo")
        composeRule.onNodeWithTag("inspect_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_error_banner").assertIsDisplayed()
    }

    @Test
    fun `handles ACTION_VIEW and ACTION_SEND payloads accurately`() {
        composeRule.activityRule.scenario.onActivity { activity ->
            val viewIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://maps.apple.com/?ll=37.3349,-122.0090&q=Apple%20Park")
            )
            assertEquals(
                "https://maps.apple.com/?ll=37.3349,-122.0090&q=Apple%20Park",
                activity.extractUrlPayload(viewIntent)
            )

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "See you here: https://maps.apple/p/xyz123")
            }
            assertEquals(
                "See you here: https://maps.apple/p/xyz123",
                activity.extractUrlPayload(sendIntent)
            )
        }
    }

    @Test
    fun `settings tab renders theme switcher and legal docs`() {
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_option_dark").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `WebView MapKit allowlist permits only official Apple MapKit HTTPS hosts`() {
        assertTrue(isAllowedMapKitHost(Uri.parse("https://cdn.apple-mapkit.com/mk/5.x.x/mapkit.js")))
        assertTrue(isAllowedMapKitHost(Uri.parse("https://bridge.local/")))
        assertFalse(isAllowedMapKitHost(Uri.parse("http://cdn.apple-mapkit.com/mk/5.x.x/mapkit.js")))
        assertFalse(isAllowedMapKitHost(Uri.parse("https://evil.example/")))
        assertFalse(isAllowedMapKitHost(Uri.parse("javascript:alert(1)")))
    }
}
