package com.example.service

import android.Manifest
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
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.ai.AppLauncher
import com.example.ai.OfflineEngine
import com.example.ai.OfflineResult
import com.example.ai.VoiceManager
import com.example.data.prefs.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class JarvisWakeService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var voiceManager: VoiceManager? = null
    private lateinit var settingsStore: SettingsStore

    companion object {
        const val CHANNEL_ID = "jarvis_wake_engine_channel"
        const val NOTIF_ID = 4401
        const val ACTION_START = "com.example.action.START_WAKE_SERVICE"
        const val ACTION_STOP = "com.example.action.STOP_WAKE_SERVICE"
        const val EXTRA_WAKE_TRIGGERED = "extra_wake_triggered"
        const val EXTRA_INLINE_COMMAND = "extra_inline_command"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, JarvisWakeService::class.java).apply {
                action = ACTION_START
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisWakeService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(applicationContext)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
        }.isSuccess
        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }

        isRunning = true

        if (voiceManager == null) {
            voiceManager = VoiceManager(
                context = this,
                onWakeWordTriggered = {
                    // Bring JARVIS forward right after "Yes boss" is spoken
                    openMainActivity(wakeTriggered = true, inlineCommand = null)
                },
                onFinalTranscript = { spoken ->
                    serviceScope.launch {
                        val settings = settingsStore.settings.first()
                        val offline = OfflineEngine.process(applicationContext, spoken, settings, isOnline = false)
                        if (offline is OfflineResult.Reply && offline.pendingAction != null && offline.executeImmediately) {
                            AppLauncher.execute(applicationContext, offline.pendingAction)
                            voiceManager?.speak(
                                offline.text,
                                settings.voiceTone,
                                settings.preferredVoiceName,
                                settings.voicePitch,
                                settings.voiceSpeechRate,
                            )
                        } else {
                            openMainActivity(wakeTriggered = false, inlineCommand = spoken)
                        }
                    }
                },
                openCommandAfterWake = false,
            )
        }

        serviceScope.launch {
            val settings = settingsStore.settings.first()
            voiceManager?.setVoiceProfile(
                tone = settings.voiceTone,
                preferredVoiceName = settings.preferredVoiceName,
                pitchMultiplier = settings.voicePitch,
                speechRateMultiplier = settings.voiceSpeechRate,
            )
            voiceManager?.setWakeGreeting(settings.wakeGreeting)
            voiceManager?.configureWakeWord(enabled = true, inForeground = true)
        }

        return START_STICKY
    }

    private fun openMainActivity(wakeTriggered: Boolean, inlineCommand: String?) {
        val launch = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_WAKE_TRIGGERED, wakeTriggered)
            if (!inlineCommand.isNullOrBlank()) {
                putExtra(EXTRA_INLINE_COMMAND, inlineCommand)
            }
        }
        runCatching { startActivity(launch) }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "JARVIS Wake Engine",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Keeps \"Hey Jarvis\" listening active in the background"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPending = PendingIntent.getService(
            this,
            2,
            Intent(this, JarvisWakeService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS Wake Engine")
            .setContentText("Say \"Hey Jarvis\" to activate")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_media_pause, "Turn Off", stopPending)
            .build()
    }

    private fun stopSelfCleanly() {
        isRunning = false
        voiceManager?.release()
        voiceManager = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        isRunning = false
        voiceManager?.release()
        voiceManager = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
