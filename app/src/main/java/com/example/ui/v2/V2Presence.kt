package com.example.ui.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.remote.OnlineApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

/** «الآن», «من دقيقتين», «من 3 ساعات», «من يومين». */
fun agoText(iso: String?, now: Long = System.currentTimeMillis()): String {
    val at = iso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: return "لم يظهر بعد"
    val s = ((now - at) / 1000).coerceAtLeast(0)
    if (s < 90) return "الآن"
    val m = (s + 30) / 60
    if (m < 60) return if (m <= 2) "من دقيقتين" else "من $m دقيقة"
    val h = (m + 30) / 60
    if (h < 24) return when (h) { 1L -> "من ساعة"; 2L -> "من ساعتين"; else -> "من $h ساعات" }
    val d = (h + 12) / 24
    return when (d) { 1L -> "من يوم"; 2L -> "من يومين"; else -> "من $d أيام" }
}

/** Green within 2 minutes (the app pings every 15 seconds while open), amber within a day, grey otherwise. */
fun seenColor(iso: String?, now: Long = System.currentTimeMillis()): Color {
    val at = iso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: return Color(0xFFB0B7C3)
    val s = (now - at) / 1000
    return if (s < 120) Color(0xFF16A34A) else if (s < 86_400) Color(0xFFF59E0B) else Color(0xFFB0B7C3)
}

/** Compares "1.1.47" with "1.1.46" part by part (numbers, not text). */
fun compareVersions(a: String, b: String): Int {
    val x = a.split('.').map { it.trim().toIntOrNull() ?: 0 }
    val y = b.split('.').map { it.trim().toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(x.size, y.size)) {
        val c = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 })
        if (c != 0) return c
    }
    return 0
}

enum class AppVersionState { LATEST, OLD, NONE }

/** The person's Android app version: the last one they opened (null = never opened the app). */
fun androidVersionOf(p: OnlineApi.Presence?): String? =
    p?.androidVersion?.takeIf { it.isNotBlank() } ?: p?.appVersion?.takeIf { p?.platform == "android" && it.isNotBlank() }

/** Null when the latest published version isn't known yet. */
fun appVersionState(p: OnlineApi.Presence?, latest: String?): AppVersionState? {
    if (latest.isNullOrBlank()) return null
    val v = androidVersionOf(p) ?: return AppVersionState.NONE
    return if (compareVersions(v, latest) >= 0) AppVersionState.LATEST else AppVersionState.OLD
}

/** «التطبيق 1.1.47 (آخر إصدار ✓)», «التطبيق 1.1.45: نسخة قديمة (الأحدث 1.1.47)», «ما فتحش التطبيق لسه». */
fun appVersionText(p: OnlineApi.Presence?, latest: String?): String {
    val v = androidVersionOf(p) ?: return "ما فتحش التطبيق لسه"
    return when (appVersionState(p, latest)) {
        AppVersionState.LATEST -> "التطبيق $v (آخر إصدار ✓)"
        AppVersionState.OLD -> "التطبيق $v: نسخة قديمة (الأحدث $latest)"
        else -> "التطبيق $v"
    }
}

fun presenceLine(p: OnlineApi.Presence?, latest: String? = null): String = listOfNotNull(
    "آخر ظهور ${agoText(p?.lastSeenAt)}",
    appVersionText(p, latest),
    when {
        p == null -> null
        !p.hasDevice -> "مفيش موبايل متسجّل"
        p.notificationsEnabled == false -> "الإشعارات مقفولة"
        else -> null
    }
).joinToString(" · ")

/** A small dot that opens the person's app status (finger-sized touch area). */
@Composable
fun V2PresenceDot(p: OnlineApi.Presence?, name: String, latest: String? = null, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "حالة تطبيق $name: ${presenceLine(p, latest)}" },
        contentAlignment = Alignment.Center
    ) { Box(Modifier.size(12.dp).clip(CircleShape).background(seenColor(p?.lastSeenAt))) }
}

/**
 * One person's app: last seen, version, notifications, and a test notification that the phone itself
 * answers, so «وصل ✓» means it really arrived.
 */
@Composable
fun V2PresenceDialog(name: String, userId: String, initial: OnlineApi.Presence?, latest: String? = null, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var p by remember { mutableStateOf(initial) }
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(false) }
    // While a test waits for the phone's answer, look again every 4 seconds for a minute.
    LaunchedEffect(waiting) {
        if (!waiting) return@LaunchedEffect
        repeat(15) {
            delay(4000)
            val now = runCatching { OnlineApi.presence()[userId] }.getOrNull()
            if (now != null) p = now
            if (now?.testAckAt != null) { waiting = false; return@LaunchedEffect }
        }
        waiting = false
    }
    val test = p?.testSentAt?.let {
        when {
            p?.testAckAt != null -> "إشعار التجربة وصل ✓ (${agoText(p?.testAckAt)})"
            waiting -> "اتبعت، مستنيين الموبايل يرد…"
            else -> "آخر إشعار تجربة ما وصلش ✗"
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name, style = V2Type.heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("آخر ظهور: ${agoText(p?.lastSeenAt)}", style = V2Type.body)
                Text(appVersionText(p, latest), style = V2Type.bodyStrong, color = when (appVersionState(p, latest)) {
                    AppVersionState.LATEST -> Color(0xFF15803D)
                    AppVersionState.OLD -> Color(0xFFB45309)
                    else -> Color.Unspecified
                })
                if (p?.platform == "web") Text("آخر دخول كان من الموقع", style = V2Type.small)
                Text(
                    when {
                        p == null || !p!!.hasDevice -> "الإشعارات: مفيش موبايل متسجّل (ما فتحش التطبيق أو سجّل خروج)"
                        p!!.notificationsEnabled == false -> "الإشعارات: مقفولة من إعدادات الموبايل"
                        p!!.notificationsEnabled == true -> "الإشعارات: شغالة"
                        else -> "الإشعارات: غير معروف"
                    },
                    style = V2Type.body
                )
                test?.let { Text(it, style = V2Type.bodyStrong) }
                note?.let { Text(it, style = V2Type.small) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && !waiting, onClick = {
                busy = true
                note = null
                scope.launch {
                    try {
                        val (sent, reason) = OnlineApi.testPush(userId)
                        p = runCatching { OnlineApi.presence()[userId] }.getOrNull() ?: p
                        if (sent) waiting = true else note = reason
                    } catch (e: Exception) {
                        note = (e as? OnlineApi.ApiFailure)?.message ?: "تعذر الإرسال"
                    } finally {
                        busy = false
                    }
                }
            }) { Text(if (busy) "جارٍ الإرسال…" else "ابعت إشعار تجربة", style = V2Type.bodyStrong) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق", style = V2Type.body) } }
    )
}
