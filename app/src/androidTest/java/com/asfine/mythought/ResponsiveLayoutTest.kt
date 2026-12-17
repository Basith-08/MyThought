package com.asfine.mythought

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.runtime.*
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.asfine.mythought.navigation.Screen
import com.asfine.mythought.ui.auth.ProfileScreen
import com.asfine.mythought.ui.components.*
import com.asfine.mythought.ui.dashboard.DashboardScreen
import com.asfine.mythought.ui.dashboard.components.*
import com.asfine.mythought.data.local.localDashboard
import com.asfine.mythought.data.model.*
import com.asfine.mythought.ui.theme.MyThoughtTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ResponsiveLayoutTest {
    @get:Rule val compose = createComposeRule()
    private data class Window(val width: Int, val height: Int, val font: Float = 1f)
    private val windows = listOf(Window(320, 640), Window(360, 720, 2f),
        Window(840, 900), Window(720, 360))

    @Composable
    private fun Viewport(window: Window, content: @Composable () -> Unit) {
        // 1px per dp lets phone hardware exercise tablet constraints without changing device settings.
        CompositionLocalProvider(LocalDensity provides Density(1f, window.font)) {
            MyThoughtTheme(darkTheme = window.font > 1f, dynamicColor = false) {
                Box(Modifier.requiredSize(window.width.dp, window.height.dp).testTag("viewport")) { content() }
            }
        }
    }

    private fun screenshot(name: String) {
        val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "ui-qa")
        check(directory.exists() || directory.mkdirs())
        val bitmap = compose.onNodeWithTag("viewport").captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun moodChoicesWrapAtLargeFontWithoutLosingSelection() {
        val selected = mutableStateOf<Mood?>(null)
        compose.setContent {
            Viewport(Window(320, 720, 2f)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    MoodSelector(selected.value, { selected.value = it })
                }
            }
        }
        Mood.entries.forEach { mood ->
            val chip = compose.onNodeWithContentDescription("Mood ${mood.label}")
            chip.performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
            val bounds = chip.fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.width >= 48f && bounds.height >= 48f && bounds.width <= 288f)
            compose.runOnIdle { assertEquals(mood, selected.value) }
        }
        screenshot("mood-320-2.0")
    }

    @Test fun cardsReflowWithoutOverlapAndRetainMinimumTouchTargets() {
        val window = mutableStateOf(windows.first())
        compose.setContent {
            Viewport(window.value) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ResponsiveCardGroup(4, maxColumns = 4) { index, modifier ->
                        DashboardCard(modifier.testTag("stat-$index"), "Total catatan pribadi",
                            "123456789", Icons.Outlined.EditNote)
                    }
                    ResponsiveCardGroup(2) { index, modifier ->
                        QuickActionCard(modifier.testTag("action-$index"),
                            "Baca kembali perjalanan pikiranmu", Icons.Outlined.EditNote, {})
                    }
                }
            }
        }
        windows.forEach { size ->
            compose.runOnIdle { window.value = size }
            compose.waitForIdle()
            val stats = (0..3).map { compose.onNodeWithTag("stat-$it").fetchSemanticsNode().boundsInRoot }
            stats.forEach { assertTrue(it.width > 0 && it.width <= size.width - 32f + 1f) }
            stats.zipWithNext().forEach { (a, b) ->
                assertTrue("Cards overlap at $size", b.left >= a.right - 1f || b.top >= a.bottom - 1f)
            }
            if (size.width == 840) assertEquals(stats[0].top, stats[3].top, 1f)
            if (size.font == 2f) assertTrue(stats[1].top >= stats[0].bottom)
            (0..1).forEach {
                val action = compose.onNodeWithTag("action-$it")
                action.performScrollTo().assertHasClickAction()
                val bounds = action.fetchSemanticsNode().boundsInRoot
                assertTrue(bounds.width >= 48f && bounds.height >= 48f)
            }
            val image = compose.onNodeWithTag("viewport").captureToImage()
            assertEquals(size.width, image.width)
            screenshot("cards-${size.width}-${size.font}")
        }
    }

    @Test fun navigationPlacementAdaptsAndCallbacksRemainClickable() {
        val window = mutableStateOf(windows.first())
        var destination: String? = null
        compose.setContent {
            Viewport(window.value) {
                AdaptiveNavigationScaffold(Screen.Dashboard.route, { destination = it }, topBar = {}) { padding ->
                    Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().testTag("content"))
                }
            }
        }
        windows.forEach { size ->
            compose.runOnIdle { window.value = size; destination = null }
            compose.waitForIdle()
            val nav = compose.onNodeWithContentDescription("Profil")
            nav.assertHasClickAction().performClick()
            compose.runOnIdle { assertEquals(Screen.Profile.route, destination) }
            val bounds = nav.fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.width >= 48f && bounds.height >= 48f)
            val content = compose.onNodeWithTag("content").fetchSemanticsNode().boundsInRoot
            if (size.width >= 600) assertTrue(bounds.right <= content.left + 1f)
            else assertTrue(bounds.top >= content.bottom - 1f)
            screenshot("navigation-${size.width}-${size.font}")
        }
    }

    @Test fun dashboardScrollsToReflectionAtEveryWindowSize() {
        val window = mutableStateOf(windows.first())
        val today = LocalDate.parse("2026-12-18")
        val summary = localDashboard(listOf(Thought("one", "Catatan uji",
            "2026-12-18T00:00:00+00:00", mood = Mood.GOOD)), today, ZoneId.of("Asia/Jakarta"))
        var opens = 0
        compose.setContent {
            Viewport(window.value) {
                DashboardScreen(summary, null, false, {}, {}, {}, {}, { opens++ })
            }
        }
        windows.forEach { size ->
            compose.runOnIdle { window.value = size }
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            screenshot("dashboard-${size.width}-${size.font}")
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Refleksi mingguan"))
            compose.onNodeWithText("Refleksi mingguan").assertIsDisplayed().performClick()
            compose.onNodeWithTag("viewport").captureToImage()
        }
        compose.runOnIdle { assertEquals(windows.size, opens) }
    }

    @Test fun profileAvatarStaysSquareAndLongIdentityStaysWithinViewport() {
        val window = mutableStateOf(windows.first())
        val name = "Nama pengguna yang sangat panjang untuk menguji proporsi profil"
        val email = "alamat.email.yang.sangat.panjang@example.com"
        compose.setContent {
            Viewport(window.value) {
                ProfileScreen(name, email, null, false, {}, false, {}, false, null, {})
            }
        }
        windows.forEach { size ->
            compose.runOnIdle { window.value = size }
            compose.waitForIdle()
            val avatar = compose.onNodeWithContentDescription("Foto profil default").fetchSemanticsNode().boundsInRoot
            assertTrue(avatar.width > 0)
            assertEquals(avatar.width, avatar.height, 1f)
            val viewport = compose.onNodeWithTag("viewport").fetchSemanticsNode().boundsInRoot
            listOf(name, email).forEach { text ->
                val bounds = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
                assertTrue(bounds.left >= viewport.left && bounds.right <= viewport.right)
            }
            screenshot("profile-${size.width}-${size.font}")
        }
    }
}
