package com.maya.assistant.brain

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class BrainAction(val type: String, val args: Map<String, String>)
data class BrainPlan(val reply: String, val actions: List<BrainAction>)

object BrainClient {
    /** Blocking call: run it off the main thread. history = list of (role, text), role is "user" or "assistant". */
    fun ask(url: String, token: String, text: String, history: List<Pair<String, String>>, now: String): BrainPlan {
        val hist = JSONArray()
        history.forEach { (role, t) -> hist.put(JSONObject().put("role", role).put("text", t)) }
        val body = JSONObject().put("text", text).put("now", now).put("history", hist)

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 40000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-maya-token", token)
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code == 401) throw IOException("Token galat hai (settings check karein)")
            val json = try { JSONObject(resp) } catch (e: Exception) {
                throw IOException("Server se galat jawab aaya (HTTP $code). Worker URL check karein.")
            }
            if (code !in 200..299) throw IOException(json.optString("error").ifBlank { "Server error $code" })

            val actions = mutableListOf<BrainAction>()
            val arr = json.optJSONArray("actions") ?: JSONArray()
            for (i in 0 until minOf(arr.length(), 5)) {
                val o = arr.optJSONObject(i) ?: continue
                val type = o.optString("type")
                if (type.isBlank()) continue
                val args = mutableMapOf<String, String>()
                o.keys().forEach { k -> if (k != "type") args[k] = o.optString(k) }
                actions += BrainAction(type, args)
            }
            return BrainPlan(json.optString("reply"), actions)
        } finally {
            conn.disconnect()
        }
    }
}
