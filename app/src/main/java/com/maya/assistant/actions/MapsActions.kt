package com.maya.assistant.actions

import android.content.Context
import android.content.Intent
import android.net.Uri

class MapsActions(private val context: Context) {
    private val mapsPackage = "com.google.android.apps.maps"

    private fun hasMaps() = try {
        context.packageManager.getPackageInfo(mapsPackage, 0); true
    } catch (e: Exception) { false }

    /** Shows places on the map, e.g. "hospitals near me", "Guwahati". */
    fun search(query: String): String {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query)))
        if (hasMaps()) intent.setPackage(mapsPackage)
        return try {
            if (LaunchHelper.launch(context, intent, "Maps")) "Maps me \"$query\" dikha rahi hoon."
            else "Maps kholne ke liye notification par tap karein."
        } catch (e: Exception) {
            "Maps nahi khul paya."
        }
    }

    /** Starts turn-by-turn navigation. Call only after the user confirmed. */
    fun navigate(destination: String): String {
        val intent = if (hasMaps())
            Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(destination))).setPackage(mapsPackage)
        else Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(destination)))
        return try {
            if (LaunchHelper.launch(context, intent, "Navigation")) "$destination ke liye navigation shuru."
            else "Navigation shuru karne ke liye notification par tap karein."
        } catch (e: Exception) {
            "Navigation nahi shuru ho paya."
        }
    }
}
