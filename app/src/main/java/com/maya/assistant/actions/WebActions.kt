package com.maya.assistant.actions

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri

class WebActions(private val context: Context) {
    /** Opens a Google search for the text in the browser. */
    fun search(query: String): String {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)))
        val use = if (intent.resolveActivity(context.packageManager) != null) intent else fallback
        return try {
            if (LaunchHelper.launch(context, use, "Search")) "\"$query\" search kar rahi hoon."
            else "Search kholne ke liye notification par tap karein."
        } catch (e: Exception) {
            "Search nahi khul paya."
        }
    }
}
