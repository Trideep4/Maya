package com.maya.assistant.domain

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import androidx.core.content.ContextCompat
import com.maya.assistant.actions.AppLauncher
import com.maya.assistant.actions.Contact
import com.maya.assistant.actions.ContactsRepo
import com.maya.assistant.actions.LaunchHelper
import com.maya.assistant.actions.MapsActions
import com.maya.assistant.actions.MediaActions
import com.maya.assistant.actions.WebActions
import com.maya.assistant.actions.PhoneActions
import com.maya.assistant.brain.BrainAction

/** Rule-based router (Hindi/Devanagari + Hinglish + English). Phase 4 adds the AI brain. */
class CommandRouter(private val context: Context) {
    companion object {
        /** Action types the AI brain may ask for. Anything else is reported as unsupported. */
        val SUPPORTED_ACTIONS = setOf("open_app", "call", "redial", "sms", "alarm", "contact_info",
            "play_music", "media_control", "volume", "maps_search", "navigate", "web_search")
    }

    private val launcher = AppLauncher(context)
    private val phone = PhoneActions(context)
    private val media = MediaActions(context)
    private val maps = MapsActions(context)
    private val web = WebActions(context)

    private class Pending(val action: () -> String)
    private var pending: Pending? = null
    val hasPending: Boolean get() = pending != null
    fun cancelPending() { pending = null }

    private val openWords = setOf("open", "launch", "start", "kholo", "khol", "kholna", "kholiye",
        "खोलो", "खोल", "खोलिए", "खोलें", "खोलना", "ओपन", "चालू", "शुरू")
    private val stopWords = setOf("stop", "ruko", "emergency", "रुको", "रुक", "बंद", "स्टॉप")
    private val yesWords = setOf("haan", "han", "ha", "yes", "yep", "yeah", "ok", "okay", "theek", "thik",
        "हाँ", "हां", "हा", "ठीक", "जी")
    private val noWords = setOf("nahi", "nahin", "no", "nope", "cancel", "mat", "नहीं", "नही", "ना", "मत")

    private val strongCall = setOf("call", "कॉल", "कौल", "काल", "dial", "डायल", "milao", "मिलाओ")
    private val phoneWords = setOf("phone", "फोन", "फ़ोन")
    private val phoneDo = setOf("lagao", "laga", "लगाओ", "लगा", "karo", "करो")
    private val redialWords = setOf("redial", "रीडायल")
    private val againWords = setOf("dobara", "दोबारा", "phir", "फिर")
    private val smsWords = setOf("sms", "message", "msg", "text", "मैसेज", "मेसेज", "एसएमएस", "संदेश")
    private val whatsappWords = setOf("whatsapp", "व्हाट्सएप", "व्हाट्सऐप", "वॉट्सऐप", "वाट्सएप")
    private val numberWords = setOf("number", "nambar", "नंबर", "नम्बर")
    private val contactWords = setOf("contact", "contacts", "कॉन्टैक्ट", "कॉन्टेक्ट", "कांटेक्ट", "कॉन्टैक्ट्स")
    private val bodyMarkers = setOf("ki", "कि", "likho", "लिखो", "saying", "that", "bolo", "बोलो")
    private val wakeWords = setOf("hey", "hi", "hello", "हे", "हेलो", "ओके")
    private val fillerWords = setOf("please", "do", "karo", "kar", "ko", "ka", "ki", "ke", "se", "app", "mero", "mera", "meri",
        "bhejo", "send", "batao", "bata", "dhundo", "search", "find", "number",
        "प्लीज", "करो", "कर", "दो", "को", "का", "की", "के", "से", "ऐप", "एप", "मेरा", "मेरी", "मेरे",
        "भेजो", "बताओ", "बता", "ढूंढो", "नाम", "जरा", "ज़रा")

    private val pauseWords = setOf("pause", "पॉज़", "पॉज")
    private val resumeWords = setOf("resume", "रिज्यूम")
    private val nextWords = setOf("next", "skip", "अगला", "agla", "agle", "अगले")
    private val prevWords = setOf("previous", "पिछला", "pichla", "pichle", "पिछले")
    private val volumeWords = setOf("volume", "वॉल्यूम", "वॉलयूम", "आवाज़", "आवाज", "awaaz", "awaz")
    private val volUp = setOf("up", "badhao", "badha", "बढ़ाओ", "बढ़ा", "ज्यादा", "zyada", "jyada", "increase", "tez", "तेज़", "तेज")
    private val volDown = setOf("down", "kam", "कम", "घटाओ", "ghatao", "decrease", "dheere", "धीरे")
    private val volMax = setOf("full", "max", "maximum", "फुल")
    private val volMute = setOf("mute", "म्यूट")
    private val playWords = setOf("play", "chalao", "chala", "chalana", "चलाओ", "चला", "चलाना", "bajao", "baja",
        "बजाओ", "बजा", "sunao", "suna", "सुनाओ", "सुना")
    private val songWords = setOf("song", "songs", "gaana", "gana", "gaane", "gane", "music",
        "गाना", "गाने", "गीत", "म्यूजिक", "म्यूज़िक", "संगीत")
    private val musicFiller = setOf("pe", "par", "mein", "me", "में", "पर", "पे", "ek", "एक", "koi", "कोई")
    private val navWords = setOf("navigate", "navigation", "directions", "direction", "route",
        "नेविगेट", "नेविगेशन", "रास्ता", "raasta", "rasta", "रास्ते")
    private val navFiller = setOf("take", "me", "to", "le", "ले", "chalo", "चलो", "mujhe", "मुझे", "tak", "तक",
        "jao", "जाओ", "jana", "जाना", "dikhao", "show", "for", "दिखाओ",
        "maps", "map", "google", "मैप", "मैप्स", "पर", "par", "pe", "पे", "में", "mein", "me")

    private val hindiNumbers = mapOf(
        "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पांच" to 5, "पाँच" to 5, "छह" to 6, "छः" to 6, "छै" to 6,
        "सात" to 7, "आठ" to 8, "नौ" to 9, "दस" to 10, "ग्यारह" to 11, "बारह" to 12,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7,
        "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
    )

    private fun has(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun handle(raw: String): RouterResult {
        val text = TextUtil.normalize(raw)
        if (text.isEmpty()) return RouterResult.Reply("Kuch bolein ya likhein.")
        val tokens = text.split(" ")

        pending?.let { p ->
            pending = null
            if (tokens.any { it in yesWords }) return RouterResult.Reply(p.action())
            if (tokens.any { it in noWords }) return RouterResult.Reply("Theek hai, cancel kar diya.")
            // anything else: treat as a fresh command
        }

        if (tokens.any { it in stopWords }) { pending = null; return RouterResult.Reply("Ruk gayi.") }

        if (text.contains("alarm") || text.contains("अलार्म")) return RouterResult.Reply(setAlarm(text, tokens))

        val callIntent = tokens.any { it in strongCall } ||
            (tokens.any { it in phoneWords } && tokens.any { it in phoneDo })

        if (tokens.any { it in redialWords } || (callIntent && tokens.any { it in againWords })) return redial()

        val smsIntent = tokens.any { it in smsWords }
        if (smsIntent && tokens.any { it in whatsappWords })
            return RouterResult.Reply("WhatsApp se message bhejna Phase 7 me aayega. Abhi SMS bhej sakti hoon.")
        if (smsIntent) return handleSms(tokens)

        if (callIntent) return callByName(nameFrom(tokens))

        // ----- music, volume, navigation (simple phrases handled offline; the AI brain handles the rest) -----
        val mediaCmd = when {
            tokens.any { it in pauseWords } -> "pause"
            tokens.any { it in nextWords } -> "next"
            tokens.any { it in prevWords } -> "previous"
            tokens.any { it in resumeWords } -> "play"
            else -> null
        }
        if (mediaCmd != null && tokens.size <= 4) return RouterResult.Reply(media.control(mediaCmd))

        if (tokens.any { it in volumeWords }) {
            val level = Regex("(\\d{1,3})").find(text)?.groupValues?.get(1)?.toIntOrNull()
            val dir = when {
                tokens.any { it in volMute } -> "mute"
                tokens.any { it in volMax } -> "max"
                tokens.any { it in volUp } -> "up"
                tokens.any { it in volDown } -> "down"
                else -> ""
            }
            return RouterResult.Reply(media.volume(dir, level))
        }

        if (tokens.any { it in playWords } && tokens.any { it in songWords }) {
            val q = leadingMayaRemoved(tokens).filter {
                it !in playWords && it !in songWords && it !in fillerWords && it !in wakeWords && it !in musicFiller
            }.joinToString(" ")
            return RouterResult.Reply(if (q.isBlank()) media.control("play") else media.play(q))
        }

        val navIntent = tokens.any { it in navWords } || text.contains("le chalo") ||
            text.contains("ले चलो") || text.contains("take me to")
        if (navIntent) {
            val dest = leadingMayaRemoved(tokens).filter {
                it !in navWords && it !in navFiller && it !in fillerWords && it !in wakeWords
            }.joinToString(" ")
            return navigateTo(dest)
        }

        val openIntent = tokens.any { it in openWords }
        val contactWord = tokens.any { it in contactWords }
        if (openIntent && contactWord) {
            val name = nameFrom(tokens)
            if (name.isNotBlank()) return lookup(name, listOf(Manifest.permission.READ_CONTACTS)) { c ->
                RouterResult.Reply(phone.openContact(c))
            }
        }

        if (tokens.any { it in numberWords } || (contactWord && !openIntent)) {
            return numberByName(nameFrom(tokens))
        }

        if (openIntent) {
            val name = tokens.filter { it !in openWords && it !in fillerWords && it !in wakeWords }
                .let { t -> if (t.firstOrNull() in setOf("maya", "माया")) t.drop(1) else t }
                .joinToString(" ")
            val opened = openApp(name)
            // "start a story" etc: not an app, so let the AI brain handle it
            return if (opened is RouterResult.Reply && opened.text.endsWith("nahi mila.")) RouterResult.Unknown else opened
        }

        return RouterResult.Unknown
    }

    /** Runs one action planned by the AI brain. Only these whitelisted types are ever executed. */
    fun execute(a: BrainAction): RouterResult = when (a.type) {
        "open_app" -> openApp(a.args["app"].orEmpty())
        "call" -> callByName(a.args["name"].orEmpty().trim().lowercase())
        "redial" -> redial()
        "sms" -> smsByName(a.args["name"].orEmpty().trim().lowercase(), a.args["body"]?.ifBlank { null })
        "alarm" -> {
            val h = a.args["hour"]?.toIntOrNull()
            val m = a.args["minute"]?.toIntOrNull() ?: 0
            RouterResult.Reply(if (h == null) "Alarm ka time samajh nahi aaya." else alarmAt(h, m))
        }
        "contact_info" -> numberByName(a.args["name"].orEmpty().trim().lowercase())
        "play_music" -> RouterResult.Reply(a.args["query"].orEmpty().trim().let { if (it.isBlank()) media.control("play") else media.play(it) })
        "media_control" -> RouterResult.Reply(media.control(a.args["command"].orEmpty().trim().lowercase()))
        "volume" -> RouterResult.Reply(media.volume(a.args["direction"].orEmpty().trim().lowercase(), a.args["level"]?.toIntOrNull()))
        "maps_search" -> RouterResult.Reply(a.args["query"].orEmpty().trim().let { if (it.isBlank()) "Kya dhoondhna hai?" else maps.search(it) })
        "navigate" -> navigateTo(a.args["destination"].orEmpty().trim())
        "web_search" -> RouterResult.Reply(a.args["query"].orEmpty().trim().let { if (it.isBlank()) "Kya search karna hai?" else web.search(it) })
        else -> RouterResult.Reply("")
    }

    private fun leadingMayaRemoved(tokens: List<String>): List<String> {
        var t = tokens
        while (t.isNotEmpty() && t.first() in wakeWords) t = t.drop(1)
        if (t.isNotEmpty() && t.first() in setOf("maya", "माया")) t = t.drop(1)
        return t
    }

    private fun navigateTo(destination: String): RouterResult {
        if (destination.isBlank()) return RouterResult.Reply("Kahan jana hai?")
        pending = Pending { maps.navigate(destination) }
        return RouterResult.Reply("$destination ke liye navigation shuru karun? (haan / nahi)")
    }

    private fun openApp(name: String): RouterResult {
        val n = name.trim().lowercase()
        if (n.isBlank()) return RouterResult.Reply("Kaunsa app kholna hai?")
        val r = launcher.launchByName(n)
        return RouterResult.Reply(
            when {
                r == null -> "\"$name\" naam ka app nahi mila."
                r.second -> "Opening ${r.first}."
                else -> "${r.first} kholne ke liye notification par tap karein."
            }
        )
    }

    private fun callByName(name: String): RouterResult {
        if (name.isBlank()) return RouterResult.Reply("Kisko call karna hai?")
        return lookup(name, listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)) { c ->
            pending = Pending { phone.call(c.name, c.number) }
            RouterResult.Reply("${c.name} ko call karun? (haan / nahi)")
        }
    }

    private fun numberByName(name: String): RouterResult {
        if (name.isBlank()) return RouterResult.Reply("Kiska number chahiye?")
        return lookup(name, listOf(Manifest.permission.READ_CONTACTS)) { c ->
            RouterResult.Reply("${c.name}: ${c.number}")
        }
    }

    private fun smsByName(name: String, body: String?): RouterResult {
        if (name.isBlank()) return RouterResult.Reply("Kisko message bhejna hai?")
        return lookup(name, listOf(Manifest.permission.READ_CONTACTS)) { c ->
            RouterResult.Reply(phone.smsDraft(c.name, c.number, body))
        }
    }

    private fun nameFrom(tokens: List<String>): String {
        var t = tokens
        while (t.isNotEmpty() && t.first() in wakeWords) t = t.drop(1)
        if (t.isNotEmpty() && t.first() in setOf("maya", "माया")) t = t.drop(1)
        val skip = openWords + strongCall + phoneWords + phoneDo + redialWords + againWords +
            smsWords + numberWords + contactWords + bodyMarkers + fillerWords
        return t.filter { it !in skip }.joinToString(" ")
    }

    private fun lookup(
        name: String,
        permissions: List<String>,
        onSingle: (Contact) -> RouterResult,
    ): RouterResult {
        if (!has(Manifest.permission.READ_CONTACTS))
            return RouterResult.NeedPermission(permissions, "Contacts dhoondhne ke liye permission chahiye.")
        val matches = ContactsRepo.find(context, name)
        if (matches.isEmpty()) return RouterResult.Reply("\"$name\" naam ka contact nahi mila.")
        val best = matches.first().score
        val top = matches.filter { it.score == best }
        if (top.size > 1)
            return RouterResult.Reply("Kaunsa? " + top.take(3).joinToString(", ") { it.contact.name } + ". Poora naam bolein.")
        return onSingle(top.first().contact)
    }

    private fun redial(): RouterResult {
        val last = phone.lastCall() ?: return RouterResult.Reply("Abhi tak MAYA se koi call nahi kiya, redial ke liye number nahi hai.")
        pending = Pending { phone.call(last.first, last.second) }
        return RouterResult.Reply("${last.first} ko dobara call karun? (haan / nahi)")
    }

    private fun handleSms(tokens: List<String>): RouterResult {
        val markerIdx = tokens.indexOfFirst { it in bodyMarkers }
        val nameTokens = if (markerIdx >= 0) tokens.subList(0, markerIdx) else tokens
        val body = if (markerIdx >= 0) tokens.drop(markerIdx + 1).joinToString(" ").ifBlank { null } else null
        return smsByName(nameFrom(nameTokens), body)
    }

    private fun setAlarm(text: String, tokens: List<String>): String {
        var hour: Int?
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
        return alarmAt(hour, minute)
    }

    private fun alarmAt(hour: Int, minute: Int): String {
        if (hour !in 0..23 || minute !in 0..59) return "Ye time sahi nahi lag raha."
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, "MAYA")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        return try {
            val t = "%02d:%02d".format(hour, minute)
            if (LaunchHelper.launch(context, intent, "Alarm $t")) "Alarm set: $t."
            else "Alarm $t ke liye notification par tap karein."
        } catch (e: Exception) {
            "Clock app alarm set nahi kar paya."
        }
    }
}
