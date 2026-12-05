package com.maya.assistant.domain

import android.content.Context
import com.maya.assistant.brain.BrainClient
import com.maya.assistant.brain.BrainSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

/** One place that turns user text into a reply: local rules first, AI brain for the rest. */
class AssistantCore(context: Context) {
    private val settings = BrainSettings(context)
    val router = CommandRouter(context)

    sealed class Result {
        data class Say(val text: String, val expectReply: Boolean) : Result()
        data class NeedPermission(val permissions: List<String>, val message: String) : Result()
    }

    fun cancelPending() = router.cancelPending()

    /** history = earlier turns as (role, text), role is "user" or "assistant", not including [text]. */
    suspend fun process(text: String, history: List<Pair<String, String>>): Result =
        when (val r = router.handle(text)) {
            is RouterResult.Reply -> Result.Say(r.text, router.hasPending)
            is RouterResult.NeedPermission -> Result.NeedPermission(r.permissions, r.message)
            RouterResult.Unknown -> askBrain(text, history)
        }

    private suspend fun askBrain(text: String, history: List<Pair<String, String>>): Result {
        if (!settings.configured)
            return Result.Say("AI brain set nahi hai. Upar ⚙ settings me Worker URL aur Token daaliye.", false)
        val result = withContext(Dispatchers.IO) {
            runCatching { BrainClient.ask(settings.url, settings.token, text, history, ZonedDateTime.now().toString()) }
        }
        val plan = result.getOrElse {
            return Result.Say("AI se connect nahi ho paya: ${it.message ?: "unknown error"}", false)
        }
        val outputs = mutableListOf<String>()
        var unsupported = 0
        for (a in plan.actions.take(5)) {
            if (a.type !in CommandRouter.SUPPORTED_ACTIONS) { unsupported++; continue }
            when (val r = router.execute(a)) {
                is RouterResult.Reply -> if (r.text.isNotBlank()) outputs += r.text
                is RouterResult.NeedPermission -> return Result.NeedPermission(r.permissions, r.message)
                RouterResult.Unknown -> {}
            }
            if (router.hasPending) break
        }
        if (router.hasPending) return Result.Say(outputs.lastOrNull().orEmpty(), true)
        val say = (listOf(plan.reply) + outputs).filter { it.isNotBlank() }.joinToString(" ")
            .ifBlank {
                if (unsupported > 0) "Ye kaam is app version me abhi nahi hai. App ka naya version install karein."
                else "Samajh nahi aaya, dobara bolein."
            }
        return Result.Say(say, false)
    }
}
