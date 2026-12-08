package com.example.ui.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Committee
import com.example.data.model.SystemPermissions
import com.example.data.remote.PermissionProfileDto
import com.example.data.remote.Permissions
import com.example.data.remote.StaffUserDto
import java.security.SecureRandom
import java.util.UUID

/**
 * The five system roles and their Arabic descriptions, aligned with the web app (src/types/index.ts SYSTEM_ROLES).
 */
data class V2RoleInfo(val key: String, val title: String, val shortLabel: String, val description: String)

object V2RoleCatalog {
    val ALL = listOf(
        V2RoleInfo(
            key = "super_admin",
            title = "المشرف العام (سوبر أدمن)",
            shortLabel = "مشرف عام",
            description = "يرى كل شيء، بما فيه حسابات الأدمن، ويدير الأدمنز وسجلات التدقيق وقاعدة البيانات."
        ),
        V2RoleInfo(
            key = "admin",
            title = "أدمن",
            shortLabel = "أدمن",
            description = "كل الصلاحيات عدا صلاحيات السوبر أدمن: ينشئ اللجان ويحدد شيخها، يرسلها للمدير ويعتمدها، ويرسل التنبيهات ويدخل بعين أي مستخدم."
        ),
        V2RoleInfo(
            key = "exams_manager",
            title = "مدير إدارة الحفلات والامتحانات",
            shortLabel = "مدير الحفلات والامتحانات",
            description = "تصله اللجان التي يرسلها الأدمن: يعيّن المراقبين والسائق ويفعّل اللجنة، ثم ينشئ الحفلة ويعيّن مشايخها بعد الاعتماد."
        ),
        V2RoleInfo(
            key = "committee_head",
            title = "شيخ لجنة",
            shortLabel = "شيخ لجنة",
            description = "صاحب اللجنة: يتابع مراحلها ويعرف مراقبيها ومشايخ حفلتها. يعيّن فيها فقط إذا أعطاه المدير صلاحية التعيين."
        ),
        V2RoleInfo(
            key = "sheikh",
            title = "شيخ",
            shortLabel = "شيخ",
            description = "يُكلَّف مراقبًا في لجنة أو شيخًا لحفلة؛ يرى ما كُلّف به فقط ويصله تنبيه بالتفاصيل، ويمكنه الاعتذار."
        )
    )

    fun of(key: String): V2RoleInfo = ALL.firstOrNull { it.key == key } ?: ALL.last()
}

private fun v2TemporaryPassword(): String {
    val letters = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz"
    val digits = "23456789"
    val r = SecureRandom()
    val chars = (1..6).map { letters[r.nextInt(letters.length)] } + (1..4).map { digits[r.nextInt(digits.length)] }
    return chars.shuffled(r).joinToString("")
}

/**
 * Create a new user or edit an existing user's role, system permissions, permission profile, and committee/exam scopes.
 */
@Composable
fun V2UserAccessDialog(
    user: StaffUserDto?,
    data: V2Data,
    canGrant: Boolean,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (body: Map<String, Any?>, successMsg: String, done: (Boolean) -> Unit) -> Unit,
    onDelete: (StaffUserDto) -> Unit
) {
    val p = LocalV2.current
    val isSuperAdmin = Permissions.role == "super_admin"
    val grantable = remember(isSuperAdmin) {
        Permissions.grantableRoles.filter { isSuperAdmin || it != "super_admin" }
    }
    val canAssignCommittee: (Committee) -> Boolean = { canGrant || Permissions.inScope(it.id) }

    var name by remember(user?.id) { mutableStateOf(user?.name ?: "") }
    var phone by remember(user?.id) { mutableStateOf(user?.phone ?: "") }
    var email by remember(user?.id) { mutableStateOf(user?.email ?: "") }
    var password by remember(user?.id) { mutableStateOf(if (user == null) v2TemporaryPassword() else "") }
    var role by remember(user?.id) { mutableStateOf(user?.role ?: "sheikh") }
    var profileId by remember(user?.id) { mutableStateOf(user?.profileId ?: "") }
    var perms by remember(user?.id) { mutableStateOf(user?.permissions ?: emptyList()) }
    var allCommittees by remember(user?.id) { mutableStateOf(user?.allCommitteesAllowed ?: false) }
    var committeeIds by remember(user?.id) { mutableStateOf(user?.assignedCommitteeIds ?: emptyList()) }
    var allExams by remember(user?.id) { mutableStateOf(user?.allExamsAllowed ?: false) }
    var examIds by remember(user?.id) { mutableStateOf(user?.allowedExamIds ?: emptyList()) }
    var committeeQuery by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val availableCommittees = remember(data.committees, committeeQuery, canGrant) {
        val q = committeeQuery.trim()
        data.committees.filter(canAssignCommittee)
            .sortedWith(compareBy({ it.courseName }, { it.committeeNumber }))
            .filter {
                q.isEmpty() || it.committeeNumber.toString() == q.removePrefix("#") ||
                    it.committeeName.contains(q) || it.sheikhName.contains(q)
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.sheet,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (user != null) V2Avatar(user.name) else V2Mark(icon = Icons.Default.PersonAdd)
                Column {
                    Text(if (user == null) "إضافة مستخدم جديد" else user.name, style = V2Type.heading, color = p.ink)
                    if (user != null) {
                        Text(V2RoleCatalog.of(user.role).title, style = V2Type.small, color = p.muted)
                    }
                }
            }
        },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val canManage = Permissions.can("users.manage")
                if (user == null || canManage) {
                    OutlinedTextField(
                        name, { name = it }, label = { Text("الاسم الكامل *") }, singleLine = true,
                        textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        phone, { phone = it }, label = { Text("رقم الموبايل *") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        email, { email = it }, label = { Text("البريد الإلكتروني (اختياري)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (user == null) {
                        OutlinedTextField(
                            password, { password = it }, label = { Text("كلمة المرور المؤقتة *") }, singleLine = true,
                            supportingText = { Text("سيُطلب من المستخدم تغييرها عند أول دخول.") },
                            textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (canGrant) {
                    Text("الدور الوظيفي", style = V2Type.label, color = p.muted)
                    V2Group {
                        grantable.forEachIndexed { i, rKey ->
                            if (i > 0) V2Divider()
                            val info = V2RoleCatalog.of(rKey)
                            V2Row(
                                title = info.title,
                                subtitle = info.description,
                                selected = role == rKey,
                                onClick = { role = rKey },
                                mark = {
                                    Icon(
                                        if (role == rKey) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        null,
                                        tint = if (role == rKey) p.cta else p.muted
                                    )
                                }
                            )
                        }
                    }

                    if (data.profiles.isNotEmpty()) {
                        Text("قالب الصلاحيات (بروفايل)", style = V2Type.label, color = p.muted)
                        V2Group {
                            V2Row(
                                title = "تخصيص يدوي (بدون قالب)",
                                subtitle = "حدد الصلاحيات واللجان بالأسفل",
                                selected = profileId.isBlank(),
                                onClick = { profileId = "" },
                                mark = {
                                    Icon(
                                        if (profileId.isBlank()) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        null,
                                        tint = if (profileId.isBlank()) p.cta else p.muted
                                    )
                                }
                            )
                            data.profiles.forEach { prof ->
                                V2Divider()
                                val sel = profileId == prof.id
                                V2Row(
                                    title = prof.name,
                                    subtitle = prof.description.ifBlank {
                                        "${prof.permissions.size} صلاحية · " +
                                            if (prof.allCommitteesAllowed) "كل اللجان" else "${prof.allowedCommitteeIds.size} لجنة"
                                    },
                                    selected = sel,
                                    onClick = {
                                        profileId = prof.id
                                        perms = prof.permissions
                                        allCommittees = prof.allCommitteesAllowed
                                        committeeIds = prof.allowedCommitteeIds
                                        allExams = prof.allExamsAllowed
                                        examIds = prof.allowedExamIds
                                    },
                                    mark = {
                                        Icon(
                                            if (sel) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            null,
                                            tint = if (sel) p.cta else p.muted
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (profileId.isBlank()) {
                        Text("الصلاحيات الإضافية", style = V2Type.label, color = p.muted)
                        V2Group {
                            SystemPermissions.ALL_PERMISSIONS.forEachIndexed { i, (permId, label) ->
                                if (i > 0) V2Divider()
                                val checked = permId in perms
                                V2Row(
                                    title = label,
                                    selected = checked,
                                    multiple = true,
                                    onClick = {
                                        perms = if (checked) perms - permId else perms + permId
                                    },
                                    mark = {
                                        Icon(
                                            if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            null,
                                            tint = if (checked) p.cta else p.muted
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                if (profileId.isBlank()) {
                    Text("نطاق اللجان", style = V2Type.label, color = p.muted)
                    V2Group {
                        if (canGrant) {
                            V2Row(
                                title = "كل اللجان",
                                subtitle = "يصل إلى جميع اللجان الحالية والقادمة",
                                selected = allCommittees,
                                multiple = true,
                                onClick = { allCommittees = !allCommittees },
                                mark = {
                                    Icon(
                                        if (allCommittees) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        null,
                                        tint = if (allCommittees) p.cta else p.muted
                                    )
                                }
                            )
                        }
                        if (!allCommittees) {
                            if (canGrant && availableCommittees.isNotEmpty()) V2Divider()
                            if (data.committees.size > 6) {
                                Column(Modifier.padding(12.dp)) {
                                    V2SearchField(committeeQuery, { committeeQuery = it }, "ابحث برقم اللجنة أو اسمها")
                                }
                            }
                            if (availableCommittees.isEmpty()) {
                                V2Row("لا توجد لجان متاحة", "جرب البحث باسم آخر")
                            } else {
                                availableCommittees.forEachIndexed { i, c ->
                                    if (i > 0) V2Divider()
                                    val on = c.id in committeeIds
                                    V2Row(
                                        title = "لجنة #${c.committeeNumber} — ${c.committeeName}",
                                        subtitle = c.courseName.ifBlank { null },
                                        selected = on,
                                        multiple = true,
                                        onClick = { committeeIds = if (on) committeeIds - c.id else committeeIds + c.id },
                                        mark = {
                                            Icon(
                                                if (on) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                null,
                                                tint = if (on) p.cta else p.muted
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (canGrant && data.exams.isNotEmpty()) {
                        Text("نطاق الامتحانات", style = V2Type.label, color = p.muted)
                        V2Group {
                            V2Row(
                                title = "كل الامتحانات",
                                subtitle = "يفتح جميع نماذج الامتحانات",
                                selected = allExams,
                                multiple = true,
                                onClick = { allExams = !allExams },
                                mark = {
                                    Icon(
                                        if (allExams) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        null,
                                        tint = if (allExams) p.cta else p.muted
                                    )
                                }
                            )
                            if (!allExams) {
                                data.exams.forEach { ex ->
                                    V2Divider()
                                    val on = ex.id in examIds
                                    V2Row(
                                        title = ex.title,
                                        subtitle = ex.book.ifBlank { null },
                                        selected = on,
                                        multiple = true,
                                        onClick = { examIds = if (on) examIds - ex.id else examIds + ex.id },
                                        mark = {
                                            Icon(
                                                if (on) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                null,
                                                tint = if (on) p.cta else p.muted
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (user != null && canDelete && user.id != data.user.id && (isSuperAdmin || user.role != "admin" && user.role != "super_admin")) {
                    V2Button(
                        text = "حذف الحساب",
                        onClick = { confirmDelete = true },
                        kind = V2ButtonKind.OUTLINE,
                        icon = Icons.Default.Delete,
                        contentColor = p.brick,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            val valid = name.isNotBlank() && phone.isNotBlank() && (user != null || password.length >= 6)
            TextButton(
                enabled = valid && !saving,
                onClick = {
                    val body = mutableMapOf<String, Any?>()
                    if (user == null) {
                        body["name"] = name.trim()
                        body["phone"] = phone.trim()
                        if (email.isNotBlank()) body["email"] = email.trim()
                        body["password"] = password
                        body["mustChangePassword"] = true
                        body["status"] = "approved"
                        if (canGrant) {
                            body["role"] = role
                            if (profileId.isNotBlank()) {
                                body["profileId"] = profileId
                            } else {
                                body["permissions"] = perms
                                body["allCommitteesAllowed"] = allCommittees
                                if (!allCommittees) body["assignedCommitteeIds"] = committeeIds
                                body["allExamsAllowed"] = allExams
                                if (!allExams) body["allowedExamIds"] = examIds
                            }
                        } else {
                            body["assignedCommitteeIds"] = committeeIds
                        }
                    } else {
                        body["id"] = user.id
                        body["name"] = name.trim()
                        body["phone"] = phone.trim()
                        body["email"] = email.trim().ifBlank { null }
                        body["expectedUpdatedAt"] = user.updatedAt
                        if (canGrant) {
                            if (role != user.role) body["role"] = role
                            if (profileId.isNotBlank() && profileId != (user.profileId ?: "")) {
                                body["profileId"] = profileId
                            } else if (profileId.isBlank()) {
                                if (perms.sorted() != user.permissions.sorted()) body["permissions"] = perms
                                if (allCommittees != user.allCommitteesAllowed) body["allCommitteesAllowed"] = allCommittees
                                if (committeeIds.sorted() != user.assignedCommitteeIds.sorted()) body["assignedCommitteeIds"] = committeeIds
                                if (allExams != user.allExamsAllowed) body["allExamsAllowed"] = allExams
                                if (examIds.sorted() != user.allowedExamIds.sorted()) body["allowedExamIds"] = examIds
                            }
                        } else if (committeeIds.sorted() != user.assignedCommitteeIds.sorted()) {
                            body["assignedCommitteeIds"] = committeeIds
                        }
                    }
                    saving = true
                    val msg = if (user == null) "تم إضافة ${name.trim()} ✓" else "تم حفظ صلاحيات ${user.name} ✓"
                    onSave(body, msg) { ok ->
                        saving = false
                        if (ok) onDismiss()
                    }
                }
            ) {
                Text(if (saving) "جارٍ الحفظ…" else if (user == null) "إضافة" else "حفظ التعديلات", style = V2Type.bodyStrong)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", style = V2Type.body) }
        }
    )

    if (confirmDelete && user != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = p.sheet,
            title = { Text("حذف حساب ${user.name}؟", style = V2Type.heading, color = p.ink) },
            text = { Text("سيتم إزالة الحساب من المنظومة نهائياً ولا يمكن التراجع عن هذا الإجراء.", style = V2Type.body, color = p.muted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(user)
                    onDismiss()
                }) { Text("حذف نهائياً", style = V2Type.bodyStrong, color = p.brick) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("تراجع", style = V2Type.body) }
            }
        )
    }
}

/**
 * Full-featured V2 approval dialog for join requests: supports all grantable roles,
 * permission profiles, custom permissions, and committee assignment.
 */
@Composable
fun V2ApproveAccessDialog(
    u: StaffUserDto,
    data: V2Data,
    onDismiss: () -> Unit,
    onApprove: (access: Map<String, Any?>) -> Unit
) {
    val p = LocalV2.current
    val canGrant = Permissions.can("users.grant")
    val isSuperAdmin = Permissions.role == "super_admin"
    val grantable = remember(isSuperAdmin) {
        Permissions.grantableRoles.filter { isSuperAdmin || it != "super_admin" }
    }
    val canAssign: (Committee) -> Boolean = { canGrant || Permissions.inScope(it.id) }

    var role by remember { mutableStateOf(if (u.role in grantable) u.role else "sheikh") }
    var profileId by remember { mutableStateOf("") }
    var perms by remember { mutableStateOf(emptyList<String>()) }
    var all by remember { mutableStateOf(false) }
    val preferred = remember(data.committees, u.preferredCommittees) {
        data.committees.filter { (u.preferredCommittees ?: emptyList()).contains(it.committeeNumber) && canAssign(it) }
    }
    var picked by remember {
        mutableStateOf(
            if (preferred.size == preferred.map { it.committeeNumber }.toSet().size) preferred.map { it.id }.toSet()
            else emptySet()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.sheet,
        title = { Text("اعتماد ${u.name}", style = V2Type.heading, color = p.ink) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (canGrant) {
                    Text("الدور الوظيفي", style = V2Type.label, color = p.muted)
                    V2Group {
                        grantable.forEachIndexed { i, rKey ->
                            if (i > 0) V2Divider()
                            val info = V2RoleCatalog.of(rKey)
                            V2Row(
                                title = info.title,
                                subtitle = info.description,
                                selected = role == rKey,
                                onClick = { role = rKey },
                                mark = {
                                    Icon(
                                        if (role == rKey) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        null,
                                        tint = if (role == rKey) p.cta else p.muted
                                    )
                                }
                            )
                        }
                    }

                    if (data.profiles.isNotEmpty()) {
                        Text("قالب صلاحيات جاهز", style = V2Type.label, color = p.muted)
                        V2Group {
                            V2Row(
                                title = "تحديد يدوي",
                                selected = profileId.isBlank(),
                                onClick = { profileId = "" },
                                mark = {
                                    Icon(
                                        if (profileId.isBlank()) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        null,
                                        tint = if (profileId.isBlank()) p.cta else p.muted
                                    )
                                }
                            )
                            data.profiles.forEach { prof ->
                                V2Divider()
                                V2Row(
                                    title = prof.name,
                                    subtitle = prof.description.ifBlank { "${prof.permissions.size} صلاحية" },
                                    selected = profileId == prof.id,
                                    onClick = { profileId = prof.id },
                                    mark = {
                                        Icon(
                                            if (profileId == prof.id) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            null,
                                            tint = if (profileId == prof.id) p.cta else p.muted
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (profileId.isBlank()) {
                        Text("الصلاحيات", style = V2Type.label, color = p.muted)
                        V2Group {
                            SystemPermissions.ALL_PERMISSIONS.forEachIndexed { i, (id, label) ->
                                if (i > 0) V2Divider()
                                val on = id in perms
                                V2Row(
                                    title = label,
                                    selected = on,
                                    multiple = true,
                                    onClick = { perms = if (on) perms - id else perms + id },
                                    mark = {
                                        Icon(
                                            if (on) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            null,
                                            tint = if (on) p.cta else p.muted
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                if (profileId.isBlank()) {
                    Text("اللجان المسندة", style = V2Type.label, color = p.muted)
                    V2Group {
                        if (canGrant) {
                            V2Row(
                                title = "كل اللجان",
                                subtitle = "يشوف كل لجان الدورة",
                                selected = all,
                                multiple = true,
                                onClick = { all = !all },
                                mark = {
                                    Icon(
                                        if (all) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        null,
                                        tint = if (all) p.cta else p.muted
                                    )
                                }
                            )
                        }
                        if (!all) {
                            data.committees.filter(canAssign).sortedBy { it.committeeNumber }.forEachIndexed { i, c ->
                                if (canGrant || i > 0) V2Divider()
                                val on = c.id in picked
                                V2Row(
                                    title = "لجنة ${c.committeeNumber}",
                                    subtitle = c.committeeName,
                                    selected = on,
                                    multiple = true,
                                    onClick = { picked = if (on) picked - c.id else picked + c.id },
                                    mark = {
                                        Icon(
                                            if (on) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            null,
                                            tint = if (on) p.cta else p.muted
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val ready = profileId.isNotBlank() || all || picked.isNotEmpty() || role == "admin" || role == "exams_manager"
            TextButton(
                enabled = ready,
                onClick = {
                    val access = mutableMapOf<String, Any?>()
                    if (canGrant) {
                        access["role"] = role
                        if (profileId.isNotBlank()) {
                            access["profileId"] = profileId
                        } else {
                            if (perms.isNotEmpty()) access["permissions"] = perms
                            if (all) access["allCommitteesAllowed"] = true
                            else access["assignedCommitteeIds"] = picked.toList()
                        }
                    } else {
                        access["assignedCommitteeIds"] = picked.toList()
                    }
                    onApprove(access)
                }
            ) {
                Text("اعتماد", style = V2Type.bodyStrong)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("رجوع", style = V2Type.body) }
        }
    )
}

/**
 * Native V2 sheet for viewing and managing Permission Profiles («قوالب الصلاحيات»)
 * and the 5 System Roles guide («دليل الأدوار والصلاحيات»).
 */
@Composable
fun V2RolesAndProfilesDialog(
    data: V2Data,
    canWriteProfiles: Boolean,
    onDismiss: () -> Unit,
    onSaveProfile: (PermissionProfileDto, (Boolean) -> Unit) -> Unit,
    onDeleteProfile: (PermissionProfileDto) -> Unit
) {
    val p = LocalV2.current
    var tab by remember { mutableIntStateOf(0) }
    var editingProfile by remember { mutableStateOf<PermissionProfileDto?>(null) }
    var creatingProfile by remember { mutableStateOf(false) }
    var deletingProfile by remember { mutableStateOf<PermissionProfileDto?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.sheet,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                V2Mark(icon = Icons.Default.AdminPanelSettings)
                Column {
                    Text("أدوار وقوالب الصلاحيات", style = V2Type.heading, color = p.ink)
                    Text("إدارة قوالب الصلاحيات الجاهزة وأدوار المنظومة", style = V2Type.small, color = p.muted)
                }
            }
        },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    V2Chip("قوالب الصلاحيات (${data.profiles.size})", tab == 0) { tab = 0 }
                    V2Chip("دليل الأدوار", tab == 1) { tab = 1 }
                }

                if (tab == 0) {
                    if (canWriteProfiles) {
                        V2Button(
                            text = "إنشاء قالب صلاحيات جديد",
                            onClick = { creatingProfile = true },
                            kind = V2ButtonKind.CTA,
                            icon = Icons.Default.Add,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (data.profiles.isEmpty()) {
                        V2Empty("لا توجد قوالب صلاحيات بعد", "أنشئ قالباً جاهزاً لتطبيق الصلاحيات واللجان على الشيوخ بضغطة واحدة.")
                    } else {
                        V2Group {
                            data.profiles.forEachIndexed { i, prof ->
                                if (i > 0) V2Divider()
                                val summary = listOf(
                                    "${prof.permissions.size} صلاحية",
                                    if (prof.allCommitteesAllowed) "كل اللجان" else "${prof.allowedCommitteeIds.size} لجنة",
                                    if (prof.allExamsAllowed) "كل الامتحانات" else "${prof.allowedExamIds.size} امتحان"
                                ).joinToString(" · ")
                                V2Row(
                                    title = prof.name,
                                    subtitle = listOfNotNull(prof.description.takeIf { it.isNotBlank() }, summary).joinToString("\n"),
                                    mark = { V2Mark(icon = Icons.Default.Security) },
                                    trailing = if (canWriteProfiles) {
                                        {
                                            Row {
                                                IconButton(onClick = { editingProfile = prof }) {
                                                    Icon(Icons.Default.Edit, "تعديل", tint = p.ink)
                                                }
                                                IconButton(onClick = { deletingProfile = prof }) {
                                                    Icon(Icons.Default.Delete, "حذف", tint = p.brick)
                                                }
                                            }
                                        }
                                    } else null
                                )
                            }
                        }
                    }
                } else {
                    V2Group {
                        V2RoleCatalog.ALL.forEachIndexed { i, roleInfo ->
                            if (i > 0) V2Divider()
                            V2Row(
                                title = roleInfo.title,
                                subtitle = roleInfo.description,
                                mark = { V2Mark(icon = Icons.Default.Shield) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("الصلاحيات المتاحة في المنظومة", style = V2Type.label, color = p.muted)
                    V2Group {
                        SystemPermissions.ALL_PERMISSIONS.forEachIndexed { i, (_, label) ->
                            if (i > 0) V2Divider()
                            V2Row(title = label, mark = { V2Mark(icon = Icons.Default.CheckCircle) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق", style = V2Type.bodyStrong) }
        }
    )

    if (creatingProfile || editingProfile != null) {
        V2ProfileEditorDialog(
            profile = editingProfile,
            data = data,
            onDismiss = { creatingProfile = false; editingProfile = null },
            onSave = { prof, done ->
                onSaveProfile(prof) { ok ->
                    done(ok)
                    if (ok) {
                        creatingProfile = false
                        editingProfile = null
                    }
                }
            }
        )
    }

    deletingProfile?.let { prof ->
        AlertDialog(
            onDismissRequest = { deletingProfile = null },
            containerColor = p.sheet,
            title = { Text("حذف قالب «${prof.name}»؟", style = V2Type.heading, color = p.ink) },
            text = { Text("لن يتأثر من تم تطبيق القالب عليهم مسبقاً.", style = V2Type.body, color = p.muted) },
            confirmButton = {
                TextButton(onClick = { onDeleteProfile(prof); deletingProfile = null }) {
                    Text("حذف", style = V2Type.bodyStrong, color = p.brick)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProfile = null }) { Text("إلغاء", style = V2Type.body) }
            }
        )
    }
}

@Composable
private fun V2ProfileEditorDialog(
    profile: PermissionProfileDto?,
    data: V2Data,
    onDismiss: () -> Unit,
    onSave: (PermissionProfileDto, (Boolean) -> Unit) -> Unit
) {
    val p = LocalV2.current
    var name by remember { mutableStateOf(profile?.name ?: "") }
    var description by remember { mutableStateOf(profile?.description ?: "") }
    var perms by remember { mutableStateOf(profile?.permissions ?: emptyList()) }
    var allCommittees by remember { mutableStateOf(profile?.allCommitteesAllowed ?: false) }
    var committeeIds by remember { mutableStateOf(profile?.allowedCommitteeIds ?: emptyList()) }
    var allExams by remember { mutableStateOf(profile?.allExamsAllowed ?: true) }
    var examIds by remember { mutableStateOf(profile?.allowedExamIds ?: emptyList()) }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.sheet,
        title = { Text(if (profile == null) "إنشاء قالب صلاحيات" else "تعديل: ${profile.name}", style = V2Type.heading, color = p.ink) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    name, { name = it }, label = { Text("اسم القالب *") }, singleLine = true,
                    textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    description, { description = it }, label = { Text("وصف مختصر") },
                    textStyle = V2Type.body, shape = RoundedCornerShape(16.dp), colors = v2FieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("الصلاحيات", style = V2Type.label, color = p.muted)
                V2Group {
                    SystemPermissions.ALL_PERMISSIONS.forEachIndexed { i, (id, label) ->
                        if (i > 0) V2Divider()
                        val on = id in perms
                        V2Row(
                            title = label,
                            selected = on,
                            multiple = true,
                            onClick = { perms = if (on) perms - id else perms + id },
                            mark = {
                                Icon(
                                    if (on) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    null,
                                    tint = if (on) p.cta else p.muted
                                )
                            }
                        )
                    }
                }
                Text("اللجان المسموح بها", style = V2Type.label, color = p.muted)
                V2Group {
                    V2Row(
                        title = "كل اللجان",
                        selected = allCommittees,
                        multiple = true,
                        onClick = { allCommittees = !allCommittees },
                        mark = {
                            Icon(
                                if (allCommittees) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                null,
                                tint = if (allCommittees) p.cta else p.muted
                            )
                        }
                    )
                    if (!allCommittees) {
                        data.committees.sortedBy { it.committeeNumber }.forEach { c ->
                            V2Divider()
                            val on = c.id in committeeIds
                            V2Row(
                                title = "لجنة #${c.committeeNumber} — ${c.committeeName}",
                                selected = on,
                                multiple = true,
                                onClick = { committeeIds = if (on) committeeIds - c.id else committeeIds + c.id },
                                mark = {
                                    Icon(
                                        if (on) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        null,
                                        tint = if (on) p.cta else p.muted
                                    )
                                }
                            )
                        }
                    }
                }
                if (data.exams.isNotEmpty()) {
                    Text("الامتحانات المسموح بها", style = V2Type.label, color = p.muted)
                    V2Group {
                        V2Row(
                            title = "كل الامتحانات",
                            selected = allExams,
                            multiple = true,
                            onClick = { allExams = !allExams },
                            mark = {
                                Icon(
                                    if (allExams) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    null,
                                    tint = if (allExams) p.cta else p.muted
                                )
                            }
                        )
                        if (!allExams) {
                            data.exams.forEach { ex ->
                                V2Divider()
                                val on = ex.id in examIds
                                V2Row(
                                    title = ex.title,
                                    selected = on,
                                    multiple = true,
                                    onClick = { examIds = if (on) examIds - ex.id else examIds + ex.id },
                                    mark = {
                                        Icon(
                                            if (on) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            null,
                                            tint = if (on) p.cta else p.muted
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && !saving,
                onClick = {
                    val ids = if (allCommittees) emptyList() else committeeIds
                    saving = true
                    onSave(
                        PermissionProfileDto(
                            id = profile?.id ?: "profile_${UUID.randomUUID()}",
                            name = name.trim(),
                            description = description.trim(),
                            badgeColor = profile?.badgeColor ?: "emerald",
                            allowedCommitteeIds = ids,
                            allowedCommittees = data.committees.filter { it.id in ids }.map { it.committeeNumber },
                            allCommitteesAllowed = allCommittees,
                            allowedExamIds = if (allExams) emptyList() else examIds,
                            allExamsAllowed = allExams,
                            permissions = perms,
                            isDefault = profile?.isDefault ?: false,
                            createdBy = data.user.name,
                            createdAt = profile?.createdAt
                        )
                    ) { saving = false }
                }
            ) { Text(if (saving) "جارٍ الحفظ…" else "حفظ القالب", style = V2Type.bodyStrong) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", style = V2Type.body) } }
    )
}
