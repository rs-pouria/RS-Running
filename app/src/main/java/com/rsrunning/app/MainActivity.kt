package com.rsrunning.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.rsrunning.app.data.SplitEntity
import com.rsrunning.app.domain.TrackingStatus
import com.rsrunning.app.ui.components.FloatingGlassNavBar
import com.rsrunning.app.ui.components.NavTab
import com.rsrunning.app.ui.screens.ActivityDetailScreen
import com.rsrunning.app.ui.screens.ActivityFeedScreen
import com.rsrunning.app.ui.screens.CoachScreen
import com.rsrunning.app.ui.screens.HomeScreen
import com.rsrunning.app.ui.screens.LiveTrackScreen
import com.rsrunning.app.ui.screens.OnboardingScreen
import com.rsrunning.app.ui.screens.PedometerScreen
import com.rsrunning.app.ui.screens.ProfileScreen
import com.rsrunning.app.ui.theme.AtmosphericBackdrop
import com.rsrunning.app.ui.theme.LocalHazeState
import com.rsrunning.app.ui.theme.RsRunningTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val openTrackTrigger = mutableStateOf(false)
    private val openStepsTrigger = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
        handleLaunchAction(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            val stats by viewModel.dashboardStats.collectAsState()
            val trainingLoad by viewModel.trainingLoad.collectAsState()
            val activities by viewModel.activities.collectAsState()
            val gear by viewModel.gear.collectAsState()
            val prs by viewModel.personalRecords.collectAsState()
            val achievements by viewModel.achievements.collectAsState()
            val notifications by viewModel.notifications.collectAsState()
            val unread by viewModel.unreadNotifications.collectAsState()
            val liveState by viewModel.liveState.collectAsState()
            val pedometer by viewModel.pedometerState.collectAsState()
            val recentDailySteps by viewModel.recentDailySteps.collectAsState()
            val unfinishedWorkout by viewModel.unfinishedWorkout.collectAsState()

            var currentTab by remember { mutableStateOf(NavTab.HOME) }
            var selectedActivityId by remember { mutableStateOf<Long?>(null) }
            var showPedometer by remember { mutableStateOf(false) }
            var hasAutoBackupFolder by remember { mutableStateOf(viewModel.prefs.autoBackupFolderUri.isNotBlank()) }
            val hazeState = remember { HazeState() }

            val hasActivityPermission = {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.ACTIVITY_RECOGNITION
                    ) == PackageManager.PERMISSION_GRANTED
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                if (viewModel.prefs.current.onboardingDone &&
                    viewModel.prefs.current.pedometerEnabled &&
                    hasActivityPermission()
                ) {
                    viewModel.startPedometer()
                }
            }

            val backupExportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    viewModel.exportBackupToUri(uri) { ok ->
                        Toast.makeText(
                            this@MainActivity,
                            if (ok) (if (settings.isFa) "پشتیبان کامل ذخیره شد!" else "Full backup saved!")
                            else (if (settings.isFa) "خطا در ذخیره پشتیبان." else "Backup failed."),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            val backupImportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    viewModel.restoreBackupFromUri(uri) { summary ->
                        val msg = if (summary != null) {
                            if (settings.isFa) "بازیابی موفق: ${summary.activitiesCount} تمرین، ${summary.dailyStepsCount} روز قدم."
                            else "Restored ${summary.activitiesCount} workouts, ${summary.dailyStepsCount} step days."
                        } else {
                            if (settings.isFa) "فایل پشتیبان معتبر نیست." else "Invalid backup file."
                        }
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }

            val autoBackupTreeLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree()
            ) { uri ->
                if (uri != null) {
                    viewModel.setAutoBackupFolder(uri)
                    hasAutoBackupFolder = true
                    Toast.makeText(
                        this@MainActivity,
                        if (settings.isFa) "بکاپ هفتگی لوکال فعال شد!" else "Weekly local backup enabled!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            val gpxPickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    viewModel.importGpxUri(uri) { importedId ->
                        if (importedId != null) {
                            Toast.makeText(
                                this@MainActivity,
                                if (settings.isFa) "فایل GPX با موفقیت وارد شد!" else "GPX imported successfully!",
                                Toast.LENGTH_SHORT
                            ).show()
                            selectedActivityId = importedId
                        } else {
                            Toast.makeText(
                                this@MainActivity,
                                if (settings.isFa) "فایل GPX معتبر نیست." else "Invalid GPX file.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }

            val requestRuntimePermissions = {
                val perms = buildList {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        add(Manifest.permission.ACTIVITY_RECOGNITION)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                permissionLauncher.launch(perms.toTypedArray())
            }

            LaunchedEffect(settings.onboardingDone, settings.pedometerEnabled) {
                if (settings.onboardingDone && settings.pedometerEnabled && hasActivityPermission()) {
                    viewModel.startPedometer()
                }
            }

            LaunchedEffect(openTrackTrigger.value) {
                if (openTrackTrigger.value) {
                    currentTab = NavTab.TRACK
                    selectedActivityId = null
                    showPedometer = false
                    openTrackTrigger.value = false
                }
            }

            LaunchedEffect(openStepsTrigger.value) {
                if (openStepsTrigger.value) {
                    selectedActivityId = null
                    showPedometer = true
                    openStepsTrigger.value = false
                }
            }

            RsRunningTheme(
                glassTheme = settings.glassTheme,
                perfMode = settings.perfMode,
                isRtl = settings.isFa
            ) {
                CompositionLocalProvider(LocalHazeState provides hazeState) {
                    AtmosphericBackdrop {
                        if (!settings.onboardingDone) {
                            OnboardingScreen(
                                initial = settings,
                                onLanguagePick = { lang -> viewModel.updateSettings { it.copy(language = lang) } },
                                onComplete = { name, weight, height, goal, lang ->
                                    viewModel.updateSettings {
                                        it.copy(
                                            userName = name,
                                            weightKg = weight,
                                            heightCm = height,
                                            weeklyGoalKm = goal,
                                            language = lang,
                                            onboardingDone = true
                                        )
                                    }
                                    requestRuntimePermissions()
                                }
                            )
                        } else if (showPedometer) {
                            PedometerScreen(
                                settings = settings,
                                pedometer = pedometer,
                                recentDays = recentDailySteps,
                                onBack = { showPedometer = false },
                                onTogglePause = viewModel::togglePedometerPause,
                                onResetToday = viewModel::resetTodaySteps,
                                onUpdateSettings = viewModel::updateSettings,
                                onStartService = {
                                    if (!hasActivityPermission()) requestRuntimePermissions()
                                    else viewModel.startPedometer()
                                }
                            )
                        } else {
                            val detailActivity = selectedActivityId?.let { id ->
                                activities.firstOrNull { it.id == id }
                            }
                            if (detailActivity != null) {
                                var splits by remember(detailActivity.id) { mutableStateOf<List<SplitEntity>>(emptyList()) }
                                LaunchedEffect(detailActivity.id) {
                                    splits = viewModel.loadSplits(detailActivity.id)
                                }
                                ActivityDetailScreen(
                                    activity = detailActivity,
                                    splits = splits,
                                    settings = settings,
                                    onBack = { selectedActivityId = null },
                                    onShareCard = { viewModel.shareSummaryCard(detailActivity) },
                                    onExportGpx = { viewModel.exportGpx(detailActivity) },
                                    onUpdateMeta = { title, notes -> viewModel.updateActivityMeta(detailActivity, title, notes) },
                                    onDelete = {
                                        viewModel.deleteActivity(detailActivity.id)
                                        selectedActivityId = null
                                    }
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    // Attach real Haze backdrop capture source to content beneath floating dock!
                                    Box(modifier = Modifier.fillMaxSize().haze(state = hazeState)) {
                                        when (currentTab) {
                                            NavTab.HOME -> HomeScreen(
                                                settings = settings,
                                                stats = stats,
                                                activities = activities,
                                                notifications = notifications,
                                                unreadCount = unread,
                                                onStartQuickTrack = {
                                                    requestRuntimePermissions()
                                                    currentTab = NavTab.TRACK
                                                },
                                                onSaveManualWorkout = { title, type, distKm, mins, notes ->
                                                    viewModel.saveManualWorkout(title, type, distKm, mins, notes) { id ->
                                                        selectedActivityId = id
                                                    }
                                                },
                                                onOpenActivityFeed = { currentTab = NavTab.ACTIVITY },
                                                onOpenActivityDetail = { selectedActivityId = it },
                                                onOpenProfile = { currentTab = NavTab.PROFILE },
                                                onOpenPedometer = {
                                                    if (!hasActivityPermission()) requestRuntimePermissions()
                                                    showPedometer = true
                                                },
                                                onMarkNotificationsRead = viewModel::markAllNotificationsRead,
                                                unfinishedWorkout = if (liveState.status == TrackingStatus.IDLE) unfinishedWorkout else null,
                                                onResumeUnfinished = { act ->
                                                    requestRuntimePermissions()
                                                    viewModel.resumeUnfinishedWorkout(act)
                                                    currentTab = NavTab.TRACK
                                                },
                                                onSaveUnfinished = { act ->
                                                    viewModel.saveUnfinishedWorkout(act) { savedId ->
                                                        selectedActivityId = savedId
                                                    }
                                                },
                                                onDiscardUnfinished = viewModel::discardUnfinishedWorkout
                                            )
                                            NavTab.ACTIVITY -> ActivityFeedScreen(
                                                settings = settings,
                                                activities = activities,
                                                onBack = { currentTab = NavTab.HOME },
                                                onOpenDetail = { selectedActivityId = it },
                                                onToggleLike = viewModel::toggleLike,
                                                onShareCard = viewModel::shareSummaryCard,
                                                onExportGpx = viewModel::exportGpx,
                                                onDelete = viewModel::deleteActivity,
                                                onImportGpx = { gpxPickerLauncher.launch(arrayOf("*/*")) },
                                                onExportBackup = {
                                                    backupExportLauncher.launch("RS-Running-Backup-${System.currentTimeMillis() / 1000}.json")
                                                }
                                            )
                                            NavTab.TRACK -> LiveTrackScreen(
                                                settings = settings,
                                                state = liveState,
                                                gear = gear,
                                                onStart = viewModel::startWorkout,
                                                onPause = viewModel::pauseWorkout,
                                                onResume = viewModel::resumeWorkout,
                                                onLap = viewModel::triggerLap,
                                                onSelectType = viewModel::selectActivityType,
                                                onChangeMapStyle = { ms -> viewModel.updateSettings { it.copy(mapStyle = ms) } },
                                                onSave = { title, notes, shoeId, effort ->
                                                    viewModel.finishAndSaveWorkout(title, notes, shoeId, effort) { id ->
                                                        selectedActivityId = id
                                                        currentTab = NavTab.ACTIVITY
                                                    }
                                                },
                                                onDiscard = viewModel::discardWorkout,
                                                onRequestPermissions = requestRuntimePermissions
                                            )
                                            NavTab.COACH -> CoachScreen(
                                                settings = settings,
                                                report = trainingLoad,
                                                onStartPreset = { preset ->
                                                    requestRuntimePermissions()
                                                    viewModel.startIntervalWorkout(preset)
                                                    currentTab = NavTab.TRACK
                                                },
                                                onStartFreeRun = {
                                                    requestRuntimePermissions()
                                                    currentTab = NavTab.TRACK
                                                }
                                            )
                                            NavTab.PROFILE -> ProfileScreen(
                                                settings = settings,
                                                stats = stats,
                                                prs = prs,
                                                achievements = achievements,
                                                gear = gear,
                                                onUpdateSettings = viewModel::updateSettings,
                                                onAddGear = viewModel::addGear,
                                                onDeleteGear = viewModel::deleteGear,
                                                onExportJson = {
                                                    backupExportLauncher.launch("RS-Running-Backup-${System.currentTimeMillis() / 1000}.json")
                                                },
                                                onResetAllData = viewModel::resetAllData,
                                                onOpenPedometer = {
                                                    if (!hasActivityPermission()) requestRuntimePermissions()
                                                    showPedometer = true
                                                },
                                                onImportJson = {
                                                    backupImportLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                                },
                                                onPickAutoBackupFolder = {
                                                    autoBackupTreeLauncher.launch(null)
                                                },
                                                hasAutoBackupFolder = hasAutoBackupFolder
                                            )
                                        }
                                    }

                                    // Official Haze-blurred Liquid Glass Floating Dock
                                    FloatingGlassNavBar(
                                        currentTab = currentTab,
                                        isFa = settings.isFa,
                                        isTrackingLive = liveState.status != TrackingStatus.IDLE,
                                        onSelect = { currentTab = it },
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun handleLaunchAction(intent: Intent?) {
        when (intent?.action) {
            "com.rsrunning.app.ACTION_OPEN_TRACK" -> openTrackTrigger.value = true
            "com.rsrunning.app.ACTION_OPEN_STEPS" -> openStepsTrigger.value = true
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchAction(intent)
    }
}
