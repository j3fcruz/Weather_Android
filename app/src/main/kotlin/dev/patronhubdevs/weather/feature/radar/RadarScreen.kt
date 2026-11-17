package dev.patronhubdevs.weather.feature.radar

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.patronhubdevs.weather.BuildConfig
import dev.patronhubdevs.weather.feature.weather.WeatherViewModel

/**
 * Radar = OpenStreetMap base + RainViewer past-radar tiles, rendered by assets/radar.html (Leaflet).
 * Known provider limits are shown in the UI and documented in docs/PROVIDERS.md.
 */
@Composable
fun RadarScreen(viewModel: WeatherViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val place = state.place
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text("Radar", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp))
            if (place == null) {
                Text("Choose a location to see precipitation radar around it.", modifier = Modifier.padding(24.dp))
            } else {
                RadarWebView(place.latitude, place.longitude, Modifier.weight(1f).fillMaxWidth())
                Text(
                    "Past precipitation radar only (last hour, 10-minute steps), maximum zoom 7, coverage varies by country. " +
                        "Radar by RainViewer · Map © OpenStreetMap contributors.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun RadarWebView(lat: Double, lon: Double, modifier: Modifier) {
    val context = LocalContext.current
    val url = remember(lat, lon) {
        "file:///android_asset/radar.html?lat=$lat&lon=$lon&base=${Uri.encode(BuildConfig.RADAR_API_BASE)}"
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true          // required by the Leaflet page; only our bundled page is loaded
                settings.domStorageEnabled = false
                settings.allowContentAccess = false
                settings.setGeolocationEnabled(false)
                // OSM's tile policy requires apps to send an identifiable User-Agent (a stock WebView UA is not enough).
                settings.userAgentString = "${settings.userAgentString} PatronHubDevsWeather/${BuildConfig.VERSION_NAME}"
                webViewClient = object : WebViewClient() {
                    // Attribution links etc. open in the user's browser, never inside this WebView.
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (request.url.scheme == "file") return false
                        context.startActivity(Intent(Intent.ACTION_VIEW, request.url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        return true
                    }
                }
                loadUrl(url)
            }
        },
        update = { view -> if (view.url != url) view.loadUrl(url) },
        onRelease = { it.destroy() },
    )
}
