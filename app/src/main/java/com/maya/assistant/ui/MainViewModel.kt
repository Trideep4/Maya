package com.maya.assistant.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.maya.assistant.brain.BrainSettings
import com.maya.assistant.domain.AssistantCore
import com.maya.assistant.voice.SpeechManager
import com.maya.assistant.voice.TtsManager
import kotlinx.coroutines.launch

data class ChatMessage(val text: String, val fromUser: Boolean)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    var orb by mutableStateOf(OrbState.IDLE); private set
    var status by mutableStateOf("Tap the mic to talk"); private set
    var awaitingConfirm by mutableStateOf(false); private set
    var permissionRequest by mutableStateOf<List<String>?>(null); private set
    val messages = mutableStateListOf<ChatMessage>()

    private var retryText: String? = null
    private val settings = BrainSettings(app)
    private val core = AssistantCore(app)
    private val tts = TtsManager(app) { orb = OrbState.IDLE; status = "Ready" }
    private val speech = SpeechManager(
        app,
        onResult = { submit(it) },
        onFailure = { orb = OrbState.IDLE; status = it },
    )

    fun brainUrl() = settings.url
    fun brainToken() = settings.token
    fun saveBrain(url: String, token: String) {
        settings.url = url; settings.token = token
        status = if (settings.configured) "AI brain saved" else "URL https:// se shuru hona chahiye"
    }

    fun startListening() {
        tts.stop()
        orb = OrbState.LISTENING
        status = "Listening…"
        speech.start("hi-IN")
    }

    fun stopAll() {
        speech.stop(); tts.stop()
        core.cancelPending(); awaitingConfirm = false
        orb = OrbState.IDLE; status = "Stopped"
    }

    fun submit(text: String) {
        if (text.isBlank()) return
        messages += ChatMessage(text, true)
        process(text)
    }

    private fun process(text: String) {
        orb = OrbState.THINKING; status = "Thinking…"
        val history = messages.dropLast(1).takeLast(8)
            .map { (if (it.fromUser) "user" else "assistant") to it.text }
        viewModelScope.launch {
            when (val r = core.process(text, history)) {
                is AssistantCore.Result.Say -> respond(r.text)
                is AssistantCore.Result.NeedPermission -> {
                    retryText = text
                    permissionRequest = r.permissions
                    respond(r.message)
                }
            }
            awaitingConfirm = core.router.hasPending
        }
    }

    /** Called after the system permission dialog. The first requested permission is the required one. */
    fun onPermissionResult(result: Map<String, Boolean>) {
        val requested = permissionRequest
        permissionRequest = null
        val text = retryText
        retryText = null
        if (requested != null && result[requested.first()] == true && text != null) process(text)
        else respond("Permission nahi mili, isliye ye kaam nahi kar sakti.")
    }

    private fun respond(reply: String) {
        if (reply.isBlank()) return
        messages += ChatMessage(reply, false)
        orb = OrbState.SPEAKING; status = "Speaking…"
        tts.speak(reply)
    }

    override fun onCleared() { speech.stop(); tts.shutdown() }
}
