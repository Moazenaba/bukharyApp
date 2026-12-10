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

    /** Each committee with the stage it is at, when it has one and [may] change it; finished committees are left out. */
    fun plan(committees: List<Committee>, may: (stage: String, committeeId: String) -> Boolean): List<Pair<Committee, String>> =
        committees.mapNotNull { c ->
            val key = STAGE_ORDER.firstOrNull { !c.stages.getStage(it).completed } ?: return@mapNotNull null
            if (may(key, c.id)) c to key else null
        }
}
