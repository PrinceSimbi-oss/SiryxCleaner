package com.simbi.siryxcleaner.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred

/** SiryxCleaner — © Prince Simbi */
data class AgentSettings(
    val apiKey: String = "",
    val baseUrl: String = "https://api.x.ai/v1",
    val model: String = "grok-3-mini",
    val allowRead: Boolean = false
)

data class FoundFile(val path: String, val size: Long, val modifiedMs: Long, val isDir: Boolean)

enum class ChatRole { USER, AGENT, STEP, CONFIRM, RESULT, ERROR }

/** Action sensible que l'agent demande : rien ne s'exécute avant ton accord. */
class PendingAction(val title: String, val details: List<String>) {
    val deferred = CompletableDeferred<Boolean>()
    var decision by mutableStateOf<Boolean?>(null)

    fun decide(ok: Boolean) {
        if (decision == null) {
            decision = ok
            deferred.complete(ok)
        }
    }
}

class ChatMsg(
    val role: ChatRole,
    val text: String,
    val files: List<FoundFile> = emptyList(),
    val pending: PendingAction? = null
) {
    val selected = mutableStateListOf<String>()
}
