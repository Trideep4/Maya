package com.maya.assistant.domain

object TextUtil {
    fun normalize(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw.trim().lowercase()) {
            val d = if (ch in '\u0966'..'\u096F') ch - '\u0966' else -1  // Devanagari digits
            sb.append(if (d >= 0) ('0' + d) else ch)
        }
        return sb.toString().replace(Regex("[.,!?।]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    private val dev = mapOf(
        'क' to "k", 'ख' to "k", 'ग' to "g", 'घ' to "g", 'ङ' to "n",
        'च' to "ch", 'छ' to "ch", 'ज' to "j", 'झ' to "j", 'ञ' to "n",
        'ट' to "t", 'ठ' to "t", 'ड' to "d", 'ढ' to "d", 'ण' to "n",
        'त' to "t", 'थ' to "t", 'द' to "d", 'ध' to "d", 'न' to "n",
        'प' to "p", 'फ' to "p", 'ब' to "b", 'भ' to "b", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'ळ' to "l", 'व' to "v",
        'श' to "s", 'ष' to "s", 'स' to "s", 'ं' to "n", 'ँ' to "n",
    )

    /**
     * Rough consonant skeleton so "राहुल" and "Rahul" both become "rl".
     * Used only for fuzzy matching of spoken Hindi names against contact names.
     */
    fun skeleton(s: String): String {
        val sb = StringBuilder()
        for (ch in s.lowercase()) {
            val m = dev[ch]
            if (m != null) sb.append(m) else if (ch in 'a'..'z') sb.append(ch)
        }
        var t = sb.toString()
        t = t.replace("ch", "@").replace("sh", "s").replace("kh", "k").replace("gh", "g")
            .replace("th", "t").replace("dh", "d").replace("bh", "b").replace("ph", "p").replace("jh", "j")
        t = t.replace('c', 'k').replace('q', 'k').replace('z', 'j').replace('w', 'v').replace("x", "ks")
        t = t.filter { it !in "aeiouh" }
        val out = StringBuilder()
        for (c in t) if (out.isEmpty() || out.last() != c) out.append(c)
        return out.toString().replace('@', 'c')
    }
}
