package com.maya.assistant.domain

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.maya.assistant.actions.AppLauncher

/** Phase 1 rule-based router (Hindi/Devanagari + Hinglish + English). Phase 4 adds the AI brain. */
class CommandRouter(private val context: Context) {
    private val launcher = AppLauncher(context)

    private val openWords = setOf("open", "launch", "start", "kholo", "khol", "kholna", "kholiye",
        "खोलो", "खोल", "खोलिए", "खोलें", "खोलना", "ओपन", "चालू", "शुरू")
    private val fillerWords = setOf("hey", "hi", "hello", "maya", "please", "do", "karo", "kar", "app", "ko", "ka", "ki",
        "हे", "हेलो", "माया", "प्लीज", "करो", "कर", "दो", "को", "ऐप", "एप", "ऐप्प", "का", "की")
    private val stopWords = setOf("stop", "ruko", "emergency", "रुको", "रुक", "बंद", "स्टॉप")

    private val hindiNumbers = mapOf(
        "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पांच" to 5, "पाँच" to 5, "छह" to 6, "छः" to 6, "छै" to 6,
        "सात" to 7, "आठ" to 8, "नौ" to 9, "दस" to 10, "ग्यारह" to 11, "बारह" to 12,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7,
        "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
    )

    private fun normalize(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw.trim().lowercase()) {
            val d = if (ch in '\u0966'..'\u096F') ch - '\u0966' else -1  // Devanagari digits
            sb.append(if (d >= 0) ('0' + d) else ch)
        }
        return sb.toString().replace(Regex("[.,!?।]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    fun handle(raw: String): String {
        val text = normalize(raw)
        if (text.isEmpty()) return "Kuch bolein ya likhein."
        val tokens = text.split(" ")

        if (tokens.any { it in stopWords }) return "Ruk gayi."

        if (text.contains("alarm") || text.contains("अलार्म")) return setAlarm(text, tokens)

        if (tokens.any { it in openWords }) {
            val name = tokens.filter { it !in openWords && it !in fillerWords }.joinToString(" ")
            if (name.isBlank()) return "Kaunsa app kholna hai?"
            val label = launcher.launchByName(name)
            return if (label != null) "Opening $label." else "\"$name\" naam ka app nahi mila."
        }

        return "Ye command abhi supported nahi hai. AI brain Phase 4 me judega."
    }

    private fun setAlarm(text: String, tokens: List<String>): String {
        var hour: Int? = null
        var minute = 0
        val m = Regex("(\\d{1,2})(?::(\\d{2}))?").find(text)
        if (m != null) {
            hour = m.groupValues[1].toInt()
            minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        } else {
            hour = tokens.firstNotNullOfOrNull { hindiNumbers[it] }
        }
        if (hour == null) return "Alarm kis time ka lagana hai? Jaise \"6 baje alarm laga do\"."
        val evening = tokens.any { it in setOf("pm", "shaam", "sham", "raat", "dopahar", "शाम", "रात", "दोपहर") }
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
