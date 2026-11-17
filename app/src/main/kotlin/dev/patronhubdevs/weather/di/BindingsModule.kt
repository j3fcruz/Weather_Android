package dev.patronhubdevs.weather.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.patronhubdevs.weather.core.network.OpenMeteoProvider
import dev.patronhubdevs.weather.domain.AlertNotifier
import dev.patronhubdevs.weather.domain.WeatherProvider
import dev.patronhubdevs.weather.domain.WidgetRefresher
import dev.patronhubdevs.weather.feature.notifications.AndroidAlertNotifier
import dev.patronhubdevs.weather.feature.widgets.GlanceWidgetRefresher

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds abstract fun weatherProvider(impl: OpenMeteoProvider): WeatherProvider
    @Binds abstract fun widgetRefresher(impl: GlanceWidgetRefresher): WidgetRefresher
    @Binds abstract fun alertNotifier(impl: AndroidAlertNotifier): AlertNotifier
}
