package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FirestoreRepository
import com.example.data.NotificationHelper
import com.example.data.PrayerTimeCalculator
import com.example.data.ThemePreferences
import com.example.data.UserProfile
import com.example.data.attemptAutoSignIn
import com.example.data.configureAppCheck
import com.example.data.signOutGoogle
import com.example.ui.DataUiState
import com.example.ui.JagaHarianViewModel
import com.example.ui.components.AuroraBackground
import com.example.ui.components.GlassToastBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PrayerScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.ShiftScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.WorkoutScreen
import com.example.ui.theme.JagaHarianTheme
import com.example.ui.theme.LocalGlassPalette
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private data class NavTab(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTab("hari", "Beranda", Icons.Rounded.Home, Icons.Outlined.Home),
    NavTab("tugas", "Tugas", Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle),
    NavTab("shift", "Shift", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavTab("sholat", "Sholat", Icons.Rounded.Mosque, Icons.Outlined.Mosque),
    NavTab("workout", "Workout", Icons.Rounded.FitnessCenter, Icons.Outlined.FitnessCenter),
    NavTab("progres", "Progres", Icons.Rounded.BarChart, Icons.Outlined.BarChart)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        NotificationHelper.ensureChannel(this)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val themePrefs = remember { ThemePreferences(context.applicationContext) }
            val savedDark by themePrefs.darkModeFlow.collectAsState(initial = null)
            val systemDark = isSystemInDarkTheme()
            val isDark = savedDark ?: systemDark
            val scope = rememberCoroutineScope()

            JagaHarianTheme(darkTheme = isDark) {
                JagaHarianAppRoot(
                    isDark = isDark,
                    onToggleTheme = {
                        scope.launch { themePrefs.setDarkMode(!isDark) }
                    }
                )
            }
        }
    }
}

@Composable
private fun JagaHarianAppRoot(
    isDark: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var checkedAutoSignIn by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (!checkedAutoSignIn) {
            checkedAutoSignIn = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { /* stay on landing page */ }
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            isDark = isDark,
            onToggleTheme = onToggleTheme,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            MainAuthenticatedShell(
                uid = user.uid,
                userName = user.displayName ?: user.email?.substringBefore("@") ?: "Sahabat",
                userEmail = user.email ?: "",
                isDark = isDark,
                onToggleTheme = onToggleTheme,
                onSignOut = {
                    signOutGoogle(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun MainAuthenticatedShell(
    uid: String,
    userName: String,
    userEmail: String,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalGlassPalette.current

    val vm: JagaHarianViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                JagaHarianViewModel(
                    firestoreRepo = FirestoreRepository(context.applicationContext)
                )
            }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val tasksState by vm.tasksState.collectAsStateWithLifecycle()
    val photosState by vm.photosState.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val aiLoading by vm.aiLoading.collectAsStateWithLifecycle()
    val aiError by vm.aiError.collectAsStateWithLifecycle()
    val smartPreview by vm.smartTaskPreview.collectAsStateWithLifecycle()
    val autoReminders by vm.autoReminderPreview.collectAsStateWithLifecycle()
    val scannedRows by vm.scannedShiftRows.collectAsStateWithLifecycle()
    val chatMessages by vm.chatMessages.collectAsStateWithLifecycle()
    val streamingText by vm.chatStreamingText.collectAsStateWithLifecycle()
    val workoutPlan by vm.workoutPlan.collectAsStateWithLifecycle()
    val workoutChecklist by vm.workoutChecklist.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf("hari") }
    if (currentTab != "hari") {
        BackHandler { currentTab = "hari" }
    }

    val profile = (profileState as? DataUiState.Success)?.data ?: UserProfile()
    val tasks = (tasksState as? DataUiState.Success)?.data ?: emptyList()
    val photos = (photosState as? DataUiState.Success)?.data ?: emptyList()
    val prayerSchedule = remember(profile.loc) { PrayerTimeCalculator.calculate(profile.loc) }

    AuroraBackground {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            val useRail = maxWidth >= 840.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = glass.glassNavSurface,
                        modifier = Modifier.fillMaxHeight().navigationBarsPadding()
                    ) {
                        Spacer(Modifier.height(16.dp))
                        NAV_TABS.forEach { tab ->
                            val selected = currentTab == tab.id
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab.id },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.id}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = if (useRail) 1280.dp else 720.dp)

                    if (profileState is DataUiState.Loading && tasksState is DataUiState.Loading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = glass.accentPrimary)
                        }
                    } else {
                        Box(modifier = contentModifier) {
                            when (currentTab) {
                                "hari" -> HomeScreen(
                                    userName = userName,
                                    profile = profile,
                                    tasks = tasks,
                                    prayerSchedule = prayerSchedule,
                                    aiLoading = aiLoading,
                                    onRunAutoReminders = vm::runAutoReminders,
                                    onToggleTask = vm::toggleTaskCompleted,
                                    onToggleWorkoutToday = { vm.toggleWorkoutDone() },
                                    onSaveWidgetConfig = vm::saveWidgetConfig,
                                    onNavigateTab = { currentTab = it }
                                )

                                "tugas" -> TasksScreen(
                                    tasks = tasks,
                                    aiLoading = aiLoading,
                                    aiError = aiError,
                                    smartPreview = smartPreview,
                                    autoReminderPreview = autoReminders,
                                    onParseSmartTask = vm::parseSmartTask,
                                    onDismissSmartPreview = vm::clearSmartTaskPreview,
                                    onRunAutoReminders = vm::runAutoReminders,
                                    onApplyAutoReminders = vm::applyAutoReminders,
                                    onDismissAutoReminders = vm::clearAutoReminderPreview,
                                    onAddTask = vm::addTask,
                                    onUpdateTask = vm::updateTask,
                                    onToggleTask = vm::toggleTaskCompleted,
                                    onDeleteTask = vm::deleteTask,
                                    onClearAiError = vm::clearAiError
                                )

                                "shift" -> ShiftScreen(
                                    profile = profile,
                                    aiLoading = aiLoading,
                                    aiError = aiError,
                                    scannedRows = scannedRows,
                                    onSetShift = vm::setShiftForDate,
                                    onSetPartners = vm::setPartnersForDate,
                                    onSaveShiftHours = vm::saveShiftHours,
                                    onScanPhoto = { uri, ym -> vm.scanShiftPhoto(context, uri, ym) },
                                    onApplyScannedRow = vm::applyScannedShiftRow,
                                    onClearScannedRows = vm::clearScannedRows,
                                    onClearAiError = vm::clearAiError
                                )

                                "sholat" -> PrayerScreen(
                                    profile = profile,
                                    schedule = prayerSchedule,
                                    onSaveLocation = vm::saveLocation,
                                    onSaveAlerts = vm::savePrayerAlerts,
                                    onNotifyToast = { vm.showToast(it) }
                                )

                                "workout" -> WorkoutScreen(
                                    profile = profile,
                                    chatMessages = chatMessages,
                                    streamingText = streamingText,
                                    workoutPlan = workoutPlan,
                                    checklist = workoutChecklist,
                                    aiLoading = aiLoading,
                                    aiError = aiError,
                                    onSendChat = vm::sendTrainerMessage,
                                    onGeneratePlan = vm::generateWorkoutPlan,
                                    onGenerateChecklist = vm::generateChecklistFromChat,
                                    onToggleChecklistItem = vm::toggleChecklistItem,
                                    onToggleWorkoutToday = { vm.toggleWorkoutDone() }
                                )

                                "progres" -> ProgressScreen(
                                    userEmail = userEmail,
                                    profile = profile,
                                    tasks = tasks,
                                    photos = photos,
                                    isDark = isDark,
                                    onToggleTheme = onToggleTheme,
                                    onUploadPhoto = { uri, date, note -> vm.uploadProgressPhoto(context, uri, date, note) },
                                    onDeletePhoto = vm::deleteProgressPhoto,
                                    onBuildBackupJson = vm::buildBackupJson,
                                    onImportBackupJson = vm::importBackupJson,
                                    onSignOut = onSignOut,
                                    onNotifyToast = { vm.showToast(it) }
                                )
                            }
                        }
                    }

                    // Floating Toast Banner
                    androidx.compose.animation.AnimatedVisibility(
                        visible = toast != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        toast?.let { GlassToastBanner(it) }
                    }

                    // Handheld Floating Frosted-Glass Bottom Navigation Bar
                    if (!useRail) {
                        GlassBottomNavBar(
                            currentTab = currentTab,
                            onSelectTab = { currentTab = it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassBottomNavBar(
    currentTab: String,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        color = glass.glassNavSurface,
        border = BorderStroke(1.dp, glass.glassBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NAV_TABS.forEach { tab ->
                val selected = currentTab == tab.id
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) glass.accentPrimary.copy(alpha = 0.16f) else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_${tab.id}")
                        .clickable { onSelectTab(tab.id) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) glass.accentPrimary else glass.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) glass.accentPrimary else glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
