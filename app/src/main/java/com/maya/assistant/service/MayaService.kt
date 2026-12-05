package com.maya.assistant.service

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
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.maya.assistant.MainActivity
import com.maya.assistant.domain.AssistantCore
import com.maya.assistant.domain.TextUtil
import com.maya.assistant.voice.SpeechManager
import com.maya.assistant.voice.TtsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService

/**
 * Always-on "Hey Maya" listener (foreground service with a visible notification).
 * Wake word runs offline with Vosk. After the wake word MAYA listens for one command,
 * answers aloud, and goes back to waiting. It also offers to answer or reject incoming calls.
 */
class MayaService : Service() {

    companion object {
        val running = MutableStateFlow(false)
        const val ACTION_STOP = "com.maya.assistant.STOP"
        private const val CHANNEL = "maya_listen"
        private const val NOTIF_ID = 1
        private const val WAKE_GRAMMAR = "[\"hey maya\", \"hey maia\", \"hey mya\", \"okay maya\", \"maya\", \"[unk]\"]"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, MayaService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MayaService::class.java))
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private lateinit var core: AssistantCore
    private var tts: TtsManager? = null
    private var speech: SpeechManager? = null
    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var wake: SpeechService? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var busy = false            // a conversation or a call interaction is in progress
    private var callMode = false        // we are asking about an incoming call
    private var inCall = false          // phone is ringing or in a call
    private var callAttempts = 0
    private var expectReply = false
    private var ringNumber: String? = null
    private val history = mutableListOf<Pair<String, String>>()

    private val ringRunnable = Runnable { onRinging(ringNumber) }

    @Suppress("DEPRECATION")
    private val phoneListener = object : PhoneStateListener() {
        @Deprecated("Deprecated in Java")
        override fun onCallStateChanged(state: Int, number: String?) {
            main.post {
                when (state) {
                    TelephonyManager.CALL_STATE_RINGING -> {
                        inCall = true
                        if (!number.isNullOrBlank()) ringNumber = number
                        if (!callMode) {
                            main.removeCallbacks(ringRunnable)
                            main.postDelayed(ringRunnable, 700) // wait a moment for the number to arrive
                        }
                    }
                    TelephonyManager.CALL_STATE_OFFHOOK -> {
                        inCall = true
                        main.removeCallbacks(ringRunnable)
                        callMode = false
                        busy = true
                        speech?.stop(); tts?.stop(); stopWake()
                    }
                    TelephonyManager.CALL_STATE_IDLE -> if (inCall) {
                        inCall = false
                        main.removeCallbacks(ringRunnable)
                        callMode = false; busy = false; ringNumber = null
                        speech?.stop(); tts?.stop()
                        startWake()
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val n = notification("Taiyari ho rahi hai…")
        if (Build.VERSION.SDK_INT >= 30)
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(NOTIF_ID, n)

        running.value = true
        core = AssistantCore(this)
        tts = TtsManager(this) { main.post { onSpeakDone() } }
        speech = SpeechManager(this, onResult = { onSpeechResult(it) }, onFailure = { onSpeechFailure(it) })

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "maya:listen").apply { acquire() }

        try {
            (getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager)
                .listen(phoneListener, PhoneStateListener.LISTEN_CALL_STATE)
        } catch (e: SecurityException) { /* phone permission not granted: call answering stays off */ }

        scope.launch {
            try {
                val dir = withContext(Dispatchers.IO) { ModelManager.prepare(this@MayaService) }
                val m = withContext(Dispatchers.IO) { Model(dir.absolutePath) }
                model = m
                recognizer = withContext(Dispatchers.IO) { Recognizer(m, 16000f, WAKE_GRAMMAR) }
                startWake()
            } catch (e: Exception) {
                updateNotification("Wake word model load nahi hua: ${e.message}")
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_STICKY
    }

    override fun onDestroy() {
        running.value = false
        main.removeCallbacksAndMessages(null)
        try {
            (getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager)
                .listen(phoneListener, PhoneStateListener.LISTEN_NONE)
        } catch (e: Exception) { }
        stopWake()
        speech?.stop()
        tts?.shutdown()
        runCatching { recognizer?.close() }
        runCatching { model?.close() }
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        scope.cancel()
        super.onDestroy()
    }

    // ---------- wake word ----------

    private fun startWake() {
        val rec = recognizer ?: return
        if (busy || wake != null) return
        try {
            rec.reset()
            val s = SpeechService(rec, 16000f)
            s.startListening(object : org.vosk.android.RecognitionListener {
                override fun onPartialResult(hypothesis: String?) = check(hypothesis)
                override fun onResult(hypothesis: String?) = check(hypothesis)
                override fun onFinalResult(hypothesis: String?) {}
                override fun onError(exception: Exception?) {
                    updateNotification("Mic error: ${exception?.message}")
                }
                override fun onTimeout() {}
            })
            wake = s
            updateNotification("\"Hey Maya\" bolkar bulayein")
        } catch (e: Exception) {
            updateNotification("Mic shuru nahi hua: ${e.message}")
        }
    }

    private fun stopWake() {
        runCatching { wake?.stop() }
        wake = null
    }

    private fun check(hypothesis: String?) {
        if (hypothesis == null || busy) return
        val text = runCatching {
            val o = JSONObject(hypothesis)
            o.optString("partial", o.optString("text"))
        }.getOrDefault("")
        if (text.contains("maya") || text.contains("maia")) main.post { onWake() }
    }

    private fun onWake() {
        if (busy) return
        busy = true
        stopWake()
        beep()
        updateNotification("Sun rahi hoon…")
        speech?.start("hi-IN")
    }

    // ---------- conversation ----------

    private fun onSpeechResult(text: String) {
        if (callMode) handleCallAnswer(text) else handleCommand(text)
    }

    private fun onSpeechFailure(message: String) {
        if (callMode) {
            if (inCall && ++callAttempts < 2) say("Uthaun ya kaat doon?") else endCallMode()
        } else {
            updateNotification(message)
            finishConversation()
        }
    }

    private fun handleCommand(text: String) {
        scope.launch {
            val past = history.takeLast(8).toList()
            history += "user" to text
            when (val r = core.process(text, past)) {
                is AssistantCore.Result.Say -> {
                    if (r.text.isNotBlank()) history += "assistant" to r.text
                    expectReply = r.expectReply
                    say(r.text.ifBlank { "Theek hai." })
                }
                is AssistantCore.Result.NeedPermission -> {
                    expectReply = false
                    say("Is kaam ke liye permission chahiye. MAYA app kholkar allow karein.")
                }
            }
        }
    }

    private fun say(text: String) {
        updateNotification(text.take(80))
        tts?.speak(text)
    }

    private fun onSpeakDone() {
        when {
            callMode -> if (inCall) speech?.start("hi-IN") else endCallMode()
            expectReply -> { expectReply = false; speech?.start("hi-IN") }
            else -> finishConversation()
        }
    }

    private fun finishConversation() {
        if (callMode) return
        core.cancelPending()
        busy = inCall
        if (!busy) startWake()
    }

    // ---------- incoming calls ----------

    private fun has(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun onRinging(number: String?) {
        if (callMode || !has(Manifest.permission.ANSWER_PHONE_CALLS)) return
        callMode = true
        callAttempts = 0
        busy = true
        stopWake()
        speech?.stop(); tts?.stop()
        val who = lookupName(number) ?: "Unknown number"
        say("$who ka call aa raha hai. Uthaun ya kaat doon?")
    }

    private fun handleCallAnswer(text: String) {
        val tokens = TextUtil.normalize(text).split(" ")
        val yes = setOf("uthao", "utha", "uthaiye", "uthana", "haan", "han", "ha", "yes", "receive", "ok", "okay",
            "उठाओ", "उठा", "उठाइए", "हाँ", "हां", "हा", "रिसीव")
        val no = setOf("kaat", "kat", "kato", "katdo", "cut", "reject", "nahi", "nahin", "no", "mat",
            "काट", "कट", "काटो", "नहीं", "नही", "ना", "मत")
        val telecom = getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        when {
            tokens.any { it in no } -> {
                runCatching { if (Build.VERSION.SDK_INT >= 28) telecom.endCall() }
                endCallMode()
            }
            tokens.any { it in yes } -> {
                runCatching { telecom.acceptRingingCall() }
                callMode = false   // stay quiet during the call; the service resumes when it ends
                busy = true
            }
            ++callAttempts < 2 -> say("Samajh nahi aaya. Uthaun ya kaat doon?")
            else -> endCallMode()
        }
    }

    private fun endCallMode() {
        callMode = false
        busy = inCall
        if (!busy) startWake()
    }

    private fun lookupName(number: String?): String? {
        if (number.isNullOrBlank() || !has(Manifest.permission.READ_CONTACTS)) return null
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) return it.getString(0)
        }
        return null
    }

    // ---------- notification ----------

    private fun beep() {
        runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, 80).startTone(ToneGenerator.TONE_PROP_BEEP, 150)
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "MAYA listening", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    private fun notification(text: String): Notification {
        val stop = PendingIntent.getService(
            this, 0, Intent(this, MayaService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("MAYA")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .build()
    }

    private fun updateNotification(text: String) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_ID, notification(text))
    }
}
