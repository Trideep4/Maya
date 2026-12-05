package com.maya.assistant.actions

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.MediaStore
import android.view.KeyEvent

class MediaActions(private val context: Context) {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** Asks a music app (YouTube Music, Spotify...) to play the search. Falls back to YouTube search results. */
    fun play(query: String): String {
        val pm = context.packageManager
        val playIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(SearchManager.QUERY, query)
        }
        val intent = if (playIntent.resolveActivity(pm) != null) playIntent
        else Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)))
        return try {
            if (LaunchHelper.launch(context, intent, "\"$query\"")) "$query chala rahi hoon."
            else "$query chalane ke liye notification par tap karein."
        } catch (e: Exception) {
            "Gaana nahi chal paya."
        }
    }

    /** cmd: play, pause, next, previous. Works on whatever music app is currently active, even when locked. */
    fun control(cmd: String): String {
        val (code, msg) = when (cmd) {
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE to "Pause kar diya."
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT to "Agla gaana."
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS to "Pichla gaana."
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY to "Chala diya."
            else -> return "Ye music command samajh nahi aaya."
        }
        return try {
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            msg
        } catch (e: Exception) {
            "Music control nahi ho paya."
        }
    }

    /** direction: up, down, max, mute. level (0-100) overrides direction. */
    fun volume(direction: String, level: Int?): String {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return try {
            when {
                level != null -> {
                    val l = level.coerceIn(0, 100)
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, max * l / 100, AudioManager.FLAG_SHOW_UI)
                    "Volume $l% kar diya."
                }
                direction == "max" -> { audio.setStreamVolume(AudioManager.STREAM_MUSIC, max, AudioManager.FLAG_SHOW_UI); "Volume full." }
                direction == "mute" -> { audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI); "Mute kar diya." }
                direction == "up" -> {
                    repeat(2) { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI) }
                    "Volume badha diya."
                }
                direction == "down" -> {
                    repeat(2) { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI) }
                    "Volume kam kar diya."
                }
                else -> "Volume ka kya karna hai?"
            }
        } catch (e: Exception) {
            "Volume change nahi ho paya."
        }
    }
}
