package com.example.domain

import com.example.data.model.Committee

/** Completing «the stage each committee is at» for several committees at once (admins, from the committees list). */
object BulkStages {
    /** The server action behind each stage (server/workflow.ts STAGE_ACTION). */
    fun right(stage: String): String = when (stage) {
        "registration", "exam" -> "committees.reception"
        "scoring", "aggregation", "review" -> "committees.scoring"
        else -> "committees.finalize"
    }

    /** The administrative steps in order (server LIFECYCLE): key, label, and who takes it («admin» or «manager»). */
    val LIFECYCLE: List<Triple<String, String, String?>> = listOf(
        Triple("draft", "إنشاء", null),
        Triple("sent_to_manager", "إرسال للمدير", "admin"),
        Triple("observers_open", "السماح بالمراقبين", "admin"),
        Triple("active", "تفعيل", "manager"),
        Triple("observed", "تمت المراقبة", "manager"),
        Triple("accredited", "الاعتماد", "admin"),
        Triple("ceremony_done", "تمت الحفلة", "manager"),
    )

    /** The next administrative step of [lifecycle], or null at the end. */
    fun nextStep(lifecycle: String): Triple<String, String, String?>? {
        val at = LIFECYCLE.indexOfFirst { it.first == lifecycle }.let { if (it < 0) LIFECYCLE.indexOfFirst { s -> s.first == "active" } else it }
        return LIFECYCLE.getOrNull(at + 1)
    }

    /**
     * Each committee with its next administrative step, when the person may take it ([may] gets «admin» or «manager»).
     * The label says the step (e.g. «تفعيل»).
     */
    fun planSteps(committees: List<Committee>, may: (by: String) -> Boolean): List<Pair<Committee, Triple<String, String, String?>>> =
        committees.mapNotNull { c -> nextStep(c.lifecycle)?.takeIf { s -> s.third != null && may(s.third!!) }?.let { c to it } }

    /** Each committee with the stage it is at, when it has one and [may] change it; finished committees are left out. */
    fun plan(committees: List<Committee>, may: (stage: String, committeeId: String) -> Boolean): List<Pair<Committee, String>> =
        committees.mapNotNull { c ->
            val key = STAGE_ORDER.firstOrNull { !c.stages.getStage(it).completed } ?: return@mapNotNull null
            // «التصحيح» is taken by ticking its five questions, not from here.
            if (key == "scoring" && ScoringQuestions.left(c) > 0) return@mapNotNull null
            if (may(key, c.id)) c to key else null
        }
}
