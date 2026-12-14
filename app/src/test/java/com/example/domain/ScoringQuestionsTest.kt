package com.example.domain

import com.example.data.model.Committee
import com.example.data.model.ScoringDetails
import com.example.data.model.StagesMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoringQuestionsTest {
    private fun stages(doneUpTo: Int): StagesMap {
        var s = StagesMap()
        STAGE_ORDER.take(doneUpTo).forEach { s = s.updateStage(it, true) }
        return s
    }

    private fun committee(doneUpTo: Int, ticked: Int?): Committee {
        val qs = ticked?.let { n -> ScoringQuestions.defaults().mapIndexed { i, q -> q.copy(completed = i < n) } } ?: emptyList()
        return Committee(id = "c", committeeNumber = 1, committeeName = "ل", stages = stages(doneUpTo), scoringDetails = ScoringDetails(questions = qs))
    }

    @Test
    fun `a committee without questions gets the five`() {
        val c = committee(2, null)
        assertEquals(listOf("السؤال الأول", "السؤال الثاني", "السؤال الثالث", "السؤال الرابع", "السؤال الخامس"), ScoringQuestions.of(c).map { it.label })
        assertEquals(5, ScoringQuestions.left(c))
    }

    @Test
    fun `the last tick completes scoring and an untick reopens it`() {
        val all = ScoringQuestions.defaults().map { it.copy(completed = true) }
        assertEquals(true, ScoringQuestions.stageAfter(stages(2), all))
        // Not before the exam is done.
        assertNull(ScoringQuestions.stageAfter(stages(1), all))
        val four = all.mapIndexed { i, q -> if (i == 4) q.copy(completed = false) else q }
        assertNull(ScoringQuestions.stageAfter(stages(2), four))
        assertEquals(false, ScoringQuestions.stageAfter(stages(3), four))
        // Once the aggregation started, scoring stays done.
        assertNull(ScoringQuestions.stageAfter(stages(4), four))
    }

    @Test
    fun `bulk completion skips scoring until its questions are ticked`() {
        val plan = BulkStages.plan(listOf(committee(2, 3), committee(2, 5).copy(id = "ready"))) { _, _ -> true }
        assertEquals(listOf("ready" to "scoring"), plan.map { it.first.id to it.second })
    }
}
