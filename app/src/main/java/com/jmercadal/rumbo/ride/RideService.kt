package com.jmercadal.rumbo.ride

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.jmercadal.rumbo.MainActivity
import com.jmercadal.rumbo.R
import com.jmercadal.rumbo.core.Format
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Servicio en primer plano que recibe el GPS. Mientras navegas o grabas, sigue
 * funcionando con la pantalla apagada o con otra app delante (con una notificación fija).
 */
class RideService : Service() {

    private lateinit var fused: FusedLocationProviderClient
    private val scope = MainScope()
    private var updatesStarted = false
    private var lastText = "Ubicación activa"

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach(RideSession::onLocation)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        scope.launch {
            combine(RideSession.recorder.state, RideSession.nav, RideSession.group.state) { rec, nav, group ->
                buildList {
                    if (rec.isRecording) add("Grabando · ${Format.distance(rec.distanceMeters)}")
                    if (nav != null) add(if (nav.isOffTrack) "Fuera del track" else "Faltan ${Format.distance(nav.remainingMeters)}")
                    if (group != null) {
                        val silent = group.members.count { it.isStale(group.updatedAtMillis) }
                        add(Format.groupSummary(group.members.size, silent, group.isConnected))
                    }
                }.joinToString("  ·  ").ifEmpty { "Ubicación activa" }
            }.distinctUntilChanged().conflate().collect { text ->
                lastText = text
                notifyText(text)
                delay(3_000)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!hasLocationPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(lastText),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
            )
        } catch (e: Exception) {
            // Android no deja arrancarlo (sin permiso o desde segundo plano): no hay nada que hacer.
            stopSelf()
            return START_NOT_STICKY
        }
        startUpdates()
        return START_STICKY
    }

    @SuppressLint("MissingPermission") // comprobado en onStartCommand
    private fun startUpdates() {
        if (updatesStarted) return
        updatesStarted = true
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(false)
            .build()
        fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
    }

    override fun onDestroy() {
        if (updatesStarted) fused.removeLocationUpdates(callback)
        scope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_rumbo)
            .setContentTitle("RumboCAST")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    @SuppressLint("MissingPermission") // sin permiso de notificaciones simplemente no se ve
    private fun notifyText(text: String) {
        if (!updatesStarted) return
        runCatching { NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification(text)) }
    }

    companion object {
        private const val CHANNEL_ID = "ruta"
        private const val NOTIFICATION_ID = 1

        fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL_ID, "Ruta en curso", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Aviso fijo mientras RumboCAST usa el GPS"
                setShowBadge(false)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        fun hasLocationPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, RideService::class.java)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RideService::class.java))
        }
    }
}
