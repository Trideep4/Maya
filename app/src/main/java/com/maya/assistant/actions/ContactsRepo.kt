package com.maya.assistant.actions

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.Phone
import com.maya.assistant.domain.TextUtil

data class Contact(val id: Long, val lookupKey: String, val name: String, val number: String)
data class Match(val contact: Contact, val score: Int)

object ContactsRepo {
    /** Needs READ_CONTACTS. Returns one entry per contact, best matches first. */
    fun find(context: Context, query: String): List<Match> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val qSkel = TextUtil.skeleton(q)
        val result = LinkedHashMap<Long, Match>()
        context.contentResolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.CONTACT_ID, Phone.LOOKUP_KEY, Phone.DISPLAY_NAME, Phone.NUMBER),
            null, null, Phone.DISPLAY_NAME,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                if (result.containsKey(id)) continue
                val lookup = c.getString(1) ?: continue
                val name = c.getString(2) ?: continue
                val number = c.getString(3) ?: continue
                val score = score(name, q, qSkel)
                if (score > 0) result[id] = Match(Contact(id, lookup, name, number), score)
            }
        }
        return result.values.sortedByDescending { it.score }
    }

    private fun score(name: String, q: String, qSkel: String): Int {
        val n = name.lowercase()
        if (n == q) return 100
        val tokens = n.split(" ").filter { it.isNotBlank() }
        if (tokens.any { it == q }) return 90
        if (n.contains(q)) return 80
        if (qSkel.length >= 2) {
            if (tokens.any { TextUtil.skeleton(it) == qSkel }) return 70
            if (TextUtil.skeleton(n).contains(qSkel)) return 50
        }
        return 0
    }
}
