package com.deprem.radar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Arka planda AFAD'ı 30 sn'de bir kontrol eder, yeni depremler için bildirim gönderir. */
class QuakeService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannels()
        val n = NotificationCompat.Builder(this, CH_SERVICE)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Deprem Radar çalışıyor")
            .setContentText("Yeni depremler izleniyor")
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

        if (job?.isActive != true) job = scope.launch { loop() }
        return START_STICKY
    }

    private suspend fun loop() {
        val prefs = getSharedPreferences("quake", MODE_PRIVATE)
        while (scope.isActive) {
            try {
                val list = QuakeApi.turkey()
                val last = prefs.getLong("last_time", 0L)
                if (last == 0L) {
                    // ilk çalıştırma: eski depremler için bildirim yağdırma
                } else {
                    list.filter { it.time > last && it.mag >= MIN_MAG }
                        .sortedBy { it.time }
                        .forEach { notifyQuake(it) }
                }
                val newest = list.maxOfOrNull { it.time }
                if (newest != null && newest > last) prefs.edit().putLong("last_time", newest).apply()
                else if (last == 0L) prefs.edit().putLong("last_time", System.currentTimeMillis()).apply()
            } catch (_: Exception) {
                // ağ hatası: bir sonraki turda tekrar dene
            }
            delay(30_000)
        }
    }

    private fun notifyQuake(q: Quake) {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(q.time))
        val n = NotificationCompat.Builder(this, CH_ALERT)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Deprem M${"%.1f".format(Locale.US, q.mag)} · ${q.place}")
            .setContentText("Derinlik ${"%.1f".format(Locale.US, q.depthKm)} km · saat $time")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java)
            .notify(q.id.hashCode(), n)
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_SERVICE, "Arka plan izleme", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT, "Deprem uyarıları", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CH_SERVICE = "service"
        const val CH_ALERT = "alerts"
        const val MIN_MAG = 3.0   // bu büyüklükten küçük depremler için bildirim gönderme
    }
}
