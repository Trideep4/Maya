package com.maya.assistant.actions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

class AppLauncher(private val context: Context) {
    // spoken name (Hindi or English) -> text to match in the installed app label
    private val aliases = linkedMapOf(
        "यूट्यूब" to "youtube", "यूटयूब" to "youtube", "यू ट्यूब" to "youtube", "youtube" to "youtube",
        "व्हाट्सएप" to "whatsapp", "व्हाट्सऐप" to "whatsapp", "वॉट्सऐप" to "whatsapp", "वाट्सएप" to "whatsapp", "whatsapp" to "whatsapp",
        "गूगल मैप्स" to "maps", "गूगल मैप" to "maps", "मैप्स" to "maps", "मैप" to "maps", "maps" to "maps", "map" to "maps",
        "जीमेल" to "gmail", "जी मेल" to "gmail", "ईमेल" to "gmail", "gmail" to "gmail", "mail" to "gmail",
        "क्रोम" to "chrome", "chrome" to "chrome",
        "कैमरा" to "camera", "camera" to "camera",
        "गैलरी" to "gallery", "gallery" to "gallery", "फोटो" to "photos", "photos" to "photos",
        "सेटिंग्स" to "settings", "सेटिंग" to "settings", "settings" to "settings",
        "कैलेंडर" to "calendar", "calendar" to "calendar",
        "इंस्टाग्राम" to "instagram", "instagram" to "instagram",
        "फेसबुक" to "facebook", "facebook" to "facebook",
        "फोन" to "phone", "phone" to "phone",
        "कॉन्टैक्ट्स" to "contacts", "कॉन्टैक्ट" to "contacts", "contacts" to "contacts",
        "म्यूजिक" to "music", "music" to "music",
    )

    /** Returns the label of the launched app, or null if not found. */
    fun launchByName(spoken: String): String? {
        val key = spoken.trim().lowercase()
        if (key.isEmpty()) return null
        val target = aliases[key]
            ?: aliases.entries.firstOrNull { key.contains(it.key) }?.value
            ?: key
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
        val match = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == target }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(target) }
            ?: return null
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return null
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return match.loadLabel(pm).toString()
    }
}
