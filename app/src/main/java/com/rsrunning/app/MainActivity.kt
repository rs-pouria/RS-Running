package com.rsrunning.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rsrunning.app.data.SplitEntity
import com.rsrunning.app.domain.TrackingStatus
import com.rsrunning.app.ui.components.FloatingGlassNavBar
import com.rsrunning.app.ui.components.NavTab
import com.rsrunning.app.ui.screens.ActivityDetailScreen
import com.rsrunning.app.ui.screens.ActivityFeedScreen
import com.rsrunning.app.ui.screens.HomeScreen
import com.rsrunning.app.ui.screens.LiveTrackScreen
import com.rsrunning.app.ui.screens.OnboardingScreen
import com.rsrunning.app.ui.screens.ProfileScreen
import com.rsrunning.app.ui.theme.AtmosphericBackdrop
import com.rsrunning.app.ui.theme.RsRunningTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val openTrackTrigger = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.action == "com.rsrunning.app.ACTION_OPEN_TRACK") {
            openTrackTrigger.value = true
        }

        setContent {
            val settings by viewModel.settings.collectAsState()
            val stats by viewModel.dashboardStats.collectAsState()
            val activities by viewModel.activities.collectAsState()
            val gear by viewModel.gear.collectAsState()
            val prs by viewModel.personalRecords.collectAsState()
            val achievements by viewModel.achievements.collectAsState()
            val notifications by viewModel.notifications.collectAsState()
            val unread by viewModel.unreadNotifications.collectAsState()
            val liveState by viewModel.liveState.collectAsState()

            var currentTab by remember { mutableStateOf(NavTab.HOME) }
            var selectedActivityId by remember { mutableStateOf<Long?>(null) }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { /* Status automatically refreshes in LiveTrackScreen */ }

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

            LaunchedEffect(openTrackTrigger.value) {
                if (openTrackTrigger.value) {
                    currentTab = NavTab.TRACK
                    selectedActivityId = null
                    openTrackTrigger.value = false
                }
            }

            RsRunningTheme(
                glassTheme = settings.glassTheme,
                perfMode = settings.perfMode,
                isRtl = settings.isFa
            ) {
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
                                        onMarkNotificationsRead = viewModel::markAllNotificationsRead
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
                                        onExportBackup = viewModel::exportAllJson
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
                                    NavTab.PROFILE -> ProfileScreen(
                                        settings = settings,
                                        stats = stats,
                                        prs = prs,
                                        achievements = achievements,
                                        gear = gear,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onAddGear = viewModel::addGear,
                                        onDeleteGear = viewModel::deleteGear,
                                        onExportJson = viewModel::exportAllJson,
                                        onResetAllData = viewModel::resetAllData
                                    )
                                }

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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == "com.rsrunning.app.ACTION_OPEN_TRACK") {
            openTrackTrigger.value = true
        }
    }
}
