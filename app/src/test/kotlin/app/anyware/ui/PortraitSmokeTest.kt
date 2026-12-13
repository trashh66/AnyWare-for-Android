package app.anyware.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import app.anyware.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Portrait phone smoke test. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-port-xxhdpi")
class PortraitSmokeTest {

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun tap(text: String) {
        compose.onNodeWithText(text).performTouchInput { click() }
        compose.waitForIdle()
    }

    @Test fun buttonsWorkByTouch() {
        compose.onNodeWithText("Search movies and shows").assertExists()
        compose.onNodeWithContentDescription("Settings").performTouchInput { click() }
        compose.waitForIdle()
        compose.onNodeWithText("This device").assertExists()
        tap("Setup")
        compose.onNodeWithText("Choose .conf files").assertExists()
        tap("Done")
        compose.onNodeWithText("This device").assertExists()
        tap("VPN")
        compose.onNodeWithText("/  VPN").assertExists()
    }
}
