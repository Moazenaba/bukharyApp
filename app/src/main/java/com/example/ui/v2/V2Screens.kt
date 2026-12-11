package com.example.ui.v2

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import com.example.BuildConfig
import com.example.data.model.Exam
import com.example.data.model.UserRole
import com.example.ui.components.UiMessages
import com.example.update.AppUpdater
import com.example.update.UpdateStatus
import com.example.update.UpdateText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Groups
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.data.model.Committee
import com.example.data.remote.AppSettings
import com.example.data.remote.Permissions
import com.example.data.remote.OnlineApi
import com.example.data.remote.StaffUserDto
import com.example.domain.BulkStages
import com.example.domain.NoticeTime
import com.example.data.model.NotificationItem
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Outbox
import com.example.domain.AuditText
import com.example.domain.NoticeAudience
import com.example.domain.NoticeTo
import com.example.domain.DayText
import com.example.domain.FeedKind
import com.example.domain.Logistics
import com.example.domain.NextStep
import com.example.domain.StepKind
import com.example.domain.TodayFeedBuilder
import com.example.domain.v2.V2Stages
import com.example.domain.v2.V2Tool
import com.example.ui.AppNavScreen
import com.example.ui.components.Overdue

/** Every V2 page scrolls the same way: one column, 16dp sides, 14dp between blocks. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun V2Scroll(content: LazyListScope.() -> Unit) {
    val list = @Composable {
        // On a tablet the column stays phone-wide and centred, instead of stretching rows across the screen.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.fillMaxHeight().widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp),
                content = { Spaced(this).content() }
            )
        }
    }
    val refresh = LocalV2Refresh.current
    if (refresh == null) { list(); return }
    // Pull down to sync now, as in any app; the spinner stays until the sync answers.
    var refreshing by remember { mutableStateOf(false) }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { refreshing = true; refresh { refreshing = false } },
        modifier = Modifier.fillMaxSize()
    ) { list() }
}

/**
 * Each block of a screen (`item`) sits [V2Gap] below the one before; rows of a long list (`items`, see [v2Rows])
 * touch, so together they read as one sheet.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private class Spaced(private val inner: LazyListScope) : LazyListScope by inner {
    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        inner.item(key, contentType) {
            val scope = this
            Box(Modifier.padding(top = V2Gap)) { scope.content() }
        }
    }
}

private fun canOn(action: String, committeeId: String) = Permissions.canOn(action, committeeId)

private fun isLate(c: Committee, late: Set<String>) = c.id in late

private fun lateIds(data: V2Data): Map<String, Overdue.Item> =
    Overdue.committees(data.committees, AppSettings.current.overdueDays, data.tasks, data.today).associateBy { it.committee.id }

/** The row of a committee in any list: number, name, place and its stage. */
@Composable
fun V2CommitteeRow(c: Committee, late: Overdue.Item?, onOpen: () -> Unit, showSteps: Boolean = false, today: String = "", picked: Boolean? = null) {
    val observer = Permissions.observingOn(c.id).isNotEmpty() && !Permissions.inScope(c.id)
    val place = Logistics.placeOf(c)
    val exam = c.examDate?.take(10)?.takeIf { it.isNotBlank() && !c.stages.getStage("exam").completed }
    val sub = listOfNotNull(exam?.let { "الامتحان ${DayText.relative(it, today)}" }, place.ifBlank { null }).joinToString(" · ")
    V2Row(
        title = c.committeeName,
        subtitle = sub,
        mark = {
            if (picked != null) Icon(if (picked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null, tint = if (picked) LocalV2.current.leaf else LocalV2.current.muted)
            else V2Mark(c.committeeNumber.toString(), late = late != null)
        },
        // The state sits under the text, so a place name is never broken to make room for it.
        onClick = onOpen,
        selected = picked,
        multiple = picked != null,
        under = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(Modifier.height(2.dp))
                when {
                    observer -> V2Tag("مراقب", V2Tone.WATCH)
                    late != null -> V2Tag("متأخرة", V2Tone.LATE)
                    V2Stages.current(c) == null -> V2Tag("اكتملت", V2Tone.DONE)
                    else -> V2Tag(V2Stages.label(c), V2Tone.WAIT)
                }
                if (showSteps) V2Steps(com.example.domain.STAGE_ORDER.count { c.stages.getStage(it).completed })
            }
        }
    )
}

// ------------------------------------------------------------------------------------------- الآن

@Composable
fun V2NowScreen(data: V2Data, actions: V2Actions, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val feed = remember(data.committees, data.tasks, data.today) {
        TodayFeedBuilder.build(data.committees, data.tasks, data.user.id, ::canOn, data.today)
    }
    val late = remember(data.committees, data.tasks, data.today) { lateIds(data) }
    // The hero is what needs me most among what is due (late, today, or a step with no day): a step I can do,
    // then an exam, then a ceremony, then a task — late before on time. Everything else is «قادم».
    val (hero, rest) = remember(feed) {
        val all = listOfNotNull(feed.now) + feed.later
        val weight = mapOf(FeedKind.ACTION to 0, FeedKind.EXAM to 1, FeedKind.CEREMONY to 2, FeedKind.TASK to 3)
        val due = all.filter { it.overdue || it.today || it.date.isBlank() }
        val pick = due.minWithOrNull(compareBy<com.example.domain.FeedItem>({ weight[it.kind] }, { if (it.overdue) 0 else 1 })) ?: all.firstOrNull()
        pick to all.filter { it !== pick }
    }
    var confirmStep by remember { mutableStateOf(false) }
    val undo = LocalV2Undo.current
    val confirmed = rememberV2Confirm()
    // A first-time tip, shown once and remembered on the phone: what the big card is, and where the rest is.
    val prefs = remember { context.getSharedPreferences("bukhari_ui", android.content.Context.MODE_PRIVATE) }
    var tipSeen by remember { mutableStateOf(runCatching { prefs.getBoolean("v2_tip_now", false) }.getOrDefault(false)) }
    V2Scroll {
        if (!tipSeen && hero != null) item(key = "tip") {
            V2Group {
                V2Row(
                    "أول مرة هنا؟", "الكارت الكبير فيه ما هو مطلوب منك الآن، وزرار واحد ملوّن لتنفيذه. باقي المواعيد تحته.",
                    mark = { V2Mark(icon = Icons.Default.Info) },
                    trailing = {
                        TextButton(onClick = { tipSeen = true; runCatching { prefs.edit().putBoolean("v2_tip_now", true).apply() } }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("تمام", style = V2Type.smallStrong, color = LocalV2.current.ink)
                        }
                    }
                )
            }
        }
        item(key = "now") {
            val now = hero
            if (now == null && data.loading && data.isOnline && data.committees.isEmpty()) {
                V2Skeleton(3)
            } else if (now == null) {
                V2Empty("لا يوجد ما هو مطلوب منك الآن", "أول ما يُسند إليك امتحان أو حفل أو مهمة ستجده هنا.")
            } else {
                val committee = now.committeeId?.let { id -> data.committees.firstOrNull { it.id == id } }
                val step = committee?.let { NextStep.of(it) { a -> canOn(a, it.id) } }
                val whenText = listOf(DayText.relative(now.date, data.today)).filter { it.isNotBlank() }.joinToString(" · ")
                // Title says what to do; the line under it says which committee and when (no «#», no repeats).
                val title = when {
                    committee == null -> now.title
                    now.kind == FeedKind.ACTION -> now.title.replace(Regex("^لجنة #\\d+:\\s*"), "")
                    else -> now.title.replace("لجنة #", "لجنة ")
                }
                val meta = listOfNotNull(
                    committee?.takeIf { now.kind == FeedKind.ACTION }?.let { "لجنة ${it.committeeNumber}" },
                    committee?.committeeName?.takeIf { it.isNotBlank() && now.kind != FeedKind.ACTION },
                    whenText.ifBlank { null }
                ).joinToString(" · ")
                V2NowCard(meta = meta.ifBlank { "مطلوب منك" }, title = title, time = now.time) {
                    if (now.place.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Place, null, tint = LocalV2.current.onHero)
                            Text(now.place, style = V2Type.bodyStrong, color = LocalV2.current.onHero)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            now.kind == FeedKind.TASK && now.taskId != null ->
                                V2Button("تمت المهمة", {
                                    actions.toggleTask(now.taskId)
                                    confirmed()
                                    undo.offer("اتعلّمت «${now.title}» كمنجزة") { actions.toggleTask(now.taskId) }
                                }, Modifier.weight(1f), kind = V2ButtonKind.CTA, icon = Icons.Default.CheckCircle)
                            step != null && committee != null && step.canDo && step.oneTap && now.kind == FeedKind.ACTION ->
                                V2Button("تم، أكّد", { confirmStep = true }, Modifier.weight(1f), kind = V2ButtonKind.CTA, icon = Icons.Default.CheckCircle)
                            committee != null -> V2Button("افتح اللجنة", { onOpen(committee.id) }, Modifier.weight(1f), kind = V2ButtonKind.CTA)
                        }
                        Logistics.mapsUrl(now.place)?.let { url ->
                            V2Button("الخرائط", { V2Intents.open(context, url) }, Modifier.weight(1f), kind = V2ButtonKind.ON_HERO, icon = Icons.Default.Place)
                        }
                    }
                    // Never offer to call yourself: the head sees this card too.
                    if (now.headPhone.isNotBlank() && committee?.let { Logistics.headOf(it)?.id } != data.user.id) {
                        V2Button("اتصال بشيخ اللجنة ${now.headName}".trim(), { V2Intents.call(context, now.headPhone) }, Modifier.fillMaxWidth(), kind = V2ButtonKind.ON_HERO, icon = Icons.Default.Phone)
                    }
                }
            }
        }
        // Due today (or already late) is said apart from what is coming, so «later» never hides «now».
        val (dueNow, later) = rest.partition { it.overdue || it.today || it.date.isBlank() }
        if (dueNow.isNotEmpty()) {
            item(key = "due-title") { V2Section("مطلوب اليوم") }
            v2Rows(dueNow, key = { "due-${it.key}" }) { f -> V2FeedRow(f, data, onOpen) }
        }
        if (later.isNotEmpty()) {
            item(key = "later-title") { V2Section("قادم") }
            v2Rows(later, key = { "later-${it.key}" }) { f -> V2FeedRow(f, data, onOpen) }
        }
        if (hero != null && rest.size < 4) item(key = "all-done") {
            Text("هذا كل ما عليك الآن.", style = V2Type.small, color = LocalV2.current.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        }
        val shownAbove = (listOfNotNull(hero) + rest).mapNotNull { it.committeeId }.toSet()
        val mine = data.committees.filter { (Permissions.inScope(it.id) || Permissions.observingOn(it.id).isNotEmpty()) && it.id !in shownAbove }
        if (mine.isNotEmpty() && data.user.role.roleKey == "committee_head") {
            item(key = "mine-title") { V2Section("لجانك") }
            item(key = "mine") {
                V2Group {
                    mine.sortedBy { it.committeeNumber }.forEachIndexed { i, c ->
                        if (i > 0) V2Divider()
                        V2CommitteeRow(c, late[c.id], { onOpen(c.id) }, showSteps = true, today = data.today)
                    }
                }
            }
        }
    }
    // A stage step can't be taken back from here, so the hero asks first — the same as the committee screen.
    val stepCommittee = hero?.committeeId?.let { id -> data.committees.firstOrNull { it.id == id } }
    val heroStep = stepCommittee?.let { c -> NextStep.of(c) { a -> canOn(a, c.id) } }
    if (confirmStep && stepCommittee != null && heroStep != null) {
        AlertDialog(
            onDismissRequest = { confirmStep = false },
            title = { Text(heroStep.title, style = V2Type.heading) },
            text = { Text("لجنة ${stepCommittee.committeeNumber}. بعد التأكيد مش هتقدر ترجعها من هنا.", style = V2Type.body) },
            confirmButton = { TextButton(onClick = { confirmStep = false; actions.oneTap(stepCommittee, heroStep); confirmed(); UiMessages.show("تم تسجيل: ${heroStep.title}") }) { Text("تأكيد", style = V2Type.bodyStrong) } },
            dismissButton = { TextButton(onClick = { confirmStep = false }) { Text("إلغاء", style = V2Type.body) } }
        )
    }
}

// ------------------------------------------------------------------------------------------- لوحة الإدارة

@Composable
fun V2BoardScreen(data: V2Data, onOpen: (String) -> Unit, onShow: (V2Filter) -> Unit, onPeople: () -> Unit) {
    val p = LocalV2.current
    val late = remember(data.committees, data.tasks, data.today) { lateIds(data) }
    val counts = remember(data.committees) { V2Stages.counts(data.committees) }
    val examsToday = data.committees.count { it.examDate?.take(10) == data.today && !it.stages.getStage("exam").completed }
    val pending = data.staff.count { it.status == "pending" && it.role != "super_admin" }
    V2Scroll {
        item(key = "hero") {
            if (late.isNotEmpty()) {
                V2NowCard("مهلة كل مرحلة ${AppSettings.current.overdueDays} أيام", v2Count(late.size, "لجنة متأخرة", "لجنتين متأخرتين", "لجان متأخرة", "لجنة متأخرة")) {
                    V2Button("عرض المتأخر", { onShow(V2Filter.LATE) }, Modifier.fillMaxWidth(), kind = V2ButtonKind.CTA)
                }
            } else if (pending > 0) {
                // Nothing is late: the next thing that waits on the admin is people asking to join.
                V2NowCard("راجعهم واقبل أو اعتذر", v2Count(pending, "طلب انضمام مستني", "طلبين انضمام مستنيين", "طلبات انضمام مستنية", "طلب انضمام مستني")) {
                    V2Button("راجع الطلبات", onPeople, Modifier.fillMaxWidth(), kind = V2ButtonKind.CTA)
                }
            } else if (examsToday > 0) {
                V2NowCard("لا توجد لجان متأخرة", v2Count(examsToday, "امتحان اليوم", "امتحانان اليوم", "امتحانات اليوم", "امتحان اليوم")) {
                    V2Button("عرض امتحانات اليوم", { onShow(V2Filter.TODAY) }, Modifier.fillMaxWidth(), kind = V2ButtonKind.CTA)
                }
            } else {
                V2NowCard("كل اللجان تسير في مواعيدها", "لا يوجد ما ينتظرك")
            }
        }
        // Only what has something in it: a «0» row says nothing and opens nothing. The join request is not repeated
        // while the main card above already says «طلب انضمام مستني».
        val rows = buildList<Triple<String, Int, () -> Unit>> {
            if (late.isNotEmpty()) add(Triple("لجان متأخرة", late.size, { onShow(V2Filter.LATE) }))
            if (examsToday > 0) add(Triple("امتحانات اليوم", examsToday, { onShow(V2Filter.TODAY) }))
            val noObserver = data.committees.count { V2Filter.NO_OBSERVER.extra(it, data.today) }
            if (noObserver > 0) add(Triple("لجان من غير مراقب", noObserver, { onShow(V2Filter.NO_OBSERVER) }))
            if (pending > 0 && late.isNotEmpty()) add(Triple("طلبات انضمام", pending, { onPeople() }))
        }
        if (rows.isNotEmpty()) item(key = "stats") {
            V2Group {
                rows.forEachIndexed { i, (label, n, open) ->
                    if (i > 0) V2Divider(inset = 16.dp)
                    V2Row(label, onClick = open, actionLabel = "عرض",
                        trailing = { Text(n.toString(), style = V2Type.number, color = if (label == "لجان متأخرة") p.brick else p.muted) })
                }
            }
        }
        item(key = "stages-title") { V2Section("المراحل") }
        item(key = "stages") {
            V2Group {
                V2Stages.Group.values().filter { (counts[it] ?: 0) > 0 }.forEachIndexed { i, g ->
                    if (i > 0) V2Divider(inset = 16.dp)
                    val f = V2Filter.values().first { it.group() == g }
                    V2Row(
                        title = g.label, onClick = { onShow(f) }, actionLabel = "عرض اللجان",
                        trailing = { Text((counts[g] ?: 0).toString(), style = V2Type.number, color = p.muted) }
                    )
                }
            }
        }
        if (late.isNotEmpty()) {
            item(key = "late-title") { V2Section("الأكثر تأخرًا") }
            item(key = "late") {
                V2Group {
                    late.values.sortedByDescending { it.days }.take(5).forEachIndexed { i, item ->
                        if (i > 0) V2Divider()
                        V2Row(
                            title = item.committee.committeeName,
                            subtitle = item.reason,
                            mark = { V2Mark(item.committee.committeeNumber.toString(), late = true) },
                            trailing = { Text(DayText.daysWord(item.days), style = V2Type.smallStrong, color = p.brick) },
                            onClick = { onOpen(item.committee.id) }
                        )
                    }
                }
            }
        }
    }
}


// ------------------------------------------------------------------------------------------- القوائم

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun V2CommitteeListScreen(data: V2Data, actions: V2Actions, onOpen: (String) -> Unit, filter: V2Filter, onFilter: (V2Filter) -> Unit, mineOnly: Boolean) {
    var query by rememberSaveable { mutableStateOf("") }
    var addingCommittee by remember { mutableStateOf(false) }
    val canCreate = !mineOnly && Permissions.can("committees.create")
    // An admin can pick several committees and complete the stage each one is at, in one go (with undo).
    val canBulk = !mineOnly && (com.example.domain.v2.V2Tools.isAdmin(data.user.role.roleKey) || Permissions.can("lifecycle.manager"))
    var picking by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var confirmBulk by remember { mutableStateOf(false) }
    val undo = LocalV2Undo.current
    val late = remember(data.committees, data.tasks, data.today) { lateIds(data) }
    val base = data.committees
    val shown = remember(base, query, filter, late, mineOnly, data.today) { base.filter { c ->
        V2Stages.matches(c, query) && when (filter) {
            V2Filter.ALL -> true
            V2Filter.LATE -> c.id in late
            V2Filter.TODAY, V2Filter.NO_OBSERVER -> filter.extra(c, data.today)
            else -> V2Stages.groupOf(c) == filter.group()
        }
    }.sortedWith(
        // A sheikh's own list: the nearest exam first. The full list: late first, then by number.
        if (mineOnly) compareBy<Committee> { it.examDate?.take(10)?.takeIf { d -> d.isNotBlank() && d >= data.today } ?: "9999" }.thenBy { it.committeeNumber }
        else compareByDescending<Committee> { it.id in late }.thenBy { it.committeeNumber }
    ) }
    V2Scroll {
        if (canCreate) {
            item(key = "add-committee") {
                V2Button(
                    text = "إضافة لجنة جديدة",
                    onClick = { addingCommittee = true },
                    kind = V2ButtonKind.CTA,
                    icon = Icons.Default.Add,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        // Search and filters show for a long list — and always while a filter is on, so it can be seen and cleared.
        if (base.size > 6 || filter != V2Filter.ALL) {
            item(key = "search") {
                V2SearchField(query, { query = it }, "رقم اللجنة أو اسمها أو الشيخ")
            }
            item(key = "chips") {
                FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    V2Filter.values().forEach { f ->
                        val n = when (f) {
                            V2Filter.ALL -> base.size
                            V2Filter.LATE -> late.size
                            V2Filter.TODAY -> base.count { f.extra(it, data.today) }
                            V2Filter.NO_OBSERVER -> if (mineOnly) 0 else base.count { f.extra(it, data.today) }
                            else -> base.count { V2Stages.groupOf(it) == f.group() }
                        }
                        if (f == V2Filter.ALL || n > 0 || f == filter) V2Chip("${f.label} $n", f == filter) { onFilter(f) }
                    }
                }
            }
        }
        if (base.isEmpty() && data.loading && data.isOnline) item(key = "loading") { V2Skeleton() }
        else if (shown.isEmpty()) item(key = "empty") {
            V2Empty(
                if (base.isEmpty()) (if (mineOnly) "لم تُسند إليك لجنة بعد" else "لا توجد لجان في هذه الدورة") else "لا توجد لجنة مطابقة للبحث",
                if (base.isEmpty()) "أول ما تتسند لك لجنة هيوصلك إشعار وتظهر هنا." else "جرّب رقم اللجنة أو امسح التصفية."
            )
        } else {
            if (canBulk) item(key = "bulk") {
                if (!picking) V2Button("تحديد أكتر من لجنة", { picking = true; picked = emptySet() }, Modifier.fillMaxWidth(), kind = V2ButtonKind.SOLID, icon = Icons.Default.CheckCircle)
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    V2Button("تنفيذ (${picked.size})", { if (picked.isNotEmpty()) confirmBulk = true }, Modifier.weight(1f), kind = V2ButtonKind.CTA)
                    V2Button(if (picked.size == shown.size) "إلغاء الكل" else "الكل", { picked = if (picked.size == shown.size) emptySet() else shown.map { it.id }.toSet() }, Modifier.weight(0.6f), kind = V2ButtonKind.SOLID)
                    V2Button("خروج", { picking = false; picked = emptySet() }, Modifier.weight(0.6f), kind = V2ButtonKind.SOLID)
                }
            }
            v2Rows(shown, key = { "c-${it.id}" }) { c ->
                if (picking) V2CommitteeRow(c, late[c.id], { picked = if (c.id in picked) picked - c.id else picked + c.id }, today = data.today, picked = c.id in picked)
                else V2CommitteeRow(c, late[c.id], { onOpen(c.id) }, today = data.today)
            }
        }
    }
    if (confirmBulk) {
        val chosen = data.committees.filter { it.id in picked }
        val stages = BulkStages.plan(chosen) { key, id -> Permissions.canOn(BulkStages.right(key), id) }
        val steps = BulkStages.planSteps(chosen) { by -> Permissions.can(if (by == "admin") "lifecycle.admin" else "lifecycle.manager") }
        // One label when every picked committee is at the same administrative step («تفعيل»), else a general one.
        val stepLabel = steps.map { it.second.second }.distinct().singleOrNull() ?: "الخطوة الإدارية التالية"
        fun count(n: Int) = v2Count(n, "لجنة واحدة", "لجنتين", "لجان", "لجنة")
        fun done() { confirmBulk = false; picking = false; picked = emptySet() }
        AlertDialog(
            onDismissRequest = { confirmBulk = false },
            title = { Text("تنفيذ على ${count(picked.size)}", style = V2Type.heading) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (stages.isEmpty() && steps.isEmpty()) Text("اللجان المختارة مفيهاش حاجة تقدر تنفذها.", style = V2Type.body)
                    V2Group {
                        if (steps.isNotEmpty()) V2Row(
                            stepLabel, "في ${count(steps.size)}" + (if (steps.size < picked.size) " (${picked.size - steps.size} مش هتتغير)" else ""),
                            mark = { V2Mark(icon = Icons.Default.CheckCircle) },
                            onClick = {
                                done()
                                actions.lifecycleSteps(steps.map { (c, s) -> c.id to s.first }) { }
                            }
                        )
                        if (steps.isNotEmpty() && stages.isNotEmpty()) V2Divider()
                        if (stages.isNotEmpty()) V2Row(
                            "إتمام المرحلة الحالية", "في ${count(stages.size)}" + (if (stages.size < picked.size) " (${picked.size - stages.size} مش هتتغير)" else ""),
                            mark = { V2Mark(icon = Icons.Default.CheckCircle) },
                            onClick = {
                                done()
                                stages.forEach { (c, key) -> actions.setStage(c, key, true) }
                                undo.offer("تم إتمام المرحلة في ${count(stages.size)}") {
                                    stages.forEach { (c, key) -> actions.setStage(c, key, false) }
                                }
                            }
                        )
                    }
                    Text("كل خطوة بتتسجّل باسمك.", style = V2Type.small, color = LocalV2.current.muted)
                }
            },
            confirmButton = { TextButton(onClick = { confirmBulk = false }) { Text("إلغاء", style = V2Type.body) } }
        )
    }
    if (addingCommittee) {
        com.example.ui.screens.committees.AddCommitteeDialog(
            activeCourses = data.courses,
            allCommittees = data.allCommittees,
            onDismiss = { addingCommittee = false },
            onSave = { c ->
                actions.saveCommittee(c)
                addingCommittee = false
            },
            onCreateCourse = { course -> actions.saveCourse(course) }
        )
    }
}

@Composable
fun V2CeremoniesScreen(data: V2Data, onOpen: (String) -> Unit) {
    val p = LocalV2.current
    val list = data.committees.filter { c ->
        c.ceremonyDetails.attendees.any { it.id == data.user.id } || Permissions.canOn("committees.finalize", c.id) ||
            Permissions.observingOn(c.id).any { it.task == "ceremony" }
    }.filter { it.ceremonyDetails.date.isNotBlank() || !it.stages.ceremony.completed }
        // Coming ones first (nearest first), then those without a date yet, then held or past ones (latest first):
        // a plain date order put last month's ceremonies above next week's.
        .sortedWith(compareBy<Committee>({ c ->
            val d = c.ceremonyDetails.date.take(10)
            when {
                !c.stages.ceremony.completed && d.isNotBlank() && d >= data.today -> 0
                !c.stages.ceremony.completed && d.isBlank() -> 1
                else -> 2
            }
        }, { c -> if (c.stages.ceremony.completed || c.ceremonyDetails.date.take(10) < data.today) "" else c.ceremonyDetails.date })
            .thenByDescending { it.ceremonyDetails.date })
    V2Scroll {
        item(key = "list") {
            if (list.isEmpty()) V2Empty("لا توجد حفلات لك بعد", "عند دعوتك لحفل سيصلك إشعار يظهر هنا بموعده ومكانه.")
            else V2Group {
                list.forEachIndexed { i, c ->
                    if (i > 0) V2Divider()
                    val d = c.ceremonyDetails
                    V2Row(
                        title = "حفل تكريم لجنة ${c.committeeNumber}",
                        subtitle = listOf(
                            if (d.date.isBlank()) "لم يحدد الموعد بعد" else DayText.relative(d.date, data.today),
                            d.time, Logistics.ceremonyPlaceOf(c)
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        mark = { V2Mark(icon = Icons.Default.Celebration) },
                        trailing = { if (c.stages.ceremony.completed) V2Tag("تم", V2Tone.DONE) else if (d.honoreesCount > 0) Text("${d.honoreesCount} مكرّم", style = V2Type.small, color = p.muted) else Unit },
                        onClick = { onOpen(c.id) }
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------- الفريق (شيخ اللجنة)

@Composable
fun V2TeamScreen(data: V2Data, actions: V2Actions, onOpen: (String) -> Unit) {
    val mine = data.committees.filter { Permissions.canOn("committees.members", it.id) }.sortedBy { it.committeeNumber }
    V2Scroll {
        if (mine.isEmpty()) item(key = "empty") { V2Empty("لا توجد لجان تشرف عليها", "عندما تُسند إليك الإدارة لجنة تظهر هنا، وتضيف فريقها من صفحتها.") }
        mine.forEach { c ->
            item(key = "t-${c.id}") { V2Section("لجنة ${c.committeeNumber} · ${c.committeeName}") }
            item(key = "g-${c.id}") {
                V2Group {
                    val others = c.staff.filter { it.id != data.user.id }
                    if (others.isEmpty()) V2Row(title = "لم يُضَف أحد إلى فريق اللجنة بعد")
                    others.forEachIndexed { i, s ->
                        if (i > 0) V2Divider()
                        V2Row(title = s.name, subtitle = if (s.role == "committee_head") "شيخ اللجنة" else "مراقب", mark = { V2Avatar(s.name) })
                    }
                    V2Divider()
                    // Adding and removing people is in one place: the committee's own page («فريق اللجنة»).
                    V2Row("فريق اللجنة وإضافة شخص", mark = { V2Mark(icon = Icons.Default.Groups) }, onClick = { onOpen(c.id) }, actionLabel = "فتح اللجنة")
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------- الناس (الإدارة)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun V2PeopleScreen(data: V2Data, actions: V2Actions, tools: Set<V2Tool>) {
    val context = LocalContext.current
    // Admins load the list once on entering V2 (V2Shell); a committee head loads it here.
    LaunchedEffect(Unit) { if (!com.example.domain.v2.V2Tools.isAdmin(data.user.role.roleKey)) actions.loadStaff() }
    var query by rememberSaveable { mutableStateOf("") }
    var rejecting by remember { mutableStateOf<StaffUserDto?>(null) }
    var approving by remember { mutableStateOf<StaffUserDto?>(null) }
    var approvingId by remember { mutableStateOf<String?>(null) }
    var editingUser by remember { mutableStateOf<StaffUserDto?>(null) }
    var creatingUser by remember { mutableStateOf(false) }
    var showRolesAndProfiles by remember { mutableStateOf(false) }
    val canManage = Permissions.can("users.manage")
    val canGrant = Permissions.can("users.grant")
    val canDelete = Permissions.can("users.delete")
    val canReadProfiles = Permissions.can("profiles.read")
    val canWriteProfiles = Permissions.can("profiles.write")
    val isSuperAdmin = Permissions.role == "super_admin"
    // Last seen, version and notifications per person, refreshed every 30 seconds while this list is open.
    val canPresence = Permissions.can("people.presence")
    var presence by remember { mutableStateOf<Map<String, com.example.data.remote.OnlineApi.Presence>>(emptyMap()) }
    var presenceOf by remember { mutableStateOf<StaffUserDto?>(null) }
    // The newest published app version, to say who is on it and who isn't.
    var latestApp by remember { mutableStateOf<String?>(null) }
    var versionFilter by remember { mutableStateOf<AppVersionState?>(null) }
    LaunchedEffect(canPresence) {
        if (canPresence) latestApp = com.example.update.AppUpdater.latestName()
    }
    LaunchedEffect(canPresence) {
        while (canPresence) {
            runCatching { com.example.data.remote.OnlineApi.presence() }.getOrNull()?.let { presence = it }
            delay(30_000)
        }
    }
    // Oldest first: the one waiting longest is the one to answer first.
    val requests = data.staff.filter { it.status == "pending" && it.role != "super_admin" }.sortedBy { it.createdAt }
    // Everyone the server sends, except people still waiting (they are above): approved, and also those who were declined or paused.
    val approved = data.staff.filter { it.status != "pending" }
        .filter { query.isBlank() || it.name.contains(query.trim()) || it.phone.contains(query.trim()) }
        .sortedWith(compareBy<StaffUserDto> { roleOrder(it.role) }.thenBy { it.name })
    val versionCounts = if (canPresence && latestApp != null)
        approved.groupingBy { appVersionState(presence[it.id], latestApp) }.eachCount() else emptyMap()
    val shown = if (versionFilter == null) approved else approved.filter { appVersionState(presence[it.id], latestApp) == versionFilter }
    V2Scroll {
        if (requests.isNotEmpty()) {
            item(key = "req-title") { V2Section("طلبات انضمام (${requests.size})") }
            item(key = "req") {
                V2Group {
                    requests.forEachIndexed { i, u ->
                        if (i > 0) V2Divider()
                        V2Row(
                            title = u.name,
                            // When it came, so the oldest request is the one dealt with first; and what helps decide.
                            subtitle = listOf(roleName(u.role), v2Phone(u.phone), NoticeTime.short(u.createdAt, System.currentTimeMillis())).filter { it.isNotBlank() }.joinToString(" · "),
                            mark = { V2Avatar(u.name) },
                            under = {
                                val about = listOfNotNull(
                                    u.quranLevel?.takeIf { it.isNotBlank() }?.let { "الحفظ: $it" },
                                    u.qualification?.takeIf { it.isNotBlank() }?.let { "المؤهل: $it" },
                                    u.availability?.takeIf { it.isNotBlank() }?.let { "الإتاحة: $it" }
                                )
                                if (about.isNotEmpty()) Text(about.joinToString(" · "), style = V2Type.small, color = LocalV2.current.muted, maxLines = 3)
                            }
                        )
                        if (V2Tool.JOIN_REQUESTS in tools) {
                            Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                V2Button("قبول", { approving = u }, Modifier.weight(1f), kind = V2ButtonKind.CTA, icon = Icons.Default.CheckCircle, busy = approvingId == u.id)
                                V2Button("اعتذار", { rejecting = u }, Modifier.weight(1f), kind = V2ButtonKind.QUIET)
                            }
                        }
                    }
                }
            }
        }
        item(key = "search") {
            V2SearchField(query, { query = it }, "الاسم أو رقم الموبايل")
        }
        if (canManage || canGrant) {
            item(key = "roles-tools") {
                V2Group {
                    if (canManage) {
                        V2Row(
                            title = "إضافة مستخدم مباشر",
                            subtitle = "إنشاء حساب وتحديد دوره وصلاحياته ولجانه",
                            mark = { V2Mark(icon = Icons.Default.PersonAdd) },
                            onClick = { creatingUser = true }
                        )
                    }
                    if (canManage && canGrant) V2Divider()
                    if (canGrant) {
                        V2Row(
                            title = "دليل الأدوار والصلاحيات",
                            subtitle = "الأدوار الخمسة وصلاحيات المنظومة",
                            mark = { V2Mark(icon = Icons.Default.AdminPanelSettings) },
                            onClick = { showRolesAndProfiles = true }
                        )
                    }
                }
            }
        }
        if (canPresence && latestApp != null && presence.isNotEmpty()) {
            item(key = "app-versions") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("نسخة التطبيق (الأحدث $latestApp)", style = V2Type.small, color = LocalV2.current.muted)
                    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            AppVersionState.LATEST to "آخر إصدار",
                            AppVersionState.OLD to "نسخة قديمة",
                            AppVersionState.NONE to "ما فتحش التطبيق"
                        ).forEach { (state, label) ->
                            V2Chip(
                                "$label (${versionCounts[state] ?: 0})",
                                selected = versionFilter == state,
                                onClick = { versionFilter = if (versionFilter == state) null else state }
                            )
                        }
                    }
                }
            }
        }
        item(key = "users-title") { V2Section(if (data.staffLoading && data.staff.isEmpty()) "جارٍ التحميل…" else if (approved.isEmpty()) "المستخدمون" else "المستخدمون (${approved.size})") }
        if (approved.isEmpty() && data.staffLoading && query.isBlank()) item(key = "users-loading") { V2Skeleton() }
        if (approved.isEmpty() && !data.staffLoading) item(key = "users-empty") {
            V2Empty(if (query.isBlank()) "لا يوجد مستخدمون بعد" else "لا يوجد نتيجة للبحث", if (query.isBlank()) "أول من يُقبل سيظهر هنا." else "جرّب جزءاً من الاسم أو آخر أرقام الهاتف.")
        }
        run {
            v2Rows(shown, key = { "u-${it.id}" }) { u ->
                    val committees = if (u.allCommitteesAllowed) "كل اللجان" else if (u.assignedCommitteeIds.isEmpty()) "بدون لجان" else v2Count(u.assignedCommitteeIds.size, "لجنة واحدة", "لجنتين", "لجان", "لجنة")
                    val permsNote = if (u.permissions.isNotEmpty()) "${u.permissions.size} صلاحية" else null
                    val canEditThisUser = (canManage || canGrant) && (isSuperAdmin || u.role != "super_admin")
                    V2Row(
                        title = u.name,
                        subtitle = listOfNotNull(
                            roleName(u.role), committees, permsNote, if (u.status == "approved") null else "غير مفعّل",
                            if (canPresence) presenceLine(presence[u.id], latestApp) else null
                        ).joinToString(" · "),
                        mark = { V2Avatar(u.name) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (canPresence) V2PresenceDot(presence[u.id], u.name, latestApp) { presenceOf = u }
                                if (u.phone.isNotBlank()) V2CallButton(u.name) { V2Intents.call(context, u.phone) }
                            }
                        },
                        onClick = if (canEditThisUser) ({ editingUser = u }) else null,
                        actionLabel = "تعديل الدور والصلاحيات"
                    )
            }
        }
    }
    // After approving, the button shows a spinner until the person leaves the list (or a few seconds pass).
    LaunchedEffect(approvingId) { if (approvingId != null) { delay(8000); approvingId = null } }
    approving?.let { u ->
        V2ApproveAccessDialog(
            u = u,
            data = data,
            onDismiss = { approving = null },
            onApprove = { access ->
                actions.approveWithAccess(u, access)
                approvingId = u.id
                approving = null
            }
        )
    }
    if (creatingUser || editingUser != null) {
        V2UserAccessDialog(
            user = editingUser,
            data = data,
            canGrant = canGrant,
            canDelete = canDelete,
            onDismiss = { creatingUser = false; editingUser = null },
            onSave = { body, msg, done -> actions.saveUser(body, msg, done) },
            onDelete = { u -> actions.deleteUser(u) }
        )
    }
    presenceOf?.let { u -> V2PresenceDialog(u.name, u.id, presence[u.id], latestApp) { presenceOf = null } }
    if (showRolesAndProfiles) {
        V2RolesGuideDialog(onDismiss = { showRolesAndProfiles = false })
    }
    rejecting?.let { u ->
        AlertDialog(
            onDismissRequest = { rejecting = null },
            title = { Text("اعتذار عن طلب ${u.name}؟", style = V2Type.heading) },
            text = { Text("هيتسجّل الاعتذار ويقدر يقدّم طلب جديد بعدين.", style = V2Type.body) },
            confirmButton = { TextButton(onClick = { actions.reject(u); rejecting = null }) { Text("اعتذار", style = V2Type.bodyStrong) } },
            dismissButton = { TextButton(onClick = { rejecting = null }) { Text("رجوع", style = V2Type.body) } }
        )
    }
}

private fun roleOrder(role: String) = when (role) { "super_admin" -> 0; "admin" -> 1; "exams_manager" -> 2; "committee_head" -> 3; else -> 4 }
fun roleName(role: String) = when (role) { "super_admin" -> "مشرف عام"; "admin" -> "أدمن"; "exams_manager" -> "مدير الحفلات والامتحانات"; "committee_head" -> "شيخ لجنة"; else -> "شيخ" }

// ------------------------------------------------------------------------------------------- المزيد / حسابي

@Composable
fun V2MoreScreen(data: V2Data, actions: V2Actions, tools: Set<V2Tool>, onPage: (V2Page) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    var showingSent by remember { mutableStateOf(false) }
    var choosingCourse by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    val updateReport by AppUpdater.report.collectAsState()
    val unread = data.notifications.count { !it.read }
    val todays = data.tasks.count { it.date.take(10) == data.today && !it.completed }
    val course = data.courses.firstOrNull { it.id == data.selectedCourseId } ?: data.courses.firstOrNull { it.isDefault }
    V2Scroll {
        item(key = "update-top") {
            val r = updateReport
            val updateSubtitle = if (checkingUpdate) "جارٍ فحص التحديثات…"
            else r?.let { UpdateText.title(it) } ?: "اضغط هنا لفحص لو في تحديث جديد"
            V2Group {
                V2Row(
                    title = "فحص التحديثات (${BuildConfig.VERSION_NAME})",
                    subtitle = updateSubtitle,
                    mark = { V2Mark(icon = Icons.Default.SystemUpdate, late = r != null && !UpdateText.actionable(r.status) && r.status != UpdateStatus.UP_TO_DATE) },
                    trailing = {
                        if (checkingUpdate) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalV2.current.muted)
                        else if (r?.status == UpdateStatus.READY) V2Tag("تحديث", V2Tone.ACT)
                        else if (r?.status == UpdateStatus.UP_TO_DATE) V2Tag("محدّث", V2Tone.DONE)
                    },
                    onClick = {
                        if (!checkingUpdate) {
                            when (r?.status) {
                                UpdateStatus.READY -> scope.launch { checkingUpdate = true; AppUpdater.updateNow(context); checkingUpdate = false }
                                UpdateStatus.NEEDS_PERMISSION -> runCatching { context.startActivity(AppUpdater.permissionSettingsIntent(context)) }
                                UpdateStatus.WRONG_SIGNATURE -> runCatching {
                                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(r.apkUrl)))
                                }
                                else -> scope.launch { checkingUpdate = true; AppUpdater.check(context); checkingUpdate = false }
                            }
                        }
                    }
                )
            }
        }
        item(key = "work") {
            V2Group {
                V2Row("الإشعارات", if (unread > 0) v2Count(unread, "إشعار جديد", "إشعارين جداد", "إشعارات جديدة", "إشعار جديد") else "لا جديد", mark = { V2Mark(icon = Icons.Default.Notifications) }, onClick = { onPage(V2Page.INBOX) })
                if (V2Tool.EXAMS in tools || V2Tool.EXAM_PAPER in tools) {
                    V2Divider()
                    V2Row("الامتحانات", v2Count(data.exams.size, "ورقة واحدة", "ورقتين", "ورقات", "ورقة"), mark = { V2Mark(icon = Icons.Default.Description) }, onClick = { onPage(V2Page.EXAMS) })
                }
                V2Divider()
                V2Row("التقويم", if (todays > 0) v2Count(todays, "مهمة اليوم", "مهمتين اليوم", "مهام اليوم", "مهمة اليوم") else "المواعيد والمهام", mark = { V2Mark(icon = Icons.Default.CalendarMonth) }, onClick = { onPage(V2Page.CALENDAR) })
                if (V2Tool.SEND_NOTICE in tools) {
                    V2Divider()
                    V2Row("إرسال تنبيه", "للجميع، أو لفئة، أو لأشخاص محددين", mark = { V2Mark(icon = Icons.Default.Campaign) }, onClick = { sending = true })
                    V2Divider()
                    V2Row("التنبيهات المرسلة", "وصلت لمين، وكام واحد قرأها", mark = { V2Mark(icon = Icons.Default.Outbox) }, onClick = { showingSent = true })
                }
                if (data.courses.size > 1) {
                    V2Divider()
                    V2Row("الدورة المعروضة", course?.name.orEmpty(), mark = { V2Mark(icon = Icons.Default.EventRepeat) }, onClick = { choosingCourse = true })
                }
            }
        }
        if (V2Tool.AUDIT in tools || V2Tool.DATABASE in tools) {
            item(key = "admin") {
                V2Group {
                    if (V2Tool.AUDIT in tools) V2Row("سجل التدقيق", "من عمل إيه ومتى", mark = { V2Mark(icon = Icons.Default.History) }, onClick = { onPage(V2Page.AUDIT) })
                    if (V2Tool.DATABASE in tools) {
                        if (V2Tool.AUDIT in tools) V2Divider()
                        V2Row("حالة قاعدة البيانات", "حالة المزامنة والتعديلات المعلّقة", mark = { V2Mark(icon = Icons.Default.Storage) }, onClick = { onPage(V2Page.DATABASE) })
                    }
                }
            }
        }
        item(key = "account") { V2AccountRows(data, actions) }
    }
    if (sending) V2NoticeDialog(data.staff, data.committees, data.today, actions.loadStaff, onDismiss = { sending = false }) { t, b, audience, urgent, done -> actions.sendNoticeTo(t, b, audience, urgent) { ok -> done(ok); if (ok) sending = false } }
    if (showingSent) V2SentNoticesDialog(onDismiss = { showingSent = false })
    if (choosingCourse) {
        AlertDialog(
            onDismissRequest = { choosingCourse = false },
            title = { Text("الدورة المعروضة", style = V2Type.heading) },
            text = {
                Column {
                    data.courses.forEach { c ->
                        V2Row(c.name, if (c.isDefault) "الحالية" else null, onClick = { actions.selectCourse(c.id); choosingCourse = false }, selected = c.id == course?.id,
                            mark = { Icon(if (c.id == course?.id) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingCourse = false }) { Text("إغلاق", style = V2Type.body) } }
        )
    }
}

/** The audit log inside «الواجهات 2»: newest first, filtered by what was changed, loaded in pages of 50. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun V2AuditScreen() {
    val p = LocalV2.current
    var entity by rememberSaveable { mutableStateOf("") }
    var logs by remember { mutableStateOf<List<com.example.data.remote.AuditLogDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(0) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(entity, page, reload) {
        loading = true
        failed = false
        try {
            val before = if (page == 0) null else logs.lastOrNull()?.timestamp
            val got = OnlineApi.auditLogs(entity.ifBlank { null }, before, 50)
            logs = if (page == 0) got else logs + got
            more = got.size == 50
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
        loading = false
    }
    val now = remember(logs) { System.currentTimeMillis() }
    V2Scroll {
        item(key = "chips") {
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AuditText.ENTITIES.forEach { (k, label) -> V2Chip(label, entity == k) { if (entity != k) { entity = k; page = 0; logs = emptyList() } } }
            }
        }
        when {
            failed && logs.isEmpty() -> item(key = "failed") { V2Retry("سجل التدقيق") { page = 0; reload++ } }
            logs.isEmpty() && !loading -> item(key = "empty") { V2Empty("لا توجد سجلات", "أي تعديل يُسجَّل هنا مع اسم من قام به ووقته.") }
            else -> v2Rows(logs, key = { "a-${it.id}" }) { l ->
                V2Row(
                    title = AuditText.action(l.action),
                    subtitle = listOfNotNull(
                        l.user?.takeIf { it.isNotBlank() }?.let { u -> u + (l.role?.let { r -> " (${roleName(r)})" } ?: "") },
                        NoticeTime.short(l.timestamp, now).ifBlank { null },
                        l.details.takeIf { it.isNotBlank() }
                    ).joinToString(" · "),
                    mark = { V2Mark(icon = Icons.Default.History, late = l.status.isNotBlank() && l.status != "success") },
                    trailing = { if (l.status.isNotBlank() && l.status != "success") V2Tag("فشل", V2Tone.LATE) }
                )
            }
        }
        item(key = "more") {
            when {
                loading -> Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = p.muted) }
                more && logs.isNotEmpty() -> V2Button("تحميل المزيد", { page++ }, Modifier.fillMaxWidth(), kind = V2ButtonKind.QUIET)
            }
        }
    }
}

@Composable
fun V2AccountScreen(data: V2Data, actions: V2Actions) {
    V2Scroll { item(key = "account") { V2AccountRows(data, actions) } }
}

@Composable
private fun V2AccountRows(data: V2Data, actions: V2Actions) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choosingTheme by remember { mutableStateOf(false) }
    var choosingFont by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    // A tap on sync shows a spinner for a moment, so it never looks like nothing happened.
    var syncing by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    val updateReport by AppUpdater.report.collectAsState()
    // The spinner stops when the sync really ends; 15 seconds is only a safety net if the phone never answers.
    LaunchedEffect(syncing) { if (syncing) { delay(15000); syncing = false } }
    Column(verticalArrangement = Arrangement.spacedBy(V2Gap)) {
    V2Group {
        if (data.user.name.isBlank() || data.user.name.startsWith("مستخدم ")) V2Row(roleName(data.user.role.roleKey), v2Phone(data.user.phone).ifBlank { null }, mark = { V2Mark(icon = Icons.Default.Person) })
        else V2Row(data.user.name, listOf(roleName(data.user.role.roleKey), v2Phone(data.user.phone)).filter { it.isNotBlank() }.joinToString(" · "), mark = { V2Avatar(data.user.name) })
    }
    V2Group {
        val theme = com.example.domain.v2.V2Themes.ALL.firstOrNull { it.key == data.themeKey }
        V2Row("الألوان", theme?.name ?: "تلقائي (حسب الموبايل)", mark = { V2Mark(icon = Icons.Default.DarkMode) },
            trailing = { theme?.let { V2Swatch(it) } }, onClick = { choosingTheme = true })
        V2Divider()
        V2Row("حجم الخط", fontScaleName(data.fontScale), mark = { V2Mark(icon = Icons.Default.TextFields) }, onClick = { choosingFont = true })
        V2Divider()
        V2Row("مزامنة الآن", if (data.isOnline) null else "بدون اتصال", mark = { V2Mark(icon = Icons.Default.Sync) },
            trailing = { if (syncing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalV2.current.muted) },
            onClick = { if (!syncing) { syncing = true; actions.sync { syncing = false } } })
        V2Divider()
        val r = updateReport
        val updateSubtitle = if (checkingUpdate) "جارٍ فحص التحديثات…"
        else r?.let { UpdateText.title(it) } ?: "اضغط لفحص التحديثات"
        V2Row(
            title = "تحديث التطبيق (${BuildConfig.VERSION_NAME})",
            subtitle = updateSubtitle,
            mark = { V2Mark(icon = Icons.Default.SystemUpdate, late = r != null && !UpdateText.actionable(r.status) && r.status != UpdateStatus.UP_TO_DATE) },
            trailing = { if (checkingUpdate) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalV2.current.muted) },
            onClick = {
                if (!checkingUpdate) {
                    when (r?.status) {
                        UpdateStatus.READY -> scope.launch { checkingUpdate = true; AppUpdater.updateNow(context); checkingUpdate = false }
                        UpdateStatus.NEEDS_PERMISSION -> runCatching { context.startActivity(AppUpdater.permissionSettingsIntent(context)) }
                        UpdateStatus.WRONG_SIGNATURE -> runCatching {
                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(r.apkUrl)))
                        }
                        else -> scope.launch { checkingUpdate = true; AppUpdater.check(context); checkingUpdate = false }
                    }
                }
            }
        )
        V2Divider()
        V2Row("تغيير كلمة المرور", mark = { V2Mark(icon = Icons.Default.Lock) }, onClick = actions.changePassword)
    }
    V2Group {
        V2Row("تسجيل الخروج", mark = { V2Mark(icon = Icons.AutoMirrored.Filled.Logout, late = true) }, onClick = { leaving = true })
    }
    }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text("تسجيل الخروج؟", style = V2Type.heading) },
            text = { Text("هتحتاج رقم الموبايل وكلمة المرور لكي تدخل تاني.", style = V2Type.body) },
            confirmButton = { TextButton(onClick = { leaving = false; actions.logout() }) { Text("خروج", style = V2Type.bodyStrong, color = LocalV2.current.brick) } },
            dismissButton = { TextButton(onClick = { leaving = false }) { Text("رجوع", style = V2Type.body) } }
        )
    }
    if (choosingFont) {
        AlertDialog(
            onDismissRequest = { choosingFont = false },
            title = { Text("حجم الخط", style = V2Type.heading) },
            text = {
                Column {
                    FONT_SCALES.forEach { (f, name) ->
                        val on = kotlin.math.abs(f - data.fontScale) < 0.01f
                        V2Row(name, onClick = { actions.v2FontScale(f); choosingFont = false }, selected = on,
                            mark = { Icon(if (on) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingFont = false }) { Text("إغلاق", style = V2Type.body) } }
        )
    }
    if (choosingTheme) {
        AlertDialog(
            onDismissRequest = { choosingTheme = false },
            title = { Text("الألوان", style = V2Type.heading) },
            text = {
                LazyColumn {
                    item {
                        V2Row("تلقائي", "فاتح أو غامق حسب الموبايل", onClick = { actions.v2Theme(com.example.domain.v2.V2Themes.AUTO); choosingTheme = false }, selected = data.themeKey == com.example.domain.v2.V2Themes.AUTO,
                            mark = { Icon(if (data.themeKey == com.example.domain.v2.V2Themes.AUTO) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                    }
                    items(com.example.domain.v2.V2Themes.ALL, key = { it.key }) { t ->
                        V2Row(t.name, t.story, onClick = { actions.v2Theme(t.key); choosingTheme = false }, selected = t.key == data.themeKey,
                            mark = { Icon(if (t.key == data.themeKey) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) },
                            trailing = { V2Swatch(t) })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingTheme = false }) { Text("إغلاق", style = V2Type.body) } }
        )
    }
}

/**
 * «إرسال تنبيه»: to everyone, to a category (observers, ceremony sheikhs, committee sheikhs), or to people picked
 * from the system (one or many). A message to everyone is sent on the second tap.
 */
@Composable
internal fun V2NoticeDialog(
    staff: List<StaffUserDto>,
    committees: List<Committee>,
    today: String,
    onLoadStaff: () -> Unit,
    onDismiss: () -> Unit,
    /** Opened from a committee's page: the notice goes to that committee's people. */
    forCommitteeId: String? = null,
    onSend: (String, String, Map<String, Any?>, Boolean, (Boolean) -> Unit) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var urgent by remember { mutableStateOf(false) }
    /** How many people the current choice reaches (from the server); null while unknown. */
    var reach by remember { mutableStateOf<Int?>(null) }
    var body by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    var to by remember { mutableStateOf(if (forCommitteeId != null) NoticeTo.COMMITTEE else NoticeTo.ALL) }
    var groups by remember { mutableStateOf(setOf<String>()) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var committeeId by remember { mutableStateOf(forCommitteeId.orEmpty()) }
    var committeeRoles by remember { mutableStateOf(setOf("owner", "observer", "ceremony_sheikh")) }
    var accountRole by remember { mutableStateOf("exams_manager") }
    var availableDate by remember { mutableStateOf(today) }
    var query by remember { mutableStateOf("") }
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (staff.isEmpty()) onLoadStaff() }
    val matching = staff.filter { it.status == "approved" && (query.isBlank() || it.name.contains(query.trim()) || it.phone.contains(query.trim())) }.sortedBy { it.name }
    // The picked ones stay on top, and the list is cut at 40 rows: a dialog drawing hundreds of rows is slow; search narrows it.
    val people = (matching.filter { it.id in picked } + matching.filter { it.id !in picked }).take(40)
    val audience = NoticeAudience.of(to, groups, picked, committeeId, committeeRoles, accountRole, availableDate)
    val heading = NoticeAudience.heading(to, picked.size)
    // Asks the server who the choice reaches, a moment after the choice settles (not on every tap).
    LaunchedEffect(audience) {
        reach = null
        if (audience == null) return@LaunchedEffect
        delay(400)
        reach = try { OnlineApi.previewAudience(audience) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading, style = V2Type.heading) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it; armed = false }, label = { Text("العنوان") }, singleLine = true, textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(body, { body = it; armed = false }, label = { Text("التفاصيل") }, minLines = 3, textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(), modifier = Modifier.fillMaxWidth())
                Text("إلى مين؟", style = V2Type.label, color = LocalV2.current.muted)
                V2Group {
                    NoticeTo.values().forEachIndexed { i, o ->
                        if (i > 0) V2Divider()
                        V2Row(o.label, onClick = { to = o; armed = false }, selected = to == o,
                            mark = { Icon(if (to == o) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                    }
                }
                when (to) {
                    NoticeTo.ALL -> Text("يوصل لكل المستخدمين المعتمدين.", style = V2Type.small, color = LocalV2.current.muted)
                    NoticeTo.GROUP -> V2Group {
                        NoticeAudience.GROUPS.forEachIndexed { i, (key, label) ->
                            if (i > 0) V2Divider()
                            V2Row(label, onClick = { groups = if (key in groups) groups - key else groups + key; armed = false }, selected = key in groups, multiple = true,
                                mark = { Icon(if (key in groups) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                        }
                    }
                    NoticeTo.COMMITTEE -> {
                        Text("اختر اللجنة:", style = V2Type.small, color = LocalV2.current.muted)
                        V2Group {
                            committees.sortedBy { it.committeeNumber }.forEachIndexed { i, c ->
                                if (i > 0) V2Divider()
                                V2Row("لجنة #${c.committeeNumber} — ${c.committeeName}", c.courseName.ifBlank { null },
                                    onClick = { committeeId = c.id; armed = false }, selected = committeeId == c.id,
                                    mark = { Icon(if (committeeId == c.id) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                            }
                        }
                        Text("الأدوار داخل اللجنة:", style = V2Type.small, color = LocalV2.current.muted)
                        V2Group {
                            NoticeAudience.GROUPS.forEachIndexed { i, (key, label) ->
                                if (i > 0) V2Divider()
                                V2Row(label, onClick = { committeeRoles = if (key in committeeRoles) committeeRoles - key else committeeRoles + key; armed = false },
                                    selected = key in committeeRoles, multiple = true,
                                    mark = { Icon(if (key in committeeRoles) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                            }
                        }
                    }
                    NoticeTo.ACCOUNT_ROLE -> V2Group {
                        NoticeAudience.ACCOUNT_ROLES.forEachIndexed { i, (key, label) ->
                            if (i > 0) V2Divider()
                            V2Row(label, onClick = { accountRole = key; armed = false }, selected = accountRole == key,
                                mark = { Icon(if (accountRole == key) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                        }
                    }
                    NoticeTo.AVAILABLE -> {
                        OutlinedTextField(
                            availableDate, { availableDate = it; armed = false },
                            label = { Text("التاريخ (YYYY-MM-DD)") },
                            supportingText = { Text("يصل لمن ليس لديه مهمة أو تكليف في هذا اليوم") },
                            singleLine = true, textStyle = V2Type.body, shape = RoundedCornerShape(16.dp),
                            colors = v2FieldColors(), modifier = Modifier.fillMaxWidth()
                        )
                    }
                    NoticeTo.PEOPLE -> {
                        V2SearchField(query, { query = it }, "الاسم أو رقم الموبايل")
                        if (staff.isEmpty()) Text("جارٍ تحميل المستخدمين…", style = V2Type.small, color = LocalV2.current.muted)
                        else if (people.isEmpty()) Text("لا يوجد نتيجة للبحث.", style = V2Type.small, color = LocalV2.current.muted)
                        else V2Group {
                            people.forEachIndexed { i, u ->
                                if (i > 0) V2Divider()
                                V2Row(u.name, roleName(u.role), onClick = { picked = if (u.id in picked) picked - u.id else picked + u.id; armed = false }, selected = u.id in picked, multiple = true,
                                    mark = { Icon(if (u.id in picked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                            }
                        }
                        if (matching.size > people.size) Text("يظهر أول ${people.size} من ${matching.size}؛ اكتب جزءًا من الاسم للبحث.", style = V2Type.small, color = LocalV2.current.muted)
                    }
                }
                V2Group {
                    V2Row("عاجل", "يرنّ ويظهر فوق الشاشة؛ للأمور اللي محتاجة تصرف دلوقتي", onClick = { urgent = !urgent }, selected = urgent, multiple = true,
                        mark = { Icon(if (urgent) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null) })
                }
                reach?.let { n ->
                    Text(
                        if (n == 0) "لا يوجد مستلمون لهذا الاختيار." else "سيصل إلى ${v2Count(n, "شخص واحد", "شخصين", "أشخاص", "شخص")}.",
                        style = V2Type.smallStrong, color = if (n == 0) LocalV2.current.brick else LocalV2.current.ink
                    )
                }
            }
        },
        confirmButton = {
            val everyone = to == NoticeTo.ALL
            TextButton(enabled = title.isNotBlank() && audience != null && reach != 0 && !sent, onClick = {
                if (everyone && !armed) armed = true
                else { sent = true; onSend(title.trim(), body.trim(), audience!!, urgent) { ok -> if (!ok) { sent = false; armed = false } } }
            }) { Text(if (everyone && armed) "تأكيد الإرسال للجميع" else "إرسال", style = V2Type.bodyStrong, color = if (everyone && armed) LocalV2.current.brick else LocalV2.current.ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", style = V2Type.body) } }
    )
}

/** Messages sent by hand: when, to how many, and how many opened them (admins see all, the exams manager theirs). */
@Composable
private fun V2SentNoticesDialog(onDismiss: () -> Unit) {
    var sent by remember { mutableStateOf<List<OnlineApi.SentNotice>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload) {
        failed = false
        sent = try { OnlineApi.sentNotices() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { failed = true; null }
    }
    val now = remember { System.currentTimeMillis() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("التنبيهات المرسلة", style = V2Type.heading) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    failed -> V2Retry("التنبيهات المرسلة") { reload++ }
                    sent == null -> Text("جارٍ التحميل…", style = V2Type.small, color = LocalV2.current.muted)
                    sent!!.isEmpty() -> Text("لم يُرسل تنبيه بعد.", style = V2Type.body, color = LocalV2.current.muted)
                    else -> V2Group {
                        sent!!.forEachIndexed { i, s ->
                            if (i > 0) V2Divider()
                            V2Row(
                                s.title,
                                listOf(NoticeTime.short(s.createdAt, now), "قرأه ${s.read} من ${s.recipients}", s.sentBy).filter { it.isNotBlank() }.joinToString(" · "),
                                mark = { V2Mark(icon = if (s.type == "urgent") Icons.Default.PriorityHigh else Icons.Default.Campaign, late = s.type == "urgent") },
                                trailing = { if (s.recipients > 0 && s.read == s.recipients) V2Tag("قرأه الكل", V2Tone.DONE) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق", style = V2Type.body) } }
    )
}

// ------------------------------------------------------------------------------------------- صفحات

@Composable
fun V2InboxScreen(data: V2Data, actions: V2Actions, onOpen: (String) -> Unit) {
    var opened by remember { mutableStateOf<NotificationItem?>(null) }
    // Re-read every minute, so «منذ 5 دقائق» does not stay frozen while the screen is open.
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); now = System.currentTimeMillis() } }
    val groups = remember(data.notifications, now) { data.notifications.groupBy { NoticeTime.group(it.createdAt, now) } }
    V2Scroll {
        if (data.notifications.any { !it.read }) item(key = "all") {
            V2Button("تعليم الكل كمقروء", actions.readAll, Modifier.fillMaxWidth(), kind = V2ButtonKind.QUIET)
        }
        if (data.notifications.isEmpty()) item(key = "empty") { V2Empty("لا توجد إشعارات", "أي إسناد أو دعوة أو تغيير في موعد سيصلك هنا.") }
        else NoticeTime.Group.values().forEach { g ->
            val list = groups[g].orEmpty()
            if (list.isEmpty()) return@forEach
            item(key = "g-${g.name}") { V2Section(g.label) }
            v2Rows(list, key = { "n-${it.id}" }) { n ->
                V2Row(
                    title = n.title,
                    // The time first, so it is never the part cut off; the full text is one tap away.
                    subtitle = listOf(NoticeTime.short(n.createdAt, now), n.description).filter { it.isNotBlank() }.joinToString(" · "),
                    mark = { V2Mark(icon = if (n.type == "urgent") Icons.Default.PriorityHigh else Icons.Default.Notifications, late = n.type == "urgent") },
                    trailing = { if (!n.read) V2Tag("جديد", V2Tone.WATCH) },
                    actionLabel = "قراءة الإشعار",
                    onClick = {
                        if (!n.read) actions.readNotification(n)
                        opened = n
                    }
                )
            }
        }
    }
    opened?.let { n ->
        val committee = n.committeeId?.let { id -> data.committees.firstOrNull { it.id == id } }
        AlertDialog(
            onDismissRequest = { opened = null },
            title = { Text(n.title, style = V2Type.heading) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (n.type == "urgent") V2Tag("عاجل", V2Tone.LATE)
                    if (n.description.isNotBlank()) Text(n.description, style = V2Type.body, color = LocalV2.current.ink)
                    val time = NoticeTime.full(n.createdAt)
                    if (time.isNotBlank()) Text(time, style = V2Type.small, color = LocalV2.current.muted)
                }
            },
            confirmButton = {
                if (committee != null) TextButton(onClick = { opened = null; onOpen(committee.id) }) { Text("فتح لجنة ${committee.committeeNumber}", style = V2Type.bodyStrong) }
                else TextButton(onClick = { opened = null }) { Text("تم", style = V2Type.bodyStrong) }
            },
            dismissButton = { if (committee != null) TextButton(onClick = { opened = null }) { Text("إغلاق", style = V2Type.body) } }
        )
    }
}

@Composable
fun V2ExamsScreen(data: V2Data, actions: V2Actions) {
    val canAddExam = (data.user.role == UserRole.SUPER_ADMIN || data.user.role == UserRole.ADMIN) && Permissions.can("exams.write")
    var addingExam by remember { mutableStateOf(false) }

    V2Scroll {
        if (canAddExam) {
            item(key = "add-exam") {
                V2Button(
                    text = "إضافة امتحان",
                    onClick = { addingExam = true },
                    kind = V2ButtonKind.CTA,
                    icon = Icons.Default.Add,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item(key = "list") {
            if (data.exams.isEmpty()) V2Empty("لا توجد أوراق متاحة لك", "تظهر الورقة هنا عندما تتيحها الإدارة لك أو تُكلَّف بمراقبة امتحان.")
            else V2Group {
                data.exams.forEachIndexed { i, e ->
                    if (i > 0) V2Divider()
                    val locked = !e.lockedUntil.isNullOrBlank()
                    V2Row(
                        title = e.title.ifBlank { e.book },
                        subtitle = when {
                            !e.hasFile -> "لم يُرفع الملف بعد"
                            locked -> "تُتاح ${v2OpensText(e.lockedUntil!!)}"
                            else -> e.book
                        },
                        mark = { V2Mark(icon = Icons.Default.Description) },
                        trailing = { if (e.hasFile && !locked) V2Tag("فتح", V2Tone.GO) else if (locked) V2Tag("مقفولة", V2Tone.WAIT) else Unit },
                        onClick = if (e.hasFile && !locked) ({ actions.openExam(e) }) else null
                    )
                }
            }
        }
    }

    if (addingExam) {
        V2AddExamDialog(
            onDismiss = { addingExam = false },
            onSave = { exam, pdf ->
                actions.saveExam(exam, pdf)
                addingExam = false
            }
        )
    }
}

@Composable
private fun V2AddExamDialog(
    onDismiss: () -> Unit,
    onSave: (Exam, android.net.Uri?) -> Unit
) {
    val p = LocalV2.current
    var title by remember { mutableStateOf("") }
    var book by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var pdfUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) pdfUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.sheet,
        title = { Text("إضافة امتحان جديد", style = V2Type.heading, color = p.ink) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    title, { title = it }, label = { Text("عنوان الامتحان *") }, singleLine = true,
                    textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    book, { book = it }, label = { Text("الكتاب / المقرر *") }, singleLine = true,
                    textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    branch, { branch = it }, label = { Text("الفرع (اختياري)") }, singleLine = true,
                    textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    notes, { notes = it }, label = { Text("ملاحظات (اختياري)") }, minLines = 2,
                    textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                V2Button(
                    text = if (pdfUri == null) "إرفاق ملف PDF (اختياري)" else "تم اختيار ملف PDF ✓ (اضغط للتغيير)",
                    onClick = { pickPdf.launch("application/pdf") },
                    kind = V2ButtonKind.OUTLINE,
                    icon = Icons.Default.UploadFile,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && book.isNotBlank(),
                onClick = {
                    val exam = Exam(
                        id = "exam-${java.util.UUID.randomUUID()}",
                        title = title.trim(),
                        book = book.trim(),
                        branch = branch.trim(),
                        hasFile = false,
                        uploadedAt = "",
                        notes = notes.trim()
                    )
                    onSave(exam, pdfUri)
                }
            ) { Text("حفظ الامتحان", style = V2Type.bodyStrong) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", style = V2Type.body) }
        }
    )
}

@Composable
fun V2CalendarScreen(data: V2Data, actions: V2Actions, onOpen: (String) -> Unit) {
    val upcoming = data.tasks.filter { (!it.completed || it.date.take(10) == data.today) && it.date.take(10) >= data.today }.sortedBy { it.date + TodayFeedBuilder.minutesOf(it.time).toString().padStart(4, '0') }
    // Oldest first: the one waiting longest is the one to deal with.
    val late = data.tasks.filter { !it.completed && it.date.isNotBlank() && it.date.take(10) < data.today }.sortedBy { it.date }
    val shown = upcoming.take(60)
    V2Scroll {
        if (late.isNotEmpty()) {
            item(key = "late-t") { V2Section("متأخرة (${late.size})") }
            v2Rows(late, key = { "late-${it.id}" }) { t -> V2TaskRow(t, data, actions, onOpen) }
        }
        if (upcoming.isEmpty()) {
            item(key = "up-t") { V2Section("القادم") }
            item(key = "up-empty") { V2Empty("لا توجد مواعيد قادمة", "المهام المسجلة في التقويم تظهر هنا يوماً بيوم.") }
        } else {
            // One heading per day («اليوم», «بكرة», «يوم الخميس», «الأحد 7/12»), so a long list reads as a calendar.
            shown.groupBy { it.date.take(10) }.forEach { (day, tasks) ->
                val label = DayText.relative(day, data.today).let { r -> if (r.startsWith("يوم ") || r == "اليوم" || r == "بكرة") "$r · ${DayText.shortDate(day)}" else r.ifBlank { day } }
                item(key = "day-$day") { V2Section(label) }
                v2Rows(tasks, key = { "up-${it.id}" }) { t -> V2TaskRow(t, data, actions, onOpen) }
            }
            if (upcoming.size > shown.size) item(key = "more") {
                Text("يظهر أقرب ${shown.size} موعد من ${upcoming.size}.", style = V2Type.small, color = LocalV2.current.muted,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }
        }
    }
}

/**
 * One calendar task. Tapping the row opens its committee; marking it done is its own 48dp check on the start side
 * (never the whole row), and the message that follows offers «تراجع».
 */
@Composable
private fun V2TaskRow(t: com.example.data.model.ScheduleTask, data: V2Data, actions: V2Actions, onOpen: (String) -> Unit) {
    val p = LocalV2.current
    val undo = LocalV2Undo.current
    val committee = t.committeeId?.takeIf { id -> data.committees.any { it.id == id } }
    V2Row(
        title = t.title,
        subtitle = listOfNotNull(DayText.relative(t.date.take(10), data.today), t.time.ifBlank { null }, t.committeeNumber?.let { "لجنة $it" }).joinToString(" · "),
        mark = {
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .toggleable(value = t.completed, role = Role.Checkbox, onValueChange = {
                        actions.toggleTask(t.id)
                        if (!t.completed) undo.offer("اتعلّمت «${t.title}» كمنجزة") { actions.toggleTask(t.id) }
                    })
                    .semantics { contentDescription = "«${t.title}» منجزة" },
                contentAlignment = Alignment.Center
            ) {
                Icon(if (t.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null, tint = if (t.completed) p.leaf else p.muted)
            }
        },
        trailing = { if (t.priority == "urgent") V2Tag("عاجل", V2Tone.LATE) },
        onClick = committee?.let { { onOpen(it) } },
        actionLabel = "فتح اللجنة"
    )
}

@Composable
private fun V2FeedRow(f: com.example.domain.FeedItem, data: V2Data, onOpen: (String) -> Unit) {
    val c = f.committeeId?.let { id -> data.committees.firstOrNull { it.id == id } }
    V2Row(
        title = v2FeedTitle(f, c),
        subtitle = listOf(DayText.relative(f.date, data.today), f.place).filter { it.isNotBlank() }.joinToString(" · "),
        mark = {
            if (c != null) V2Mark(c.committeeNumber.toString(), late = f.overdue)
            else V2Mark(icon = Icons.Default.CalendarMonth, late = f.overdue)
        },
        trailing = {
            when (f.kind) {
                FeedKind.CEREMONY -> V2Tag("حفل", V2Tone.WATCH)
                FeedKind.EXAM -> V2Tag("امتحان", V2Tone.GO)
                FeedKind.ACTION -> V2Tag("مطلوب منك", V2Tone.ACT)
                FeedKind.TASK -> if (f.overdue) V2Tag("متأخرة", V2Tone.LATE) else Unit
            }
        },
        onClick = c?.let { { onOpen(it.id) } }
    )
}

/**
 * The row's badge already shows the committee number, so the title drops the "لجنة #N" the shared
 * feed puts in front, and the kind (exam, ceremony) is said once, by the tag.
 */
internal fun v2FeedTitle(f: com.example.domain.FeedItem, c: com.example.data.model.Committee?): String {
    if (c == null) return f.title
    return when (f.kind) {
        FeedKind.EXAM, FeedKind.CEREMONY -> c.committeeName.ifBlank { f.title }
        FeedKind.ACTION -> f.title.replace(Regex("^لجنة #\\d+:\\s*"), "").ifBlank { f.title }
        // The row's mark already says which committee; a task title ending «لجنة 12» doesn't say it again.
        FeedKind.TASK -> f.title.replace(Regex("\\s*[-–:]?\\s*لجنة\\s*#?\\d+\\s*$"), "").ifBlank { f.title }
    }
}

/** A round phone button for a person's row (the row itself never dials). */
@Composable
fun V2CallButton(name: String, onCall: () -> Unit) {
    val p = LocalV2.current
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(p.tonal).clickable(role = Role.Button, onClick = onCall)
            .semantics { contentDescription = "اتصال بـ $name" },
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Default.Phone, null, tint = p.ink, modifier = Modifier.size(20.dp)) }
}

/** The text sizes offered in «حجم الخط»: a multiplier on top of the phone's own font size. */
internal val FONT_SCALES = listOf(1f to "عادي", 1.15f to "كبير", 1.3f to "كبير جدًا")

internal fun fontScaleName(f: Float): String = FONT_SCALES.firstOrNull { kotlin.math.abs(it.first - f) < 0.01f }?.second ?: "عادي"
