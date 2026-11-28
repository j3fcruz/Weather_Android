package dev.patronhubdevs.weather.feature

import dev.patronhubdevs.weather.BuildConfig
import dev.patronhubdevs.weather.feature.about.AboutInfo
import dev.patronhubdevs.weather.feature.about.Changelog
import dev.patronhubdevs.weather.feature.about.Publisher
import dev.patronhubdevs.weather.feature.about.SafeLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutInfoTest {
    private fun info(product: String? = "https://my-weather.patronhubdevs.com", version: String = "2026.11.21", year: Int = 2026) =
        AboutInfo.assemble("PatronHubDevs Weather", version, 2026112101L, "dev.patronhubdevs.weather", "debug", "14", 34, product, year)

    @Test fun publisherIdentityIsTheOfficialOne() {
        val i = info()
        assertEquals("PatronHubDevs IT Services", i.publisher)
        assertEquals("https://patronhubdevs.com", i.publisherWebsite)
        assertEquals("Official Website", Publisher.WEBSITE_LABEL)
        assertEquals("Official Product Website", Publisher.PRODUCT_WEBSITE_LABEL)
    }

    @Test fun valuesComeFromTheInputs() {
        val i = info()
        assertEquals("Debug", i.buildType)
        assertEquals("Android 14 (API 34)", i.androidVersion)
        assertEquals("dev.patronhubdevs.weather", i.packageName)
        assertEquals(2026112101L, i.buildNumber)
    }

    @Test fun copyrightUsesTheGivenYearAndPublisherOnly() {
        assertEquals("© 2031 PatronHubDevs IT Services. All rights reserved.", info(year = 2031).copyright)
    }

    @Test fun unassignedOrUnsafeProductWebsiteIsOmitted() {
        assertNull(info(product = null).productWebsite)
        assertNull(info(product = "").productWebsite)
        assertNull(info(product = "http://my-weather.patronhubdevs.com").productWebsite)
    }

    @Test fun httpsPolicy() {
        assertEquals("https://patronhubdevs.com", SafeLinks.httpsOrNull(" https://patronhubdevs.com "))
        assertNull(SafeLinks.httpsOrNull("http://patronhubdevs.com"))
        assertNull(SafeLinks.httpsOrNull("javascript:alert(1)"))
        assertNull(SafeLinks.httpsOrNull("intent://x#Intent;end"))
        assertNull(SafeLinks.httpsOrNull("https://user:pw@patronhubdevs.com"))
        assertNull(SafeLinks.httpsOrNull("https://"))
        assertNull(SafeLinks.httpsOrNull("not a url"))
    }

    @Test fun changelogNeverShowsAnotherRelease() {
        assertNull(info(version = "2099.01.01").changelog)
        assertNull(Changelog.forVersion("2026.11.20"))
        assertEquals("2026.11.21", info().changelog?.versionName)
        assertTrue(info().changelog!!.groups.isNotEmpty())
    }

    @Test fun changelogVersionsAreUnique() {
        assertEquals(Changelog.entries.size, Changelog.entries.map { it.versionName }.toSet().size)
    }

    // --- the installed build itself ---

    @Test fun installedVersionHasItsOwnChangelog() {
        assertNotNull("Add a Changelog entry for ${BuildConfig.VERSION_NAME}", Changelog.forVersion(BuildConfig.VERSION_NAME))
    }

    @Test fun versionCodeIsDerivedFromVersionName() {
        val p = BuildConfig.VERSION_NAME.split('.')
        val expected = (p[0] + p[1] + p[2]).toInt() * 100 + (p.getOrNull(3)?.toInt() ?: 1)
        assertEquals(expected, BuildConfig.VERSION_CODE)
    }

    @Test fun productWebsiteIsThisAppsOwnAndHttps() {
        assertEquals("https://my-weather.patronhubdevs.com", SafeLinks.httpsOrNull(BuildConfig.PRODUCT_WEBSITE))
    }
}
