package dev.patronhubdevs.weather.feature.about

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.patronhubdevs.weather.R
import dev.patronhubdevs.weather.core.launcher.LauncherIconController

/** Opens [url] in the default browser, only if it is a safe https URL. Returns whether an activity was started. */
internal fun openHttpsLink(context: Context, url: String): Boolean {
    val safe = SafeLinks.httpsOrNull(url) ?: return false
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safe))
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try { context.startActivity(intent); true } catch (_: ActivityNotFoundException) { false }
}

/** Settings → About. Works fully offline: every value is read locally; links are only followed on tap. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val info = remember(context) { AboutInfo.from(context) }
    val nightIcon = remember(context) { LauncherIconController.isNightIconActive(context) }
    val open: (String) -> Unit = { openHttpsLink(context, it) }

    Surface(Modifier.fillMaxSize().testTag("about_screen"), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("about_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text("About", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                }
            }

            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(if (nightIcon) R.drawable.ic_launcher_night_fg else R.drawable.ic_launcher_day_fg),
                        contentDescription = null,
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)),
                    )
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(info.appName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Version ${info.versionName} (build ${info.buildNumber})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("about_version_summary"),
                        )
                    }
                }
            }

            // 1. Application Information
            item {
                Section("Application Information") {
                    InfoRow("Application name", info.appName)
                    InfoRow("Version name", info.versionName, tag = "about_version_name")
                    InfoRow("Build number", info.buildNumber.toString(), tag = "about_build_number")
                    InfoRow("Publisher", info.publisher)
                    InfoRow("Package name", info.packageName, tag = "about_package")
                    InfoRow("Build type", info.buildType, tag = "about_build_type")
                }
            }

            // 2. Device Information
            item { Section("Device Information") { InfoRow("Android version", info.androidVersion, tag = "about_android") } }

            // 3. Technology Information: intentionally omitted. This app embeds no engine (e.g. LibVLC) whose
            //    version is meaningful to show; data providers are credited under "Data & privacy".

            // 4. What's New
            item {
                Section("What's New") {
                    val entry = info.changelog
                    if (entry == null) {
                        Text("No release notes are available for version ${info.versionName}.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text("Version ${entry.versionName}", style = MaterialTheme.typography.titleSmall)
                        entry.groups.forEach { (title, lines) ->
                            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                            lines.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }

            // 5. Official Product Website (only when assigned)
            info.productWebsite?.let { url ->
                item {
                    LinkCard(
                        label = Publisher.PRODUCT_WEBSITE_LABEL, url = url, icon = Icons.Filled.Public, tag = "about_product_site",
                        container = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer,
                        outlined = false, onOpen = open,
                    )
                }
            }

            // 6. Official Publisher Website (visually distinct from the product site)
            item {
                LinkCard(
                    label = Publisher.WEBSITE_LABEL, url = info.publisherWebsite, icon = Icons.Filled.Language, tag = "about_publisher_site",
                    container = MaterialTheme.colorScheme.surface, content = MaterialTheme.colorScheme.onSurface,
                    outlined = true, onOpen = open,
                )
            }

            // Data sources and privacy (carried over from the previous Settings footer; the attributions are licence obligations)
            item {
                Section("Data & privacy") {
                    Text(
                        "No accounts, ads, analytics or tracking. Your coordinates are sent only to the weather provider to get a forecast, and are never stored on any server of ours.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = { open("https://open-meteo.com/") }) { Text("Weather data by Open-Meteo.com (CC BY 4.0)") }
                    TextButton(onClick = { open("https://www.rainviewer.com/") }) { Text("Radar by RainViewer") }
                    TextButton(onClick = { open("https://www.openstreetmap.org/copyright") }) { Text("Map © OpenStreetMap contributors") }
                }
            }

            // 7. Copyright
            item {
                Text(
                    info.copyright,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).testTag("about_copyright"),
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, tag: String? = null) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Top) {
        Text(label, Modifier.weight(0.45f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer(Modifier.weight(0.55f)) {
            Text(value, style = MaterialTheme.typography.bodyMedium, modifier = if (tag != null) Modifier.testTag(tag) else Modifier)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkCard(
    label: String, url: String, icon: ImageVector, tag: String,
    container: Color, content: Color, outlined: Boolean, onOpen: (String) -> Unit,
) {
    val body: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = content)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(label, style = MaterialTheme.typography.titleMedium, color = content)
                Text(url, style = MaterialTheme.typography.bodyMedium, color = content)
            }
        }
    }
    val modifier = Modifier.fillMaxWidth().testTag(tag).semantics {
        role = Role.Button
        contentDescription = "$label, $url. Opens in your browser."
    }
    val colors = CardDefaults.cardColors(containerColor = container, contentColor = content)
    if (outlined) OutlinedCard(onClick = { onOpen(url) }, modifier = modifier, colors = colors) { body() }
    else Card(onClick = { onOpen(url) }, modifier = modifier, colors = colors) { body() }
}
