package dev.patronhubdevs.weather.feature.about

import android.content.Context
import android.os.Build
import dev.patronhubdevs.weather.BuildConfig
import java.net.URI
import java.net.URISyntaxException
import java.time.Year
import java.util.Locale

/** Official PatronHubDevs publisher identity (Android About Signature v1.1, §2 and §9). Not configurable per app. */
object Publisher {
    const val NAME = "PatronHubDevs IT Services"
    const val WEBSITE = "https://patronhubdevs.com"
    const val WEBSITE_LABEL = "Official Website"
    const val PRODUCT_WEBSITE_LABEL = "Official Product Website"
}

/** HTTPS-only link policy for everything the About screen can open. */
object SafeLinks {
    /** Returns the normalised URL when [url] is an absolute https URL with a host and no credentials; otherwise null. */
    fun httpsOrNull(url: String?): String? {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val uri = try { URI(trimmed) } catch (_: URISyntaxException) { return null }
        if (!"https".equals(uri.scheme, ignoreCase = true)) return null
        if (uri.host.isNullOrBlank() || uri.userInfo != null) return null
        return uri.toString()
    }
}

/** One release's notes. Empty groups are simply not shown. */
data class ChangelogEntry(
    val versionName: String,
    val newFeatures: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val bugFixes: List<String> = emptyList(),
    val performance: List<String> = emptyList(),
    val security: List<String> = emptyList(),
) {
    /** Labelled, non-empty groups in display order. */
    val groups: List<Pair<String, List<String>>>
        get() = listOf(
            "New features" to newFeatures,
            "Improvements" to improvements,
            "Bug fixes" to bugFixes,
            "Performance" to performance,
            "Security" to security,
        ).filter { it.second.isNotEmpty() }
}

/**
 * Version-specific changelog. Add one entry per release, keyed by the exact `versionName`.
 * [forVersion] never falls back to another release: an unknown version yields null.
 */
object Changelog {
    val entries: List<ChangelogEntry> = listOf(
        ChangelogEntry(
            versionName = "2026.11.21",
            newFeatures = listOf(
                "Day and night app icon: the sun icon is shown in daylight and the moon icon after sunset, based on the sunrise and sunset of your selected place.",
                "New About screen (Settings → About) with version, build, publisher and website information.",
            ),
            improvements = listOf(
                "Refreshed launcher icon artwork.",
                "Release versioning now follows the release date (YYYY.MM.DD).",
            ),
            security = listOf(
                "Website links open only over HTTPS in your default browser.",
            ),
        ),
    )

    fun forVersion(versionName: String): ChangelogEntry? = entries.firstOrNull { it.versionName == versionName }
}

/** Everything the About screen shows. Built from real runtime/build values only; nothing is hardcoded here. */
data class AboutInfo(
    val appName: String,
    val versionName: String,
    val buildNumber: Long,
    val publisher: String,
    val packageName: String,
    val buildType: String,
    val androidVersion: String,
    /** Null when no verified product website is assigned: the entry is then omitted (§3.7). */
    val productWebsite: String?,
    val publisherWebsite: String,
    val changelog: ChangelogEntry?,
    val copyright: String,
) {
    companion object {
        fun copyrightNotice(year: Int): String = "© $year ${Publisher.NAME}. All rights reserved."

        /** Pure assembly, used by [from] and by unit tests. */
        fun assemble(
            appName: String,
            versionName: String,
            buildNumber: Long,
            packageName: String,
            buildType: String,
            androidRelease: String,
            sdkInt: Int,
            productWebsite: String?,
            year: Int,
        ) = AboutInfo(
            appName = appName,
            versionName = versionName,
            buildNumber = buildNumber,
            publisher = Publisher.NAME,
            packageName = packageName,
            buildType = buildType.replaceFirstChar { it.titlecase(Locale.ROOT) },
            androidVersion = "Android $androidRelease (API $sdkInt)",
            productWebsite = SafeLinks.httpsOrNull(productWebsite),
            publisherWebsite = Publisher.WEBSITE,
            changelog = Changelog.forVersion(versionName),
            copyright = copyrightNotice(year),
        )

        fun from(context: Context): AboutInfo = assemble(
            appName = context.applicationInfo.loadLabel(context.packageManager).toString(),
            versionName = BuildConfig.VERSION_NAME,
            buildNumber = BuildConfig.VERSION_CODE.toLong(),
            packageName = context.packageName,
            buildType = BuildConfig.BUILD_TYPE,
            androidRelease = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            productWebsite = BuildConfig.PRODUCT_WEBSITE,
            year = Year.now().value,
        )
    }
}
