package com.example.domain

import com.example.data.model.Committee
import com.example.data.model.CommitteeStaff
import com.example.data.model.StagesMap
import com.example.ui.v2.V2Filter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkStagesTest {
    private fun committee(id: String, doneUpTo: Int, exam: String? = null, staff: List<CommitteeStaff> = emptyList()): Committee {
        var stages = StagesMap()
        STAGE_ORDER.take(doneUpTo).forEach { stages = stages.updateStage(it, true) }
        return Committee(id = id, committeeNumber = 1, committeeName = "ل", stages = stages, examDate = exam, staff = staff)
    }

    @Test
    fun `each committee gets the stage it is at, finished ones and ones without the right are left out`() {
        val plan = BulkStages.plan(listOf(committee("a", 0), committee("b", 3), committee("done", STAGE_ORDER.size), committee("no", 5))) { key, id -> id != "no" }
        assertEquals(listOf("a" to STAGE_ORDER[0], "b" to STAGE_ORDER[3]), plan.map { it.first.id to it.second })
    }

    @Test
    fun `today and no-observer filters`() {
        val today = "2026-12-10"
        assertTrue(V2Filter.TODAY.extra(committee("a", 0, exam = today), today))
        assertFalse(V2Filter.TODAY.extra(committee("a", 0, exam = "2026-12-11"), today))
        assertTrue(V2Filter.NO_OBSERVER.extra(committee("a", 0, exam = "2026-12-11"), today))
        assertFalse(V2Filter.NO_OBSERVER.extra(committee("a", 0, exam = "2026-12-11", staff = listOf(CommitteeStaff(id = "o", role = "sheikh"))), today))
        // The exam is past: no observer is needed any more.
        assertFalse(V2Filter.NO_OBSERVER.extra(committee("a", 0, exam = "2026-12-01"), today))
    }

    @Test
    fun `the next administrative step, only for whoever takes it`() {
        val draft = committee("d", 0).copy(lifecycle = "draft")
        val open = committee("o", 0).copy(lifecycle = "observers_open")
        val active = committee("a", 0).copy(lifecycle = "active")
        val over = committee("x", 0).copy(lifecycle = "ceremony_done")
        val all = listOf(draft, open, active, over)
        assertEquals(listOf("d" to "sent_to_manager"), BulkStages.planSteps(all) { it == "admin" }.map { it.first.id to it.second.first })
        assertEquals(listOf("o" to "active", "a" to "observed"), BulkStages.planSteps(all) { it == "manager" }.map { it.first.id to it.second.first })
        assertEquals("تفعيل", BulkStages.nextStep("observers_open")?.second)
        // An unknown value reads as «active», like the server.
        assertEquals("observed", BulkStages.nextStep("??")?.first)
    }
}

class StudentCountsTest {
    @Test
    fun `empty counts are named, filled ones are not`() {
        assertEquals(listOf("الشفوي", "التحريري"), StudentCounts.missing("", " "))
        assertEquals(listOf("التحريري"), StudentCounts.missing("12", ""))
        assertEquals(emptyList<String>(), StudentCounts.missing("0", "3"))
    }
}
