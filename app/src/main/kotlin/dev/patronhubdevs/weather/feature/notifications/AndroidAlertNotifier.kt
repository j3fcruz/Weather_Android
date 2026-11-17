package dev.patronhubdevs.weather.feature.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.patronhubdevs.weather.AppRoutes
import dev.patronhubdevs.weather.MainActivity
import dev.patronhubdevs.weather.R
import dev.patronhubdevs.weather.domain.AlertCandidate
import dev.patronhubdevs.weather.domain.AlertNotifier
import dev.patronhubdevs.weather.domain.AlertType
import dev.patronhubdevs.weather.domain.Place
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidAlertNotifier @Inject constructor(@ApplicationContext private val context: Context) : AlertNotifier {

    override fun notify(place: Place, alert: AlertCandidate): Boolean {
        if (!canPost()) return false
        ensureChannels()
        val intent = MainActivity.intent(context, AppRoutes.TODAY, place.id)
            .apply { data = Uri.parse("phdweather://alert/${alert.type.key}") }
        val pending = PendingIntent.getActivity(
            context, alert.type.ordinal, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channelId(alert.type))
            .setSmallIcon(R.drawable.ic_stat_weather)
            .setContentTitle(alert.title)
            .setContentText(alert.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.text))
            .setSubText(place.name)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(if (alert.type == AlertType.SEVERE) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(alert.type.ordinal + 1, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    private fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun channelId(type: AlertType) = "weather_${type.key.substringBefore('_')}"

    private fun ensureChannels() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        fun ch(id: String, name: String, importance: Int, desc: String) {
            nm.createNotificationChannel(NotificationChannel(id, name, importance).apply { description = desc })
        }
        ch("weather_rain", "Rain approaching", NotificationManager.IMPORTANCE_DEFAULT, "Short-range rain heads-up")
        ch("weather_severe", "Severe weather advisories", NotificationManager.IMPORTANCE_HIGH, "Forecast-based advisories (not official warnings)")
        ch("weather_temp", "Temperature alerts", NotificationManager.IMPORTANCE_DEFAULT, "High and low temperature thresholds")
        ch("weather_daily", "Daily summary", NotificationManager.IMPORTANCE_LOW, "Once-a-day forecast summary")
    }
}
