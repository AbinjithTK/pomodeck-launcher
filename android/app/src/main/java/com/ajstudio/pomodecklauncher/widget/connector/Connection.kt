package com.ajstudio.pomodecklauncher.widget.connector

import com.ajstudio.pomodecklauncher.widget.CallDef
import com.ajstudio.pomodecklauncher.widget.Env

/**
 * One connection the person made: a public https host and where the key goes. The key itself is never in this object:
 * [secretEnc] is the sealed text from [com.ajstudio.pomodecklauncher.data.KeyVault], empty when there is no key.
 */
data class Connection(
    val id: String, val kind: String, val label: String, val baseUrl: String, val host: String,
    val auth: String, val authName: String, val secretEnc: String, val created: Long,
) {
    val hasKey get() = secretEnc.isNotEmpty()

    companion object {
        const val HTTP = "http"
        const val MCP = "mcp"
        val AUTHS = listOf("header", "query", "bearer", "none")
        fun newId() = "conn_" + java.util.UUID.randomUUID().toString().replace("-", "").take(6)
        val REF_RE = Regex("^conn_[a-f0-9]{6}$")
    }
}

/** What a connections list reads and writes. The phone side is the `connector` table. */
interface ConnectorStore {
    fun connections(): List<Connection>
    fun connection(id: String): Connection?
    fun saveConnection(c: Connection)
    fun deleteConnection(id: String)
}

/** The ways a call can fail. Each has a fixed [code] (never a body, address or key) and a plain line in [ConnCopy]. */
enum class ConnFail {
    NO_NET, SLOW, SERVER, AUTH, RATE, UNEXPECTED, ADDRESS, PRIVATE, NEEDS_CONN, KEY, KEY_STORE, CAP_DAY, CAP_MIN, NEEDS_OK, TOOL_ERR, SIGN_IN;
    val code get() = "C_$name"

    companion object { fun of(code: String) = entries.firstOrNull { it.code == code } }
}

/** What the person reads when a call fails. Warm, plain, no codes. [ago] is like "2 h ago" and only used where old numbers are kept. */
object ConnCopy {
    fun line(f: ConnFail, ago: String? = null): String {
        val kept = if (ago != null) "Showing what I had, updated $ago." else "Showing what I had."
        return when (f) {
            ConnFail.NO_NET -> "No connection right now. $kept"
            ConnFail.SERVER -> "That service is not answering. $kept"
            ConnFail.SLOW -> "That service is slow. I will try again soon."
            ConnFail.AUTH -> "That service did not accept your key. It may have changed."
            ConnFail.RATE -> "That service asked me to slow down. I will wait a bit."
            ConnFail.UNEXPECTED -> "I got an answer I did not expect. Your numbers stay as they were."
            ConnFail.ADDRESS -> "I can only talk to public https addresses, and only the one you set."
            ConnFail.PRIVATE -> "That address now points somewhere private, so I did not call it."
            ConnFail.NEEDS_CONN -> "This widget needs a connection. Add it to bring the numbers in."
            ConnFail.KEY -> "I cannot open the saved key on this phone. Please add it again."
            ConnFail.KEY_STORE -> "This phone's secure store is not available, so I cannot keep a key. A connection without a key still works."
            ConnFail.CAP_DAY -> "This widget used all its refreshes for today. It will pick up again tomorrow."
            ConnFail.CAP_MIN -> "That was too soon after the last refresh. Try again in a minute."
            ConnFail.NEEDS_OK -> "This widget needs your OK before it asks the server. Tap it and confirm."
            ConnFail.TOOL_ERR -> "The server could not do that. Your numbers stay as they were."
            ConnFail.SIGN_IN -> "This server asks you to sign in a way I cannot do yet. If it gives out an access token, add that instead."
        }
    }

    /** The one button that fits the failure, or null when waiting is the answer. */
    fun button(f: ConnFail): String? = when (f) {
        ConnFail.AUTH, ConnFail.KEY, ConnFail.SIGN_IN -> "Fix key"
        ConnFail.NEEDS_OK -> "Review"
        ConnFail.NEEDS_CONN -> "Add connection"
        ConnFail.NO_NET, ConnFail.SERVER, ConnFail.SLOW, ConnFail.CAP_MIN -> "Try again"
        ConnFail.ADDRESS, ConnFail.PRIVATE -> "Edit address"
        else -> null
    }

    /** "2 h ago", "12 min ago", "just now". */
    fun ago(from: Long, now: Long): String {
        val m = ((now - from) / 60_000).coerceAtLeast(0)
        return when { m < 1 -> "just now"; m < 60 -> "$m min ago"; m < 48 * 60 -> "${m / 60} h ago"; else -> "${m / (24 * 60)} days ago" }
    }
}

/** What a call asks the phone to fetch, and how the answer is handed back to the engine. */
interface CallFetcher {
    fun fetch(call: CallDef, env: Env): CallOutcome
}

sealed class CallOutcome {
    class Ok(val mapped: Mapped) : CallOutcome()
    /** [code] is a [ConnFail.code]. */
    class Fail(val code: String) : CallOutcome()
}
