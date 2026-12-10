package com.example.monitor

import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.example.BuildConfig
import com.example.data.remote.ApiClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant

/**
 * Who this app is, sent with every request (server/routes/monitor.ts): platform, version, phone, and
 * whether notifications are allowed. The administration sees it next to each person.
 */
object ClientInfo {
    @Volatile var notificationsEnabled: Boolean? = null
        private set

    val device: String = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}".trim().take(120)

    /** Read again on start and whenever the app comes back (the person may have changed it in the settings). */
    fun refresh(context: Context) {
        notificationsEnabled = try { NotificationManagerCompat.from(context).areNotificationsEnabled() } catch (_: Exception) { null }
    }

    fun headers(): Map<String, String> = buildMap {
        put("X-App-Platform", "android")
        put("X-App-Version", BuildConfig.VERSION_NAME)
        // Headers are ASCII only: the device name is kept to printable ASCII.
        put("X-Device", device.map { if (it.code in 32..126) it else '?' }.joinToString(""))
        notificationsEnabled?.let { put("X-Notifications", if (it) "1" else "0") }
    }
}

/**
 * The app's error log: errors, edit conflicts, failed syncs and crashes go to the server (POST /api/monitor/logs),
 * where the super admin reads them. Entries wait in a small file while the phone is offline, and a crash is
 * written before the app dies and sent on the next start. Never throws.
 */
object AppLog {
    private const val FILE = "pending_logs.json"
    private const val MAX = 100
    private var dir: File? = null
    private val lock = Any()
    private val lastSeen = HashMap<String, Long>()

    fun init(context: Context) {
        dir = context.filesDir
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try {
                report("crash", "crash", "${e.javaClass.name}: ${e.message}\n${e.stackTraceToString().take(3500)}", mapOf("thread" to thread.name))
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, e)
        }
    }

    /** [level]: crash, error, warn or info. The same message is kept once a minute at most. */
    fun report(level: String, kind: String, message: String, context: Map<String, Any?> = emptyMap()) {
        try {
            val key = "$kind|${message.take(200)}"
            val now = System.currentTimeMillis()
            synchronized(lock) {
                if (level != "crash" && now - (lastSeen[key] ?: 0L) < 60_000) return
                lastSeen[key] = now
                val list = read()
                list.put(JSONObject().apply {
                    put("level", level); put("kind", kind.take(60)); put("message", message.take(4000).ifBlank { kind })
                    put("at", Instant.ofEpochMilli(now).toString())
                    if (context.isNotEmpty()) put("context", JSONObject(context.mapValues { (_, v) -> v?.toString()?.take(500) }))
                })
                val kept = if (list.length() > MAX) JSONArray((list.length() - MAX until list.length()).map { list.get(it) }) else list
                write(kept)
            }
        } catch (_: Throwable) {
        }
    }

    fun hasPending(): Boolean = synchronized(lock) { read().length() > 0 }

    /** Sends what waits, 50 at a time. Blocking: call off the main thread. */
    fun flush() {
        try {
            val batch = synchronized(lock) {
                val list = read()
                if (list.length() == 0) return
                JSONArray((0 until minOf(50, list.length())).map { list.get(it) })
            }
            val res = ApiClient.send("POST", "api/monitor/logs", JSONObject().put("entries", batch).toString())
            // Sent, or refused as malformed (sending it again would never succeed): drop that batch.
            if (res.code != null && (res.code in 200..299 || res.code == 400)) synchronized(lock) {
                val list = read()
                write(JSONArray((batch.length() until list.length()).map { list.get(it) }))
            }
        } catch (_: Throwable) {
        }
    }

    private fun file(): File? = dir?.let { File(it, FILE) }
    private fun read(): JSONArray = try { file()?.takeIf { it.exists() }?.readText()?.let { JSONArray(it) } ?: JSONArray() } catch (_: Exception) { JSONArray() }
    private fun write(a: JSONArray) { try { file()?.writeText(a.toString()) } catch (_: Exception) { } }
}

/**
 * The dot at the top: green when the server answered lately and the data is current, amber when the server
 * answers but the data is not (a sync failed, or edits wait to be sent), red with no internet or no answer.
 */
enum class Health(val label: String) {
    GREEN("متصل والبيانات محدّثة"),
    AMBER("متصل، بس البيانات مش محدّثة بالكامل"),
    RED("مش متصل بالخادم");

    companion object {
        /** No answer for this long turns the dot red (the app pings every 15 seconds). */
        const val STALE_MS = 45_000L

        fun of(network: Boolean, lastOkAt: Long, lastFailed: Boolean, syncOk: Boolean, unsent: Int, now: Long): Health = when {
            !network -> RED
            lastOkAt == 0L || lastFailed && now - lastOkAt > STALE_MS || now - lastOkAt > STALE_MS * 2 -> RED
            !syncOk || unsent > 0 -> AMBER
            else -> GREEN
        }
    }
}
