package com.maya.assistant.domain

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.maya.assistant.actions.AppLauncher

/** Phase 1 rule-based router. Phase 4 replaces the fallback with the AI brain. */
class CommandRouter(private val context: Context) {
    private val launcher = AppLauncher(context)
    private val fillers = Regex("\\b(hey|hi|maya|please|kholo|kholna|khol|do|open|launch|start|karo|app|ko)\\b", RegexOption.IGNORE_CASE)

    fun handle(raw: String): String {
        val text = raw.trim().lowercase()
        if (text.isEmpty()) return "Kuch bolein ya likhein."

        if (Regex("\\b(stop|ruko|emergency)\\b").containsMatchIn(text)) return "Ruk gayi."

        if (text.contains("alarm")) return setAlarm(text)

        if (Regex("\\b(open|kholo|khol|launch)\\b").containsMatchIn(text)) {
            val name = text.replace(fillers, " ").replace(Regex("\\s+"), " ").trim()
            val label = launcher.launchByName(name)
            return if (label != null) "Opening $label." else "\"$name\" naam ka app nahi mila."
        }

        return "Ye command abhi supported nahi hai. AI brain Phase 4 me judega."
    }

    private fun setAlarm(text: String): String {
        val m = Regex("(\\d{1,2})(?::(\\d{2}))?").find(text)
            ?: return "Alarm kis time ka lagana hai? Jaise \"6 baje alarm laga do\"."
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        val evening = Regex("\\b(pm|shaam|sham|raat|dopahar)\\b").containsMatchIn(text)
        if (evening && hour < 12) hour += 12
        if (hour > 23 || minute > 59) return "Ye time sahi nahi lag raha."
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, "MAYA")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "Alarm set: %02d:%02d.".format(hour, minute)
        } catch (e: Exception) {
            "Clock app alarm set nahi kar paya."
        }
    }
}
