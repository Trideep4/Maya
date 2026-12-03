package com.maya.assistant.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.maya.assistant.domain.CommandRouter
import com.maya.assistant.voice.SpeechManager
import com.maya.assistant.voice.TtsManager

data class ChatMessage(val text: String, val fromUser: Boolean)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    var orb by mutableStateOf(OrbState.IDLE); private set
    var status by mutableStateOf("Tap the mic to talk"); private set
    val messages = mutableStateListOf<ChatMessage>()

    private val router = CommandRouter(app)
    private val tts = TtsManager(app) { orb = OrbState.IDLE; status = "Ready" }
    private val speech = SpeechManager(
        app,
        onResult = { submit(it) },
        onFailure = { orb = OrbState.IDLE; status = it },
    )

    fun startListening() {
        tts.stop()
        orb = OrbState.LISTENING
        status = "Listening…"
        speech.start("hi-IN")
    }

    fun stopAll() {
        speech.stop(); tts.stop()
        orb = OrbState.IDLE; status = "Stopped"
    }

    fun submit(text: String) {
        if (text.isBlank()) return
        messages += ChatMessage(text, true)
        orb = OrbState.THINKING; status = "Thinking…"
        val reply = router.handle(text)
        messages += ChatMessage(reply, false)
        orb = OrbState.SPEAKING; status = "Speaking…"
        tts.speak(reply)
    }

    override fun onCleared() { speech.stop(); tts.shutdown() }
}
