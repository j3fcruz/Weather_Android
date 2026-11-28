package dev.patronhubdevs.weather.feature

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import dev.patronhubdevs.weather.BuildConfig
import dev.patronhubdevs.weather.feature.about.AboutScreen
import org.junit.Rule
import org.junit.Test
import java.time.Year

/** Settings → About renders the standard's required entries from real build/runtime values (needs a device/emulator). */
class AboutScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun showsRequiredIdentityAndBuildInformation() {
        rule.setContent { MaterialTheme { AboutScreen(onBack = {}) } }

        rule.onNodeWithTag("about_version_name").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(BuildConfig.VERSION_NAME).assertExists()
        rule.onNodeWithText(BuildConfig.VERSION_CODE.toString()).assertExists()
        rule.onNodeWithText("PatronHubDevs IT Services", substring = true).assertExists()
        rule.onNodeWithTag("about_package").assertExists()
        rule.onNodeWithTag("about_android").assertExists()
        rule.onNodeWithTag("about_build_type").assertExists()
        rule.onNodeWithText("What's New").assertExists()
        rule.onNodeWithTag("about_product_site").assertExists()
        rule.onNodeWithTag("about_publisher_site").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("about_copyright").performScrollTo()
        rule.onNodeWithText("© ${Year.now().value} PatronHubDevs IT Services. All rights reserved.").assertIsDisplayed()
    }
}
