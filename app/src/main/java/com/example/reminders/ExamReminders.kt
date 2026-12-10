package com.example.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.model.Committee
import com.example.domain.Logistics
import com.example.push.PushNotifications
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/** One reminder this phone shows by itself (no internet needed when it is due). */
data class Reminder(val key: String, val atMillis: Long, val title: String, val body: String, val committeeId: String)

/**
 * Reminders for a person's own work: the exam of each committee they are on (the evening before at 8 pm and
 * that morning at 7 am), and each ceremony they attend (the evening before, and an hour before when its time
 * is known). Only what is still ahead is planned.
 */
object ReminderPlan {
    private val EVENING = LocalTime.of(20, 0)
    private val MORNING = LocalTime.of(7, 0)

    fun plan(committees: List<Committee>, userId: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Reminder> {
        val out = mutableListOf<Reminder>()
        fun at(d: LocalDate, t: LocalTime) = d.atTime(t).atZone(zone).toInstant().toEpochMilli()
        fun add(key: String, millis: Long, title: String, body: String, c: Committee) {
            if (millis > now) out += Reminder(key, millis, title, body, c.id)
        }
        for (c in committees) {
            val name = "لجنة ${c.committeeNumber}"
            val onStaff = c.staff.any { it.id == userId }
            val examDay = date(c.examDate)
            if (onStaff && examDay != null) {
                val place = Logistics.placeOf(c).ifBlank { "المكان المحدد" }
                add("exam-eve-${c.id}", at(examDay.minusDays(1), EVENING), "بكرة امتحان $name", "المكان: $place. افتح التطبيق للتفاصيل والخرائط.", c)
                add("exam-day-${c.id}", at(examDay, MORNING), "النهارده امتحان $name", "المكان: $place. ربنا ييسّر.", c)
            }
            val attending = c.ceremonyDetails.attendees.any { it.id == userId }
            val ceremonyDay = date(c.ceremonyDetails.date)
            if (attending && ceremonyDay != null) {
                val place = Logistics.ceremonyPlaceOf(c).ifBlank { "المكان المحدد" }
                val time = time(c.ceremonyDetails.time)
                val whenText = time?.let { " الساعة ${it.format(DateTimeFormatter.ofPattern("h:mm"))}" }.orEmpty()
                add("cer-eve-${c.id}", at(ceremonyDay.minusDays(1), EVENING), "بكرة حفل $name", "المكان: $place$whenText.", c)
                if (time != null) add("cer-hour-${c.id}", at(ceremonyDay, time) - 3_600_000, "الحفل بعد ساعة", "حفل $name في $place$whenText.", c)
            }
        }
        return out
    }

    private fun date(s: String?): LocalDate? = s?.trim()?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private fun time(s: String?): LocalTime? = s?.trim()?.takeIf { it.isNotEmpty() }?.let { t ->
        runCatching { LocalTime.parse(t.padStart(5, '0').take(5)) }.getOrNull()
    }
}

/** Shows one planned reminder. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        PushNotifications.show(
            applicationContext,
            inputData.getString("title") ?: return Result.success(),
            inputData.getString("body").orEmpty(),
            "info",
            inputData.getString("committeeId")
        )
        return Result.success()
    }
}

object ExamReminders {
    private const val TAG = "exam_reminder"

    /** Replaces the planned reminders with [committees]' (called after each load). */
    fun schedule(context: Context, committees: List<Committee>, userId: String) {
        try {
            val wm = WorkManager.getInstance(context)
            val plan = ReminderPlan.plan(committees, userId, System.currentTimeMillis())
            wm.cancelAllWorkByTag(TAG)
            val now = System.currentTimeMillis()
            for (r in plan) {
                val req = OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(r.atMillis - now, TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf("title" to r.title, "body" to r.body, "committeeId" to r.committeeId))
                    .addTag(TAG)
                    .build()
                wm.enqueueUniqueWork("reminder-${r.key}", ExistingWorkPolicy.REPLACE, req)
            }
        } catch (e: IllegalStateException) {
            // WorkManager not set up (unit tests): no reminders.
        }
    }

    fun cancelAll(context: Context) {
        try { WorkManager.getInstance(context).cancelAllWorkByTag(TAG) } catch (_: IllegalStateException) { }
    }
}
