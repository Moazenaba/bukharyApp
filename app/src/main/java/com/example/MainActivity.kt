package com.example

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.platform.LocalConfiguration
import com.example.ui.components.BukhariNavigationRail
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import com.example.ui.AppNavScreen
import com.example.ui.MainViewModel
import com.example.ui.components.BukhariBottomNavBar
import com.example.ui.components.BukhariTopBar
import com.example.ui.screens.committees.COMMITTEE_DATA_TAB
import com.example.ui.screens.committees.CommitteeDetailModal
import com.example.ui.screens.committees.CommitteesScreen
import com.example.ui.screens.course_tracker.SummerCourseTrackerScreen
import com.example.ui.screens.database.DatabaseInspectorScreen
import com.example.ui.screens.exams.ExamsScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.login.CentralLoginPortal
import com.example.ui.screens.schedule.ScheduleScreen
import com.example.ui.screens.stats.StatisticsScreen
import com.example.ui.theme.BukhariTheme
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    /** Opens a downloaded exam PDF in the user's PDF viewer; without one, offers to save or share it. */
    private fun openPdf(file: File) {
        val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                startActivity(Intent.createChooser(send, file.name))
            } catch (e2: ActivityNotFoundException) {
                viewModel.showMessage("لا يوجد تطبيق لعرض ملفات PDF على هذا الجهاز")
            }
        }
    }

    private val askNotifications = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }

    override fun onStop() {
        super.onStop()
        // A downloaded update is installed shortly after the user leaves the app (not on rotation).
        if (!isChangingConfigurations) com.example.update.UpdateWorker.runAfterLeaving(applicationContext)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val committeeId = intent.getStringExtra(com.example.push.PushNotifications.EXTRA_COMMITTEE_ID)
        if (!committeeId.isNullOrBlank()) {
            // A notice about a committee (assigned, activated, ceremony moved…) opens that committee.
            viewModel.openCommitteeDetail(committeeId)
        } else if (intent.getBooleanExtra(com.example.push.PushNotifications.EXTRA_OPEN_NOTIFICATIONS, false)) {
            viewModel.navigateTo(com.example.ui.AppNavScreen.NOTIFICATIONS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.example.push.PushNotifications.init(this)
        com.example.update.UpdateWorker.schedule(this)
        val openNotifications = intent?.getBooleanExtra(com.example.push.PushNotifications.EXTRA_OPEN_NOTIFICATIONS, false) == true
        // A tapped notice about a committee (from the tray, also when the app was closed: FCM puts its data in the extras).
        val openCommitteeId = intent?.getStringExtra(com.example.push.PushNotifications.EXTRA_COMMITTEE_ID)?.takeIf { it.isNotBlank() }

        // While the app is on screen it refreshes on return and every minute (data entered on the web
        // or another phone appears without restarting the app).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    viewModel.refreshWhileVisible()
                    kotlinx.coroutines.delay(60_000)
                }
            }
        }
        // The status dot: a tiny ping every 15 seconds while the app is on screen (nothing in the background).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                com.example.monitor.ClientInfo.refresh(this@MainActivity)
                while (true) {
                    viewModel.ping()
                    kotlinx.coroutines.delay(15_000)
                }
            }
        }

        // The look is decided before the first frame, so a dark phone never flashes the light screens.
        val uiPrefs = getSharedPreferences("bukhari_ui", MODE_PRIVATE)
        val themeMode = androidx.compose.runtime.mutableStateOf(com.example.ui.theme.ThemeMode.fromKey(uiPrefs.getString("theme_mode", null)))
        val shellPref = androidx.compose.runtime.mutableStateOf(com.example.domain.ShellPref.fromKey(uiPrefs.getString("shell_pref", null)))
        val v2Theme = androidx.compose.runtime.mutableStateOf(uiPrefs.getString("v2_theme", null) ?: com.example.domain.v2.V2Themes.AUTO)
        val fontScale = androidx.compose.runtime.mutableStateOf(uiPrefs.getFloat("font_scale", 1f))
        fun phoneIsDark() =
            (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        com.example.ui.theme.ThemeState.dark = com.example.ui.theme.ThemeMode.isDark(themeMode.value, phoneIsDark())

        // After an update: once, on the first open of the new version, a banner at the top and a notification in
        // the phone's notification list (not on a fresh install, and not on the next opens of the same version).
        val justUpdated = androidx.compose.runtime.mutableStateOf(false)
        run {
            val stored = if (uiPrefs.contains("last_version_code")) uiPrefs.getInt("last_version_code", 0) else null
            val info = runCatching { packageManager.getPackageInfo(packageName, 0) }.getOrNull()
            val announce = com.example.domain.WhatsNew.shouldAnnounce(
                stored, BuildConfig.VERSION_CODE, info?.firstInstallTime ?: 0L, info?.lastUpdateTime ?: 0L
            )
            uiPrefs.edit().putInt("last_version_code", BuildConfig.VERSION_CODE).apply()
            if (announce) {
                justUpdated.value = true
                com.example.push.PushNotifications.show(
                    this, com.example.domain.WhatsNew.TITLE, com.example.domain.WhatsNew.MESSAGE, "info"
                )
            }
        }

        setContent {
            // «الواجهات 2» has its own colour themes: the system bars follow the chosen one, not the classic look.
            val signedIn = viewModel.isLoggedIn.collectAsStateWithLifecycle().value
            val inV2 = signedIn
            val v2Spec = com.example.domain.v2.V2Themes.of(v2Theme.value, phoneIsDark())
            BukhariTheme(
                darkTheme = if (inV2) v2Spec.dark else com.example.ui.theme.ThemeState.dark,
                lightBackgroundBehindStatusBar = !signedIn || (inV2 && !v2Spec.dark)
            ) {
                val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
                val isRestoring by viewModel.isRestoringSession.collectAsStateWithLifecycle()
                val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
                val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
                val currentScreen by viewModel.currentNavScreen.collectAsStateWithLifecycle()
                val selectedCommitteeId by viewModel.selectedCommitteeIdForDetail.collectAsStateWithLifecycle()
                val detailOpensOnEdit by viewModel.detailOpensOnEdit.collectAsStateWithLifecycle()

                val courses by viewModel.courses.collectAsStateWithLifecycle()
                val selectedCourseId by viewModel.selectedCourseId.collectAsStateWithLifecycle()
                val committees by viewModel.committees.collectAsStateWithLifecycle()
                val allCommittees by viewModel.allCommittees.collectAsStateWithLifecycle()
                val filteredCommittees by viewModel.filteredCommittees.collectAsStateWithLifecycle()
                val tasks by viewModel.tasks.collectAsStateWithLifecycle()
                val exams by viewModel.exams.collectAsStateWithLifecycle()
                val users by viewModel.users.collectAsStateWithLifecycle()
                val notifications by viewModel.notifications.collectAsStateWithLifecycle()
                val unsentCount by viewModel.unsentCount.collectAsStateWithLifecycle()
                val logoutConfirmation by viewModel.logoutConfirmation.collectAsStateWithLifecycle()
                val foreignUnsentWork by viewModel.foreignUnsentWork.collectAsStateWithLifecycle()
                val assignableUsers by viewModel.assignableUsers.collectAsStateWithLifecycle()
                val useV2 = currentUser != null
                val useSimple = !useV2 && currentUser?.let { com.example.domain.RoleShell.useSimple(it.role, shellPref.value) } == true
                var showChangePassword by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                val sheetRows by viewModel.sheetRows.collectAsStateWithLifecycle()
                val databaseStatus by viewModel.databaseStatus.collectAsStateWithLifecycle()
                val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
                val isNetworkAvailable by viewModel.isNetworkAvailable.collectAsStateWithLifecycle()
                val lastSyncOk by viewModel.lastSyncOk.collectAsStateWithLifecycle()
                val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                val selectedStageFilter by viewModel.selectedStageFilter.collectAsStateWithLifecycle()
                val snackbarMessage by viewModel.snackBarMessage.collectAsStateWithLifecycle()
                val books by viewModel.books.collectAsStateWithLifecycle()
                val staffUsers by viewModel.staffUsers.collectAsStateWithLifecycle()
                val profiles by viewModel.profiles.collectAsStateWithLifecycle()
                val staffLoading by viewModel.staffLoading.collectAsStateWithLifecycle()
                val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
                val auditLoading by viewModel.auditLoading.collectAsStateWithLifecycle()
                val auditHasMore by viewModel.auditHasMore.collectAsStateWithLifecycle()
                val committeeFilters by viewModel.committeeFilters.collectAsStateWithLifecycle()
                val confirmRequest by viewModel.confirmRequest.collectAsStateWithLifecycle()
                var openAddCommittee by remember { androidx.compose.runtime.mutableStateOf(false) }
                var showExport by remember { androidx.compose.runtime.mutableStateOf(false) }

                val isWide = LocalConfiguration.current.screenWidthDp >= 600
                val onScreenSelected: (AppNavScreen) -> Unit = { screen ->
                    if (currentUser?.canAccessScreen(screen) == true) viewModel.navigateTo(screen)
                    else viewModel.showMessage("هذه الشاشة غير متاحة لدورك")
                }
                val snackbarHostState = remember { SnackbarHostState() }
                val defaultCourse = courses.find { it.isDefault } ?: courses.find { it.status == "active" }

                // Once signed in: ask for notification permission (Android 13+) and honour a tapped push.
                LaunchedEffect(isLoggedIn) {
                    if (isLoggedIn) {
                        if (com.example.push.PushNotifications.isConfigured && com.example.push.PushNotifications.needsPermission(this@MainActivity) &&
                            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                        ) askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        if (openCommitteeId != null) viewModel.openCommitteeDetail(openCommitteeId)
                        else if (openNotifications) viewModel.navigateTo(AppNavScreen.NOTIFICATIONS)
                    }
                }

                // App updates: downloaded quietly now, installed once the app leaves the screen (onStop).
                LaunchedEffect(Unit) { com.example.update.AppUpdater.onAppOpened(applicationContext) }
                val updateUi by com.example.update.AppUpdater.ui.collectAsStateWithLifecycle()
                when (val state = updateUi) {
                    com.example.update.AppUpdater.UiState.NeedsPermission -> androidx.compose.material3.AlertDialog(
                        onDismissRequest = { com.example.update.AppUpdater.dismissPermissionRequest(this@MainActivity) },
                        title = { Text("التحديث التلقائي") },
                        text = { Text("ليصلك كل تحديث جديد للتطبيق تلقائياً، اسمح للتطبيق بتثبيت التحديثات (مرة واحدة فقط): فعّل «السماح من هذا المصدر» ثم ارجع للتطبيق.") },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                com.example.update.AppUpdater.dismissPermissionRequest(this@MainActivity)
                                startActivity(com.example.update.AppUpdater.permissionSettingsIntent(this@MainActivity))
                            }) { Text("السماح") }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { com.example.update.AppUpdater.dismissPermissionRequest(this@MainActivity) }) { Text("لاحقاً") }
                        }
                    )
                    is com.example.update.AppUpdater.UiState.ReadyToInstall -> androidx.compose.material3.AlertDialog(
                        onDismissRequest = { com.example.update.AppUpdater.dismiss() },
                        title = { Text("تحديث جديد") },
                        text = { Text("الإصدار ${state.versionName} جاهز للتثبيت.") },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                lifecycleScope.launch { com.example.update.AppUpdater.installNow(applicationContext) }
                            }) { Text("تحديث الآن") }
                        },
                        dismissButton = { androidx.compose.material3.TextButton(onClick = { com.example.update.AppUpdater.dismiss() }) { Text("لاحقاً") } }
                    )
                    com.example.update.AppUpdater.UiState.Idle -> Unit
                }

                // The server's reason for a refused save stays on screen until it is read (a toast
                // vanished in a few seconds, and sat under the keyboard of the form being filled).
                // Messages from screens that have no view-model go to the same snackbar.
                LaunchedEffect(Unit) {
                    com.example.ui.components.UiMessages.messages.collect { viewModel.showMessage(it) }
                }

                val dialogError by viewModel.dialogError.collectAsStateWithLifecycle()
                dialogError?.let { message ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { viewModel.clearDialogError() },
                        title = { Text("تعذّر إتمام العملية") },
                        text = { Text(message) },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = { viewModel.clearDialogError() }) { Text("حسنًا") }
                        }
                    )
                }

                LaunchedEffect(snackbarMessage) {
                    snackbarMessage?.let { msg ->
                        viewModel.clearMessage()
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                // Logout with unsent writes: the user chooses; nothing is deleted without consent (MOB-02).
                logoutConfirmation?.let { count ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { viewModel.cancelLogout() },
                        title = { Text("تعديلات لم تُرسل بعد") },
                        text = {
                            Text("لديك $count من التعديلات لم تصل إلى الخادم. يمكنك إرسالها الآن، أو الخروج مع إبقائها على الجهاز لتُرسل بعد دخولك مرة أخرى، أو حذفها.")
                        },
                        confirmButton = {
                            Column(horizontalAlignment = Alignment.End) {
                                androidx.compose.material3.TextButton(onClick = { viewModel.syncThenLogout() }) { Text("إرسال ثم الخروج") }
                                androidx.compose.material3.TextButton(onClick = { viewModel.logout(discardUnsent = false) }) { Text("الخروج مع الإبقاء عليها") }
                                androidx.compose.material3.TextButton(onClick = { viewModel.logout(discardUnsent = true) }) {
                                    Text("حذفها والخروج", color = androidx.compose.ui.graphics.Color(0xFFB91C1C))
                                }
                            }
                        },
                        dismissButton = { androidx.compose.material3.TextButton(onClick = { viewModel.cancelLogout() }) { Text("إلغاء") } }
                    )
                }

                confirmRequest?.let { req ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { viewModel.dismissConfirm() },
                        title = { Text(req.title) },
                        text = { Text(req.message) },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = { viewModel.dismissConfirm(); req.onConfirm() }) {
                                Text(req.confirmLabel, color = androidx.compose.ui.graphics.Color(0xFFB91C1C))
                            }
                        },
                        dismissButton = { androidx.compose.material3.TextButton(onClick = { viewModel.dismissConfirm() }) { Text("إلغاء") } }
                    )
                }

                if (showExport) {
                    com.example.ui.screens.export.ExportDialog(
                        committees = committees,
                        courses = courses,
                        sheetRows = sheetRows,
                        onDismiss = { showExport = false }
                    )
                }

                // Another account left unsent work on this device: it is never sent as this user (MOB-01).
                if (foreignUnsentWork) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { viewModel.keepForeignUnsentWork() },
                        title = { Text("تعديلات حساب آخر") },
                        text = { Text("على هذا الجهاز تعديلات لم تُرسل من حساب آخر. لن تُرسل باسمك؛ تبقى حتى يدخل صاحبها، أو يمكنك حذفها.") },
                        confirmButton = { androidx.compose.material3.TextButton(onClick = { viewModel.keepForeignUnsentWork() }) { Text("إبقاؤها") } },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { viewModel.discardForeignUnsentWork() }) {
                                Text("حذفها", color = androidx.compose.ui.graphics.Color(0xFFB91C1C))
                            }
                        }
                    )
                }

                BackHandler(enabled = isLoggedIn && !useV2 && (selectedCommitteeId != null || currentScreen != AppNavScreen.HOME)) {
                    if (selectedCommitteeId != null) viewModel.closeCommitteeDetail()
                    else viewModel.navigateBack()
                }

                // The existing full committee form, reused by both looks.
                val committeeModal: @Composable (com.example.data.model.Committee, Int, () -> Unit) -> Unit = { c, tab, close ->
                                    // Fresh form state for each committee (no values carried over from the previous one).
                                    key(c.id) { CommitteeDetailModal(
                                        committee = c,
                                        currentUser = currentUser,
                                        initialTab = tab,
                                        onClose = close,
                                        onToggleStage = { stageKey, curr -> viewModel.toggleStage(c.id, stageKey, curr) },
                                        onAssistantReception = { phone, cancel -> viewModel.recordAssistantReception(c.id, phone, cancel) },
                                        onApproveExam = { revoke -> viewModel.approveExamReadiness(c.id, revoke) },
                                        onUpdateQuestion = { qId, done -> viewModel.updateQuestion(c.id, qId, done) },
                                        onUpdateScoring = { viewModel.updateScoring(c.id, it) },
                                        onUpdateAggregation = { viewModel.updateAggregation(c.id, it) },
                                        onUpdateCeremony = { viewModel.updateCeremony(c.id, it) },
                                        courses = courses,
                                        onSaveBase = { viewModel.saveCommittee(it) },
                                        onDelete = { viewModel.deleteCommittee(c.id) },
                                        onUpdateQuestionDetails = { qId, done, scorers, score, notes -> viewModel.updateQuestionDetails(c.id, qId, done, scorers, score, notes) },
                                        onSheetImported = { notes, count -> viewModel.recordSheetImport(c, notes, count) },
                                        onSaveExcelUrl = { url -> viewModel.saveExcelUrl(c, url) },
                                        staffCandidates = viewModel.ceremonyCandidates.collectAsStateWithLifecycle().value,
                                        onLoadStaffCandidates = { viewModel.loadCeremonyCandidates() },
                                        onSaveStaff = { ids -> viewModel.saveAssignments(mapOf(c.id to ids), emptyMap(), "تم تحديث شيوخ اللجنة ✓") }
                                    ) }
                }

                // One Scaffold for every state, so messages (e.g. login errors) are always visible.
                Scaffold(
                    topBar = {
                        if (isLoggedIn && !useSimple && !useV2) {
                            BukhariTopBar(
                                currentUser = currentUser,
                                notifications = notifications,
                                isSyncing = isSyncing,
                                isOnline = isNetworkAvailable && lastSyncOk,
                                activeCourseName = (courses.find { it.id == selectedCourseId } ?: defaultCourse)?.name,
                                courses = courses,
                                activeCourseId = selectedCourseId,
                                onSelectCourse = { viewModel.setSelectedCourseId(it) },
                                onSync = { viewModel.syncNow() },
                                onNavigate = { screen -> viewModel.navigateTo(screen) },
                                onMarkNotificationRead = { id -> viewModel.markNotificationRead(id) },
                                onLogout = { viewModel.requestLogout() },
                                onChangePassword = { showChangePassword = true }
                            )
                        }
                    },
                    bottomBar = {
                        if (isLoggedIn && !isWide && !useSimple && !useV2) {
                            BukhariBottomNavBar(
                                currentUser = currentUser,
                                currentScreen = currentScreen,
                                onScreenSelected = { screen ->
                                    if (currentUser?.canAccessScreen(screen) == true) viewModel.navigateTo(screen)
                                    else viewModel.showMessage("هذه الشاشة غير متاحة لدورك")
                                }
                            )
                        }
                    },
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    modifier = Modifier.fillMaxSize().imePadding()
                ) { innerPadding ->
                    when {
                        isRestoring -> Column(
                            modifier = Modifier.fillMaxSize().padding(innerPadding),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Text("جارٍ التحقق من الجلسة...")
                        }

                        !isLoggedIn -> CentralLoginPortal(
                            onLogin = { ident, pass -> viewModel.login(ident, pass) },
                            onRegisterRequest = { name, phone, email, role, pass, notes, onDone ->
                                viewModel.registerJoinRequest(name, phone, email, role, pass, notes, onDone)
                            },
                            onTrackRequest = { code, onResult -> viewModel.trackJoinRequest(code, onResult) },
                            isSubmitting = isSubmitting,
                            unsentCount = unsentCount,
                            loginError = viewModel.loginError.collectAsStateWithLifecycle().value,
                            modifier = Modifier.padding(innerPadding)
                        )

                        // After an admin reset nothing else opens until a new password is chosen (WEB-02, MOB-08).
                        currentUser?.mustChangePassword == true || showChangePassword -> com.example.ui.screens.account.ChangePasswordScreen(
                            forced = currentUser?.mustChangePassword == true,
                            isSubmitting = isSubmitting,
                            onSubmit = { current, next, onDone ->
                                viewModel.changePassword(current, next) { ok ->
                                    if (ok) showChangePassword = false
                                    onDone(ok)
                                }
                            },
                            onCancel = {
                                if (currentUser?.mustChangePassword == true) viewModel.requestLogout() else showChangePassword = false
                            },
                            modifier = Modifier.padding(innerPadding)
                        )

                        else -> if (useV2 && currentUser != null) {
                            val staffNow by viewModel.staffUsers.collectAsStateWithLifecycle()
                            val staffBusy by viewModel.staffLoading.collectAsStateWithLifecycle()
                            val profilesNow by viewModel.profiles.collectAsStateWithLifecycle()
                            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
                            androidx.compose.runtime.CompositionLocalProvider(
                                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density, baseDensity.fontScale * fontScale.value)
                            ) {
                            com.example.ui.v2.V2Theme(theme = v2Spec) {
                                com.example.ui.v2.V2Shell(
                                    data = com.example.ui.v2.V2Data(
                                        user = currentUser!!,
                                        committees = committees,
                                        tasks = tasks,
                                        exams = exams,
                                        notifications = notifications,
                                        staff = staffNow,
                                        staffLoading = staffBusy,
                                        candidates = viewModel.ceremonyCandidates.collectAsStateWithLifecycle().value,
                                        courses = courses,
                                        selectedCourseId = selectedCourseId ?: defaultCourse?.id,
                                        isOnline = isNetworkAvailable && lastSyncOk,
                                        today = com.example.ui.components.Dates.today(),
                                        themeKey = v2Theme.value,
                                        fontScale = fontScale.value,
                                        profiles = profilesNow,
                                        allCommittees = allCommittees,
                                        health = viewModel.health.collectAsStateWithLifecycle().value,
                                        lastContactAt = viewModel.lastContactAt.collectAsStateWithLifecycle().value,
                                        loading = !viewModel.firstSyncOver.collectAsStateWithLifecycle().value,
                                        unsent = unsentCount
                                    ),
                                    actions = com.example.ui.v2.V2Actions(
                                        oneTap = { c, step ->
                                            when (step.kind) {
                                                com.example.domain.StepKind.RECEIVE -> viewModel.recordAssistantReception(c.id, currentUser?.phone.orEmpty(), false)
                                                com.example.domain.StepKind.EXAM_READY -> viewModel.approveExamReadiness(c.id, false)
                                                else -> step.stageKey?.let { viewModel.toggleStage(c.id, it, false) }
                                            }
                                        },
                                        toggleTask = { viewModel.toggleTask(it) },
                                        openExam = { exam -> viewModel.openExamFile(exam) { openPdf(it) } },
                                        readNotification = { n -> viewModel.markNotificationRead(n.id) },
                                        readAll = { viewModel.markAllNotificationsRead() },
                                        sync = { done -> viewModel.syncNow(done) },
                                        changePassword = { showChangePassword = true },
                                        logout = { viewModel.requestLogout() },
                                        leaveV2 = { },
                                        openClassic = { },
                                        saveStaff = { c, ids -> viewModel.saveAssignments(mapOf(c.id to ids), emptyMap(), "تم تحديث شيوخ اللجنة ✓") },
                                        loadCandidates = { viewModel.loadCeremonyCandidates() },
                                        loadStaff = { viewModel.loadStaff() },
                                        approve = { u, role, committeeIds ->
                                            viewModel.saveStaffUser(
                                                mapOf(
                                                    "id" to u.id, "name" to u.name, "phone" to u.phone, "email" to u.email.ifBlank { null }, "expectedUpdatedAt" to u.updatedAt,
                                                    "status" to "approved", "role" to role
                                                ) + (if (committeeIds == null) mapOf("allCommitteesAllowed" to true) else mapOf("assignedCommitteeIds" to committeeIds)),
                                                "تم اعتماد حساب ${u.name} ✓"
                                            ) { }
                                        },
                                        reject = { u ->
                                            viewModel.saveStaffUser(
                                                mapOf("id" to u.id, "name" to u.name, "phone" to u.phone, "email" to u.email.ifBlank { null }, "expectedUpdatedAt" to u.updatedAt, "status" to "rejected"),
                                                "تم تسجيل الاعتذار عن طلب ${u.name}"
                                            ) { }
                                        },
                                        sendNotice = { t, b, done -> viewModel.sendNotification(t, b, "info", null, done) },
                                        sendNoticeTo = { t, b, audience, urgent, done -> viewModel.sendNotificationTo(t, b, audience, done, if (urgent) "urgent" else "info") },
                                        setStage = { c, key, done -> viewModel.toggleStage(c.id, key, !done) },
                                        selectCourse = { viewModel.setSelectedCourseId(it) },
                                        v2Theme = { key ->
                                            v2Theme.value = key
                                            uiPrefs.edit().putString("v2_theme", key).apply()
                                        },
                                        v2FontScale = { f ->
                                            fontScale.value = f
                                            uiPrefs.edit().putFloat("font_scale", f).apply()
                                        },
                                        saveUser = { body, msg, done -> viewModel.saveStaffUser(body, msg, done) },
                                        deleteUser = { u -> viewModel.deleteStaffUser(u) },
                                        saveProfile = { p, done -> viewModel.saveProfile(p, done) },
                                        deleteProfile = { p -> viewModel.deleteProfile(p) },
                                        approveWithAccess = { u, access ->
                                            viewModel.saveStaffUser(
                                                mapOf(
                                                    "id" to u.id, "name" to u.name, "phone" to u.phone,
                                                    "email" to u.email.ifBlank { null }, "expectedUpdatedAt" to u.updatedAt,
                                                    "status" to "approved"
                                                ) + access,
                                                "تم اعتماد حساب ${u.name} ✓"
                                            ) { }
                                        },
                                        saveExam = { exam, pdf -> viewModel.saveExamWithFile(exam, pdf) },
                                        saveCommittee = { c -> viewModel.saveCommittee(c) },
                                        saveCourse = { course -> viewModel.saveCourse(course) }
                                    ),
                                    selectedCommitteeId = selectedCommitteeId,
                                    onOpenCommittee = { viewModel.openCommitteeDetail(it) },
                                    onCloseCommittee = { viewModel.closeCommitteeDetail() },
                                    legacyForm = { c, tab, close -> committeeModal(c, tab, close) },
                                    databasePage = {
                                        DatabaseInspectorScreen(
                                            databaseStatus = databaseStatus,
                                            isSyncing = isSyncing,
                                            isNetworkAvailable = isNetworkAvailable,
                                            onRefresh = { viewModel.syncNow() },
                                            onLoadStatus = { viewModel.refreshDatabaseStatus() },
                                            onRetryFailed = { viewModel.retryFailedWrites() },
                                            onDiscardFailed = { viewModel.discardFailedWrites() },
                                            onRetryRefused = { viewModel.retryRefusedWrite(it) },
                                            onDiscardRefused = { viewModel.discardRefusedWrite(it) }
                                        )
                                    }
                                    // No innerPadding: V2 draws its own colours behind the status and navigation bars.
                                )
                            }
                            }
                        } else if (useSimple && currentUser != null) {
                            com.example.ui.simple.SimpleShell(
                                user = currentUser!!,
                                committees = committees,
                                tasks = tasks,
                                notifications = notifications,
                                selectedCommitteeId = selectedCommitteeId,
                                candidates = viewModel.ceremonyCandidates.collectAsStateWithLifecycle().value,
                                isOnline = isNetworkAvailable && lastSyncOk,
                                themeMode = themeMode.value,
                                onThemeMode = { chosen ->
                                    themeMode.value = chosen
                                    uiPrefs.edit().putString("theme_mode", chosen.key).apply()
                                    com.example.ui.theme.ThemeState.dark = com.example.ui.theme.ThemeMode.isDark(chosen, phoneIsDark())
                                },
                                onOpenCommittee = { viewModel.openCommitteeDetail(it) },
                                onCloseCommittee = { viewModel.closeCommitteeDetail() },
                                onToggleTask = { viewModel.toggleTask(it) },
                                onOneTap = { c, step ->
                                    when (step.kind) {
                                        com.example.domain.StepKind.RECEIVE -> viewModel.recordAssistantReception(c.id, currentUser?.phone.orEmpty(), false)
                                        com.example.domain.StepKind.EXAM_READY -> viewModel.approveExamReadiness(c.id, false)
                                        else -> step.stageKey?.let { viewModel.toggleStage(c.id, it, false) }
                                    }
                                },
                                onSaveStaff = { c, ids -> viewModel.saveAssignments(mapOf(c.id to ids), emptyMap(), "تم تحديث شيوخ اللجنة ✓") },
                                onLoadCandidates = { viewModel.loadCeremonyCandidates() },
                                onOpenNotification = { n ->
                                    viewModel.markNotificationRead(n.id)
                                    n.committeeId?.let { viewModel.openCommitteeDetail(it) }
                                },
                                onMarkAllRead = { viewModel.markAllNotificationsRead() },
                                onSync = { viewModel.syncNow() },
                                onChangePassword = { showChangePassword = true },
                                onLogout = { viewModel.requestLogout() },
                                onFullView = {
                                    shellPref.value = com.example.domain.ShellPref.FULL
                                    uiPrefs.edit().putString("shell_pref", com.example.domain.ShellPref.FULL.key).apply()
                                },
                                legacyForm = { c, tab, close -> committeeModal(c, tab, close) },
                                exams = exams,
                                onOpenExam = { exam -> viewModel.openExamFile(exam) { openPdf(it) } },
                                modifier = Modifier.padding(innerPadding)
                            )
                        } else Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (isWide) {
                                BukhariNavigationRail(
                                    currentUser = currentUser,
                                    currentScreen = currentScreen,
                                    onScreenSelected = onScreenSelected
                                )
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            AnimatedContent(
                                targetState = currentScreen,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "ScreenTransition"
                            ) { screen ->
                                when (screen) {
                                    AppNavScreen.HOME -> HomeScreen(
                                        currentUser = currentUser,
                                        activeCourse = courses.find { it.id == selectedCourseId } ?: defaultCourse,
                                        committees = committees,
                                        tasks = tasks,
                                        onNavigate = { viewModel.navigateTo(it) },
                                        onOpenCommitteeDetail = { viewModel.openCommitteeDetail(it) },
                                        onToggleTask = { viewModel.toggleTask(it) },
                                        myCeremonies = {
                                            com.example.ui.screens.ceremonies.MyCeremoniesSection(committees, tasks, currentUser?.id) { viewModel.openCommitteeDetail(it) }
                                        },
                                        onNavigateCommittees = { stage ->
                                            viewModel.setSelectedStageFilter(stage)
                                            viewModel.navigateTo(AppNavScreen.COMMITTEES)
                                        },
                                        onOpenAddCommittee = {
                                            openAddCommittee = true
                                            viewModel.navigateTo(AppNavScreen.COMMITTEES)
                                        }
                                    )
                                    AppNavScreen.COURSE_TRACKER -> SummerCourseTrackerScreen(
                                        courses = courses,
                                        selectedCourseId = selectedCourseId,
                                        committees = committees,
                                        sheetRows = sheetRows,
                                        onSelectCourse = { viewModel.setSelectedCourseId(it) },
                                        onSaveRow = { row, done -> viewModel.saveSheetRow(row, done) },
                                        onDeleteRow = { viewModel.deleteSheetRow(it) },
                                        onImportRows = { rows, courseId, replace, done -> viewModel.importSheetRows(rows, courseId, replace, done) },
                                        onExtractFromImage = { uri, done -> viewModel.extractTableFromImage(uri, done) },
                                        onAddCourse = { course, done -> viewModel.saveCourse(course, done) },
                                        onCreateCommitteeFromRow = { viewModel.createCommitteeFromRow(it) },
                                        onSaveCommittee = { viewModel.saveCommittee(it) },
                                        onExport = { showExport = true },
                                        onToggleStage = { commId, stageKey, curr -> viewModel.toggleStage(commId, stageKey, curr) },
                                        onOpenCommitteeDetail = { viewModel.openCommitteeDetail(it) }
                                    )
                                    AppNavScreen.COMMITTEES -> CommitteesScreen(
                                        currentUser = currentUser,
                                        committees = filteredCommittees,
                                        // The current course before search/filters: counts and the «في انتظار الامتحان» sheets.
                                        allCommittees = committees,
                                        activeCourses = courses,
                                        selectedStageFilter = selectedStageFilter,
                                        searchQuery = searchQuery,
                                        onSearchChange = { viewModel.setSearchQuery(it) },
                                        onStageFilterChange = { viewModel.setSelectedStageFilter(it) },
                                        onOpenCommitteeDetail = { viewModel.openCommitteeDetail(it) },
                                        onEditCommittee = { viewModel.openCommitteeDetail(it, edit = true) },
                                        onSaveCommittee = { viewModel.saveCommittee(it) },
                                        onDeleteCommittee = { viewModel.deleteCommittee(it) },
                                        selectedCourseId = selectedCourseId,
                                        onCourseFilterChange = { viewModel.setSelectedCourseId(it) },
                                        filters = committeeFilters,
                                        onFiltersChange = { viewModel.setCommitteeFilters(it) },
                                        onReceive = { id, cancel -> viewModel.recordAssistantReception(id, "", cancel) },
                                        onApproveReadiness = { id, revoke -> viewModel.approveExamReadiness(id, revoke) },
                                        openAddRequested = openAddCommittee,
                                        onCreateCourse = if (com.example.data.remote.Permissions.can("courses.write")) ({ c -> viewModel.saveCourse(c) }) else null,
                                        onAddRequestConsumed = { openAddCommittee = false }
                                    )
                                    AppNavScreen.EXAMS -> ExamsScreen(
                                        currentUser = currentUser,
                                        exams = exams,
                                        onSaveExam = { exam, pdf -> viewModel.saveExamWithFile(exam, pdf) },
                                        onDeleteExam = { viewModel.deleteExam(it) },
                                        onOpenFile = { exam -> viewModel.openExamFile(exam) { openPdf(it) } },
                                        books = books,
                                        onUploadFile = { id, uri -> viewModel.uploadExamFile(id, uri) },
                                        onAddBook = { viewModel.addBook(it) },
                                        onDeleteBook = { viewModel.deleteBook(it) }
                                    )
                                    AppNavScreen.SCHEDULE -> ScheduleScreen(
                                        currentUser = currentUser,
                                        tasks = tasks,
                                        committees = committees,
                                        assignableUsers = assignableUsers,
                                        onLoadAssignableUsers = { viewModel.loadAssignableUsers() },
                                        onToggleTask = { viewModel.toggleTask(it) },
                                        onSaveTask = { viewModel.saveTask(it) },
                                        onDeleteTask = { viewModel.deleteTask(it) },
                                        onScheduleCeremony = { c, d -> viewModel.updateCeremony(c.id, d) },
                                        onOpenCommittee = { viewModel.openCommitteeDetail(it) }
                                    )
                                    AppNavScreen.ASSISTANTS -> com.example.ui.screens.assistants.UsersManagementScreen(
                                        currentUser = currentUser,
                                        users = staffUsers,
                                        profiles = profiles,
                                        committees = allCommittees,
                                        exams = exams,
                                        isLoading = staffLoading,
                                        onReload = { viewModel.loadStaff() },
                                        onSaveUser = { _, body, msg, done -> viewModel.saveStaffUser(body, msg, done) },
                                        onDeleteUser = { viewModel.deleteStaffUser(it) },
                                        onResetPassword = { u, pw, done -> viewModel.resetStaffPassword(u, pw, done) },
                                        onSaveProfile = { p, done -> viewModel.saveProfile(p, done) },
                                        onDeleteProfile = { viewModel.deleteProfile(it) },
                                        onOpenCommittee = { viewModel.openCommitteeDetail(it) },
                                        onSaveAssignments = { members, ceremonies -> viewModel.saveAssignments(members, ceremonies, "تم حفظ اللجان والحفلات ✓") }
                                    )
                                    AppNavScreen.DATABASE_INSPECTOR -> DatabaseInspectorScreen(
                                        databaseStatus = databaseStatus,
                                        isSyncing = isSyncing,
                                        isNetworkAvailable = isNetworkAvailable,
                                        onRefresh = { viewModel.syncNow() },
                                        onLoadStatus = { viewModel.refreshDatabaseStatus() },
                                        onRetryFailed = { viewModel.retryFailedWrites() },
                                        onDiscardFailed = { viewModel.discardFailedWrites() },
                                        onRetryRefused = { viewModel.retryRefusedWrite(it) },
                                        onDiscardRefused = { viewModel.discardRefusedWrite(it) }
                                    )
                                    AppNavScreen.STATISTICS -> StatisticsScreen(committees = committees)
                                    AppNavScreen.COURSES -> com.example.ui.screens.courses.CoursesScreen(
                                        courses = courses,
                                        committees = allCommittees,
                                        onSaveCourse = { c, done -> viewModel.saveCourse(c, done) },
                                        onDeleteCourse = { viewModel.deleteCourse(it) },
                                        onSetDefaultCourse = { viewModel.setDefaultCourse(it) },
                                        onShowCourseCommittees = {
                                            viewModel.setSelectedCourseId(it)
                                            viewModel.navigateTo(AppNavScreen.COMMITTEES)
                                        }
                                    )
                                    AppNavScreen.CEREMONIES -> com.example.ui.screens.ceremonies.CeremoniesScreen(
                                        committees = committees,
                                        tasks = tasks,
                                        onScheduleCeremony = { c, d -> viewModel.updateCeremony(c.id, d) },
                                        onToggleCeremonyDone = { viewModel.toggleCeremonyDone(it) },
                                        onOpenCommittee = { viewModel.openCommitteeDetail(it) },
                                        onEditCommittee = { viewModel.openCommitteeDetail(it, edit = true) },
                                        onNavigateDailyAlerts = { viewModel.navigateTo(AppNavScreen.DAILY_ALERTS) },
                                        onNavigateCalendar = { viewModel.navigateTo(AppNavScreen.SCHEDULE) },
                                        currentUserId = currentUser?.id,
                                        ceremonyCandidates = viewModel.ceremonyCandidates.collectAsStateWithLifecycle().value,
                                        onLoadCandidates = { viewModel.loadCeremonyCandidates() }
                                    )
                                    AppNavScreen.DAILY_ALERTS -> com.example.ui.screens.alerts.DailyAlertsScreen(
                                        currentUser = currentUser,
                                        tasks = tasks,
                                        committees = committees,
                                        assignableUsers = assignableUsers,
                                        onLoadAssignableUsers = { viewModel.loadAssignableUsers() },
                                        onToggleTask = { viewModel.toggleTask(it) },
                                        onSaveTask = { viewModel.saveTask(it) },
                                        onDeleteTask = { viewModel.deleteTask(it) },
                                        onScheduleCeremony = { c, d -> viewModel.updateCeremony(c.id, d) },
                                        onNavigateCalendar = { viewModel.navigateTo(AppNavScreen.SCHEDULE) },
                                        onNavigateCeremonies = { viewModel.navigateTo(AppNavScreen.CEREMONIES) },
                                        onOpenCommittee = { viewModel.openCommitteeDetail(it) }
                                    )
                                    AppNavScreen.AUDIT -> com.example.ui.screens.audit.AuditLogScreen(
                                        logs = auditLogs,
                                        isLoading = auditLoading,
                                        hasMore = auditHasMore,
                                        onLoad = { entity, reset -> viewModel.loadAuditLogs(entity, reset) }
                                    )
                                    AppNavScreen.NOTIFICATIONS -> com.example.ui.screens.notifications.NotificationsScreen(
                                        notifications = notifications,
                                        committees = committees,
                                        onMarkRead = { viewModel.markNotificationRead(it) },
                                        onMarkAllRead = { viewModel.markAllNotificationsRead() },
                                        onOpenCommittee = { viewModel.openCommitteeDetail(it) },
                                        onSend = { t, d, type, cId, audience, done -> viewModel.sendNotificationTo(t, d, audience, done, type, cId) },
                                        staff = staffUsers,
                                        onLoadStaff = { viewModel.loadStaff() }
                                    )
                                    AppNavScreen.MENU -> com.example.ui.screens.menu.MenuScreen(
                                        currentUser = currentUser,
                                        committees = committees,
                                        exams = exams,
                                        courses = courses,
                                        tasks = tasks,
                                        // Join requests are announced to admins and super admins only.
                                        pendingRequests = if (currentUser?.role?.roleKey in setOf("super_admin", "admin")) staffUsers.count { it.status == "pending" } else 0,
                                        unreadNotifications = notifications.count { !it.read },
                                        onNavigate = { viewModel.navigateTo(it) },
                                        onAddCommittee = {
                                            openAddCommittee = true
                                            viewModel.navigateTo(AppNavScreen.COMMITTEES)
                                        },
                                        onExport = { showExport = true },
                                        onChangePassword = { showChangePassword = true },
                                        onTryV2 = {
                                            shellPref.value = com.example.domain.ShellPref.V2
                                            uiPrefs.edit().putString("shell_pref", com.example.domain.ShellPref.V2.key).apply()
                                            viewModel.closeCommitteeDetail()
                                        },
                                        onLogout = { viewModel.requestLogout() },
                                        themeMode = themeMode.value,
                                        onThemeMode = { chosen ->
                                            themeMode.value = chosen
                                            uiPrefs.edit().putString("theme_mode", chosen.key).apply()
                                            com.example.ui.theme.ThemeState.dark = com.example.ui.theme.ThemeMode.isDark(chosen, phoneIsDark())
                                        }
                                    )
                                }
                            }

                            selectedCommitteeId?.let { commId ->
                                committees.find { it.id == commId }?.let { selectedCommittee ->
                                    committeeModal(selectedCommittee, if (detailOpensOnEdit) COMMITTEE_DATA_TAB else 0) { viewModel.closeCommitteeDetail() }
                                }
                            }
                            }
                        }
                    }
                }
                com.example.ui.components.UpdatedBanner(visible = justUpdated.value, onDismiss = { justUpdated.value = false })
                // A newer version is waiting and not installed: say so on screen (it used to happen silently).
                val updateReport by com.example.update.AppUpdater.report.collectAsStateWithLifecycle()
                var updateBannerDismissed by remember { androidx.compose.runtime.mutableStateOf(false) }
                val pending = updateReport?.takeIf { com.example.update.UpdateText.actionable(it.status) }
                com.example.ui.components.UpdatedBanner(
                    visible = pending != null && !updateBannerDismissed && !justUpdated.value,
                    onDismiss = { updateBannerDismissed = true },
                    title = "في تحديث جديد للتطبيق",
                    message = pending?.let { com.example.update.UpdateText.title(it) }.orEmpty(),
                    autoDismissMs = 15_000,
                    onClick = {
                        updateBannerDismissed = true
                        when (pending?.status) {
                            com.example.update.UpdateStatus.READY -> lifecycleScope.launch { com.example.update.AppUpdater.updateNow(applicationContext) }
                            com.example.update.UpdateStatus.NEEDS_PERMISSION -> startActivity(com.example.update.AppUpdater.permissionSettingsIntent(this@MainActivity))
                            com.example.update.UpdateStatus.WRONG_SIGNATURE -> runCatching {
                                startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(pending?.apkUrl.orEmpty())))
                            }
                            else -> Unit
                        }
                    }
                )
            }
        }
    }
}
