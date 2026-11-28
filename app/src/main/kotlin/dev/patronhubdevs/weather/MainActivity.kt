package dev.patronhubdevs.weather

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import dev.patronhubdevs.weather.core.designsystem.PatronWeatherTheme
import dev.patronhubdevs.weather.core.designsystem.isDarkTheme
import dev.patronhubdevs.weather.core.launcher.LauncherIconController
import dev.patronhubdevs.weather.feature.about.AboutScreen
import kotlinx.coroutines.launch
import javax.inject.Inject
import dev.patronhubdevs.weather.feature.forecast.ForecastScreen
import dev.patronhubdevs.weather.feature.locations.LocationsScreen
import dev.patronhubdevs.weather.feature.radar.RadarScreen
import dev.patronhubdevs.weather.feature.settings.SettingsScreen
import dev.patronhubdevs.weather.feature.weather.WeatherScreen
import dev.patronhubdevs.weather.feature.weather.WeatherViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val weatherViewModel: WeatherViewModel by viewModels()
    @Inject lateinit var launcherIcon: LauncherIconController
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            AppRoot(weatherViewModel, pendingRoute, onRouteConsumed = { pendingRoute = null })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        weatherViewModel.onAppForeground()
    }

    override fun onStop() {
        super.onStop()
        // Apply the day/night launcher icon once the user has left the app (never mid-session or during rotation).
        if (!isChangingConfigurations) lifecycleScope.launch { launcherIcon.refresh() }
    }

    /** Widgets and notifications deep-link with a route and (optionally) the place they were showing. */
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        intent.getStringExtra(EXTRA_ROUTE)?.takeIf { it in AppRoutes.all }?.let { pendingRoute = it }
        val placeId = intent.getLongExtra(EXTRA_PLACE_ID, 0L)
        if (placeId > 0) weatherViewModel.selectPlace(placeId)
    }

    companion object {
        const val EXTRA_ROUTE = "dev.patronhubdevs.weather.ROUTE"
        const val EXTRA_PLACE_ID = "dev.patronhubdevs.weather.PLACE_ID"

        fun intent(context: Context, route: String, placeId: Long = 0L): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_ROUTE, route)
                .putExtra(EXTRA_PLACE_ID, placeId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}

private data class Destination(val route: String, val label: String, val icon: ImageVector)

private val destinations = listOf(
    Destination(AppRoutes.TODAY, "Today", Icons.Filled.WbSunny),
    Destination(AppRoutes.FORECAST, "Forecast", Icons.Filled.CalendarMonth),
    Destination(AppRoutes.RADAR, "Radar", Icons.Filled.Map),
    Destination(AppRoutes.LOCATIONS, "Places", Icons.Filled.Place),
    Destination(AppRoutes.SETTINGS, "Settings", Icons.Filled.Settings),
)

private fun NavController.navigateTopLevel(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AppRoot(viewModel: WeatherViewModel, pendingRoute: String?, onRouteConsumed: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    PatronWeatherTheme(settings.themeMode) {
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route ?: AppRoutes.TODAY
        // About is a child of Settings, so the Settings tab stays highlighted while it is open.
        val tabRoute = if (route == AppRoutes.ABOUT) AppRoutes.SETTINGS else route
        val dark = isDarkTheme(settings.themeMode)

        LaunchedEffect(pendingRoute) {
            pendingRoute?.let { nav.navigateTopLevel(it); onRouteConsumed() }
        }

        // Today/Forecast sit on dark weather gradients (light status-bar icons); other screens follow the theme.
        val view = LocalView.current
        SideEffect {
            val onGradient = route == AppRoutes.TODAY || route == AppRoutes.FORECAST
            val controller = WindowCompat.getInsetsController((view.context as ComponentActivity).window, view)
            controller.isAppearanceLightStatusBars = !(onGradient || dark)
        }

        Scaffold(
            bottomBar = {
                NavigationBar {
                    destinations.forEach { d ->
                        NavigationBarItem(
                            selected = tabRoute == d.route,
                            onClick = { if (route != d.route && tabRoute == d.route) nav.popBackStack(d.route, false) else nav.navigateTopLevel(d.route) },
                            icon = { Icon(d.icon, contentDescription = null) },
                            label = { Text(d.label) },
                            modifier = Modifier.testTag("nav_${d.route}"),
                        )
                    }
                }
            },
        ) { inner ->
            // Only the bottom inset is applied here so gradients extend behind the status bar.
            Box(Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
                NavHost(nav, startDestination = AppRoutes.TODAY) {
                    composable(AppRoutes.TODAY) {
                        WeatherScreen(viewModel, onOpenLocations = { nav.navigateTopLevel(AppRoutes.LOCATIONS) }, onOpenForecast = { nav.navigateTopLevel(AppRoutes.FORECAST) })
                    }
                    composable(AppRoutes.FORECAST) { ForecastScreen(viewModel) }
                    composable(AppRoutes.RADAR) { RadarScreen(viewModel) }
                    composable(AppRoutes.LOCATIONS) {
                        LocationsScreen(
                            viewModel = hiltViewModel(),
                            onUseCurrentLocation = viewModel::useCurrentLocation,
                            onDone = { nav.navigateTopLevel(AppRoutes.TODAY) },
                        )
                    }
                    composable(AppRoutes.SETTINGS) { SettingsScreen(hiltViewModel(), onOpenAbout = { nav.navigate(AppRoutes.ABOUT) { launchSingleTop = true } }) }
                    composable(AppRoutes.ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
                }
            }
        }
    }
}
