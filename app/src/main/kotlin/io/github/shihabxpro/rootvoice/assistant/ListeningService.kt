package io.github.shihabxpro.rootvoice.assistant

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
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.shihabxpro.rootvoice.AppContainer
import io.github.shihabxpro.rootvoice.MainActivity
import io.github.shihabxpro.rootvoice.R
import io.github.shihabxpro.rootvoice.RootVoiceApp
import io.github.shihabxpro.rootvoice.voice.AndroidVoice
import io.github.shihabxpro.rootvoice.voice.VoiceState
import io.github.shihabxpro.rootvoice.voice.WakeWord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Keeps the microphone alive with a wake word, or listens once for the orb.
 *
 * It owns no assistant state of its own: [AssistantEngine] is process-wide, so
 * a request finishes even when this service stops after a one-shot listen.
 */
class ListeningService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var container: AppContainer
    private lateinit var engine: AssistantEngine
    private lateinit var voice: AndroidVoice

    private var oneShot = false
    private var targetListening = false
    private var stopWhenIdle = false
    private var voiceStarted = false
    private var foreground = false

    override fun onCreate() {
        super.onCreate()
        container = (application as RootVoiceApp).container
        engine = container.engine
        voice = AndroidVoice(
            context = this,
            onPartial = engine::onVoicePartial,
            onFinal = ::onSpeechResult,
            onState = ::onVoiceState,
            onError = engine::onVoiceError,
        )
        createChannel()
        running = true

        scope.launch {
            engine.state.collect { state ->
                updateNotification(state)
                when {
                    state.busy || state.speaking -> pauseVoice()
                    targetListening -> startVoiceIfNeeded()
                    stopWhenIdle -> stopSelf()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopListening()
            ACTION_TALK -> begin(oneShot = true)
            ACTION_START -> begin(oneShot = false)
            else -> scope.launch {
                if (container.settings.current().alwaysListening) {
                    begin(oneShot = false)
                } else {
                    stopSelf()
                }
            }
        }
        return if (intent?.action == ACTION_STOP) START_NOT_STICKY else START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        pauseVoice()
        voice.destroy()
        running = false
        engine.onVoiceState(VoiceState.IDLE)
        scope.cancel()
        super.onDestroy()
    }

    private fun begin(oneShot: Boolean) {
        if (!hasMicrophone()) {
            engine.onVoiceError("মাইক অনুমতি দেওয়া হয়নি")
            stopSelf()
            return
        }
        this.oneShot = oneShot
        this.targetListening = true
        this.stopWhenIdle = false

        val caption = if (oneShot) "শুনছি…" else "“${engine.wakeWord}” বলে ডাকো"
        startForegroundNotice(caption)
        startVoiceIfNeeded()
    }

    private fun stopListening() {
        targetListening = false
        stopWhenIdle = true
        pauseVoice()
        val state = engine.state.value
        if (!state.busy && !state.speaking) stopSelf()
    }

    private fun startVoiceIfNeeded() {
        if (voiceStarted) return
        val state = engine.state.value
        if (state.busy || state.speaking) return
        voiceStarted = true
        voice.start(engine.speechLanguage.tag, continuous = !oneShot)
    }

    private fun pauseVoice() {
        if (!voiceStarted) return
        voiceStarted = false
        voice.stop()
    }

    private fun onVoiceState(state: VoiceState) {
        engine.onVoiceState(state)
    }

    private fun onSpeechResult(text: String) {
        if (oneShot) {
            pauseVoice()
            oneShot = false
            targetListening = engine.state.value.alwaysListening
            stopWhenIdle = !targetListening
            engine.submit(text)
            return
        }

        when (val match = WakeWord.match(text, engine.wakeWord)) {
            is WakeWord.Match.Command -> {
                pauseVoice()
                beep()
                engine.submit(match.text)
            }

            WakeWord.Match.OnlyWake -> {
                beep()
                engine.prompted()
            }

            WakeWord.Match.None -> Unit
        }
    }

    private fun beep() {
        val tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 45) }.getOrNull() ?: return
        tone.startTone(ToneGenerator.TONE_PROP_ACK, 120)
        handler.postDelayed({ runCatching { tone.release() } }, 400)
    }

    private fun hasMicrophone(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    // ------------------------------------------------------------ notification

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "ভয়েস সহকারী",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "শোনা চালু থাকলে এখানে দেখায়"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun startForegroundNotice(caption: String) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(caption), type)
        foreground = true
    }

    private fun updateNotification(state: AssistantState) {
        if (!foreground) return
        val caption = when {
            state.busy -> "ভাবছি…"
            state.speaking -> "বলছি…"
            state.listening -> "শুনছি…"
            else -> "প্রস্তুত"
        }
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(caption))
    }

    private fun buildNotification(caption: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, ListeningService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("রুটভয়েস")
            .setContentText(caption)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "থামাও", stop)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "assistant"
        private const val NOTIFICATION_ID = 41

        const val ACTION_START = "io.github.shihabxpro.rootvoice.action.START"
        const val ACTION_TALK = "io.github.shihabxpro.rootvoice.action.TALK"
        const val ACTION_STOP = "io.github.shihabxpro.rootvoice.action.STOP"

        @Volatile
        var running = false
            private set

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ListeningService::class.java).setAction(ACTION_START),
            )
        }

        fun talk(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ListeningService::class.java).setAction(ACTION_TALK),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ListeningService::class.java))
        }
    }
}
