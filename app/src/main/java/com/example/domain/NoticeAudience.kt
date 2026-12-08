package com.example.domain

/** Who a notice goes to: aligned with the web app's 6 audience modes (NotificationComposer.tsx). */
enum class NoticeTo(val label: String) {
    ALL("للجميع"),
    GROUP("لفئة في اللجان"),
    COMMITTEE("ناس لجنة أو حفلة معينة"),
    ACCOUNT_ROLE("حسب نوع الحساب"),
    AVAILABLE("المتاحون في يوم"),
    PEOPLE("لأشخاص محددين")
}

object NoticeAudience {
    /** The categories (server `staffRole`): jobs on committees. */
    val GROUPS: List<Pair<String, String>> = listOf(
        "observer" to "المراقبون",
        "ceremony_sheikh" to "مشايخ الحفلات",
        "owner" to "مشايخ اللجان (أصحاب اللجان)"
    )

    val ACCOUNT_ROLES: List<Pair<String, String>> = listOf(
        "exams_manager" to "مديرو الحفلات والامتحانات",
        "committee_head" to "شيوخ اللجان (نوع الحساب)",
        "sheikh" to "الشيوخ"
    )

    /** Backward-compatible 3-mode overload. */
    fun of(to: NoticeTo, groups: Set<String>, people: Set<String>): Map<String, Any?>? =
        of(to, groups, people, committeeId = "", committeeRoles = emptySet(), accountRole = "", date = "")

    /** Full 6-mode audience builder matching server/routes/notifications.ts. */
    fun of(
        to: NoticeTo,
        groups: Set<String>,
        people: Set<String>,
        committeeId: String,
        committeeRoles: Set<String>,
        accountRole: String,
        date: String
    ): Map<String, Any?>? = when (to) {
        NoticeTo.ALL -> mapOf("kind" to "all")
        NoticeTo.GROUP -> when (groups.size) {
            0 -> null
            1 -> mapOf("kind" to "staffRole", "staffRole" to groups.first())
            else -> mapOf("kind" to "staffRole", "staffRoles" to GROUPS.map { it.first }.filter { it in groups })
        }
        NoticeTo.COMMITTEE -> if (committeeId.isBlank()) null else mapOf(
            "kind" to "committee",
            "committeeId" to committeeId,
            "committeeRoles" to if (committeeRoles.isEmpty()) listOf("owner", "observer", "ceremony_sheikh")
            else GROUPS.map { it.first }.filter { it in committeeRoles }
        )
        NoticeTo.ACCOUNT_ROLE -> if (accountRole.isBlank()) null else mapOf(
            "kind" to "accountRole",
            "accountRole" to accountRole
        )
        NoticeTo.AVAILABLE -> if (date.isBlank()) null else mapOf(
            "kind" to "available",
            "date" to date.trim()
        )
        NoticeTo.PEOPLE -> if (people.isEmpty()) null else mapOf("kind" to "users", "userIds" to people.toList())
    }

    fun heading(to: NoticeTo, pickedCount: Int): String = when (to) {
        NoticeTo.ALL -> "إرسال تنبيه للجميع"
        NoticeTo.GROUP -> "إرسال تنبيه لفئة"
        NoticeTo.COMMITTEE -> "إرسال تنبيه للجنة"
        NoticeTo.ACCOUNT_ROLE -> "إرسال تنبيه حسب الحساب"
        NoticeTo.AVAILABLE -> "إرسال تنبيه للمتاحين"
        NoticeTo.PEOPLE -> if (pickedCount == 1) "إرسال تنبيه لشخص" else "إرسال تنبيه لأشخاص"
    }
}
