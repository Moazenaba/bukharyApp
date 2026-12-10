package com.example.reminders

import com.example.data.model.CeremonyAttendee
import com.example.data.model.CeremonyDetails
import com.example.data.model.Committee
import com.example.data.model.CommitteeStaff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderPlanTest {
    private val zone = ZoneId.of("Africa/Cairo")
    private fun ms(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()

    private fun committee(staff: List<String> = emptyList(), exam: String? = null, attendees: List<String> = emptyList(), cerDate: String = "", cerTime: String = "") =
        Committee(
            id = "c1", committeeNumber = 7, committeeName = "لجنة النور", examDate = exam,
            staff = staff.map { CommitteeStaff(id = it) },
            ceremonyDetails = CeremonyDetails(date = cerDate, time = cerTime, attendees = attendees.map { CeremonyAttendee(id = it) })
        )

    @Test
    fun `a sheikh on the committee gets the eve and the morning of the exam`() {
        val plan = ReminderPlan.plan(listOf(committee(staff = listOf("u1"), exam = "2026-12-20")), "u1", ms("2026-12-10T10:00"), zone)
        assertEquals(listOf(ms("2026-12-19T20:00"), ms("2026-12-20T07:00")), plan.map { it.atMillis })
        assertTrue(plan.all { it.committeeId == "c1" })
    }

    @Test
    fun `someone not on the committee gets nothing`() {
        assertTrue(ReminderPlan.plan(listOf(committee(staff = listOf("u2"), exam = "2026-12-20")), "u1", ms("2026-12-10T10:00"), zone).isEmpty())
    }

    @Test
    fun `reminders already past are dropped`() {
        val plan = ReminderPlan.plan(listOf(committee(staff = listOf("u1"), exam = "2026-12-20")), "u1", ms("2026-12-19T21:00"), zone)
        assertEquals(listOf("exam-day-c1"), plan.map { it.key })
    }

    @Test
    fun `a ceremony attendee gets the eve and an hour before`() {
        val plan = ReminderPlan.plan(listOf(committee(attendees = listOf("u1"), cerDate = "2026-12-25", cerTime = "17:30")), "u1", ms("2026-12-10T10:00"), zone)
        assertEquals(listOf(ms("2026-12-24T20:00"), ms("2026-12-25T16:30")), plan.map { it.atMillis })
    }

    @Test
    fun `no time means no hour-before reminder, and a bad date means nothing`() {
        val plan = ReminderPlan.plan(listOf(committee(attendees = listOf("u1"), cerDate = "2026-12-25")), "u1", ms("2026-12-10T10:00"), zone)
        assertEquals(listOf("cer-eve-c1"), plan.map { it.key })
        assertTrue(ReminderPlan.plan(listOf(committee(staff = listOf("u1"), exam = "قريبًا")), "u1", 0, zone).isEmpty())
    }
}
