package com.zouhu.speedlimit.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.zouhu.speedlimit.R
import com.zouhu.speedlimit.di.AppGraph
import com.zouhu.speedlimit.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class CruiseService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val channelId = "cruise"
    private val notifId = 1
    private var locationJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(channelId, "巡航测速", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(notifId, buildNotification(0), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(notifId, buildNotification(0))
            }
        } catch (e: Exception) {
            // Notification/FGS restrictions must never crash the app; degrade to stopped.
            stopSelf()
            return START_NOT_STICKY
        }
        if (locationJob?.isActive != true) {
            val locationRepo = AppGraph.locationRepository(this)
            AppGraph.attachService(this)
            locationRepo.start()
            locationJob = scope.launch {
                locationRepo.latest.collect { sample ->
                    AppGraph.provider.updateLocation(sample)
                    getSystemService(NotificationManager::class.java)
                        .notify(notifId, buildNotification(sample.speedKmh.roundToInt()))
                }
            }
        }
        return START_STICKY
    }

    private fun buildNotification(speedKmh: Int): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Velora · 巡航中")
            .setContentText("当前车速 $speedKmh km/h")
            .setSmallIcon(R.drawable.ic_stat_velora)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        AppGraph.locationRepository(this).stop()
        AppGraph.detachService()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}