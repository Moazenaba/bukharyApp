package com.example.domain

import com.example.data.model.Committee
import com.example.data.model.QuestionScoringItem

/**
 * «التصحيح» is split into five questions: each is ticked when its scoring is done, and «تم التصحيح» opens
 * after the last one (the server keeps the same rule and creates the five for a committee that has none).
 */
object ScoringQuestions {
    private val NAMES = listOf("الأول", "الثاني", "الثالث", "الرابع", "الخامس")

    fun defaults(): List<QuestionScoringItem> =
        NAMES.mapIndexed { i, n -> QuestionScoringItem(id = "q-${i + 1}", questionNumber = i + 1, label = "السؤال $n") }

    /** The committee's questions in order, or the five when it has none yet. */
    fun of(c: Committee): List<QuestionScoringItem> =
        c.scoringDetails.questions.sortedBy { it.questionNumber }.ifEmpty { defaults() }

    /** How many questions are still not scored. */
    fun left(c: Committee): Int = of(c).count { !it.completed }

    /**
     * The scoring stage after a question changes: completed by the last tick (once registration and the exam
     * are done), reopened by an untick while the aggregation hasn't started; null when it stays as it is.
     */
    fun stageAfter(stages: com.example.data.model.StagesMap, questions: List<QuestionScoringItem>): Boolean? {
        val allDone = questions.isNotEmpty() && questions.all { it.completed }
        val done = stages.scoring.completed
        val ready = stages.registration.completed && stages.exam.completed
        return when {
            allDone && ready && !done -> true
            !allDone && done && !stages.aggregation.completed -> false
            else -> null
        }
    }
}
