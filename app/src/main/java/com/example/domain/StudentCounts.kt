package com.example.domain

/** The oral and written student counts of a new committee. */
object StudentCounts {
    /** Which counts were left empty (asked about before they are saved as 0). */
    fun missing(oral: String, written: String): List<String> =
        listOfNotNull(if (oral.isBlank()) "الشفوي" else null, if (written.isBlank()) "التحريري" else null)
}
