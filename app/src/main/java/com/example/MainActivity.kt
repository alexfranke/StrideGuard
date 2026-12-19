package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.core.app.NotificationManagerCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.monitor.LockScreenDiagnosticStatus
import com.example.monitor.LockScreenDiagnostics
import com.example.monitor.RunMonitorStateHolder
import com.example.service.RunMonitorService
import com.example.ui.MainViewModel
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.StrideGuardTheme

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    MONITOR(R.string.nav_monitor, Icons.AutoMirrored.Filled.DirectionsRun, Icons.AutoMirrored.Filled.DirectionsRun),
    CONTACTS(R.string.nav_contacts, Icons.Filled.Contacts, Icons.Outlined.Contacts),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
    ABOUT(R.string.nav_about, Icons.Filled.Info, Icons.Outlined.Info)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        RunMonitorService.ensureNotificationChannels(this)
        applyLockScreenWindowFlags(RunMonitorStateHolder.state.value.isMonitoring)
        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            StrideGuardTheme(darkTheme = settings.darkModeEnabled) {
                StrideGuardApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyLockScreenWindowFlags(RunMonitorStateHolder.state.value.isMonitoring)
    }

    internal fun applyLockScreenWindowFlags(isMonitoring: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(isMonitoring)
        } else {
            @Suppress("DEPRECATION")
            if (isMonitoring) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StrideGuardApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val monitorState by viewModel.monitorState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val recentRuns by viewModel.recentRuns.collectAsStateWithLifecycle()
    val previewMapUri by viewModel.previewMapUri.collectAsStateWithLifecycle()
    val actionFeedback by viewModel.actionFeedback.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.MONITOR) }
    val snackbarHostState = remember { SnackbarHostState() }

    fun checkLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun checkSmsPermission(): Boolean {
        val hasSms = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        val hasPhoneState = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        return hasSms && hasPhoneState
    }

    fun checkNotificationPermission(): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }

    var hasLocationPermission by remember { mutableStateOf(checkLocationPermission()) }
    var hasSmsPermission by remember { mutableStateOf(checkSmsPermission()) }
    var hasNotificationPermission by remember { mutableStateOf(checkNotificationPermission()) }
    var lockScreenStatus by remember { mutableStateOf(LockScreenDiagnostics.inspect(context)) }
    var startAfterPermission by remember { mutableStateOf(false) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasSmsPermission = checkSmsPermission()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        hasNotificationPermission = checkNotificationPermission()
        lockScreenStatus = LockScreenDiagnostics.inspect(context)
        if (!hasNotificationPermission) {
            openAppNotificationSettings()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val grantedLocation = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            checkLocationPermission()
        hasLocationPermission = grantedLocation
        hasSmsPermission = checkSmsPermission()
        hasNotificationPermission = checkNotificationPermission()
        lockScreenStatus = LockScreenDiagnostics.inspect(context)
        if (grantedLocation && startAfterPermission) {
            startAfterPermission = false
            viewModel.startMonitoring()
        } else {
            startAfterPermission = false
        }
    }

    fun requestRequiredPermissions(autoStartOnGrant: Boolean) {
        startAfterPermission = autoStartOnGrant
        val needed = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.SEND_SMS)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(needed.toTypedArray())
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val locGranted = checkLocationPermission()
                hasLocationPermission = locGranted
                hasSmsPermission = checkSmsPermission()
                hasNotificationPermission = checkNotificationPermission()
                lockScreenStatus = LockScreenDiagnostics.inspect(context)
                if (locGranted) {
                    viewModel.refreshCurrentLocation()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            viewModel.refreshCurrentLocation()
        }
    }

    LaunchedEffect(monitorState.isMonitoring) {
        (context as? MainActivity)?.applyLockScreenWindowFlags(monitorState.isMonitoring)
    }

    LaunchedEffect(actionFeedback) {
        actionFeedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    // BackHandler returns from secondary tabs cleanly to Monitor
    BackHandler(enabled = currentTab != AppTab.MONITOR) {
        currentTab = AppTab.MONITOR
    }

    val primaryContact = contacts.firstOrNull { it.isPrimary && it.isEnabled }
        ?: contacts.firstOrNull { it.isEnabled }
        ?: contacts.firstOrNull()

    val isAlarmMuted = remember(monitorState.phase, settings.darkModeEnabled) {
        viewModel.isAlarmVolumeMuted()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.setDarkModeEnabled(!settings.darkModeEnabled) },
                            modifier = Modifier.testTag("topbar_dark_mode_toggle")
                        ) {
                            Icon(
                                imageVector = if (settings.darkModeEnabled) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (settings.darkModeEnabled) "Switch to light mode" else "Switch to dark mode"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                val contentModifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .let { base ->
                        if (useNavigationRail) {
                            base.widthIn(max = 720.dp)
                        } else {
                            base
                        }
                    }

                when (currentTab) {
                    AppTab.MONITOR -> {
                        MonitorScreen(
                            monitorState = monitorState,
                            settings = settings,
                            primaryContact = primaryContact,
                            recentRuns = recentRuns,
                            hasLocationPermission = hasLocationPermission,
                            hasSmsPermission = hasSmsPermission,
                            hasNotificationPermission = hasNotificationPermission,
                            isAlarmVolumeMuted = isAlarmMuted,
                            onRequestPermissions = { requestRequiredPermissions(autoStartOnGrant = true) },
                            onOpenNotificationSettings = { openAppNotificationSettings() },
                            onStartMonitoring = { viewModel.startMonitoring() },
                            onStopMonitoring = { viewModel.stopMonitoring() },
                            onAcknowledgeSafe = { viewModel.acknowledgeSafeReset() },
                            onCancelFalseAlarm = { viewModel.cancelFalseAlarmWithSms() },
                            onSendSmsMapAlert = {
                                viewModel.launchSmsOrMapAlert(
                                    contact = primaryContact,
                                    withMapImage = primaryContact?.includeMapSnapshot ?: true
                                )
                            },
                            onCallPrimaryContact = {
                                primaryContact?.phoneNumber?.let { viewModel.launchDialContact(it) }
                            },
                            onNavigateToContacts = { currentTab = AppTab.CONTACTS },
                            onDeleteRunSession = { viewModel.deleteRunSession(it) },
                            onStitchRunSessions = { viewModel.stitchRunSessions(it) },
                            modifier = contentModifier.align(Alignment.Top)
                        )
                    }

                    AppTab.CONTACTS -> {
                        ContactsScreen(
                            contacts = contacts,
                            settings = settings,
                            hasSmsPermission = hasSmsPermission,
                            previewMapUri = previewMapUri,
                            onSaveContact = { viewModel.saveContact(it) },
                            onDeleteContact = { viewModel.deleteContact(it) },
                            onSetPrimaryContact = { viewModel.setPrimaryContact(it) },
                            onToggleContactEnabled = { c, enabled -> viewModel.toggleContactEnabled(c, enabled) },
                            onToggleAlarmSound = { viewModel.setAlarmSoundEnabled(it) },
                            onToggleAutoSendDirectSms = { viewModel.setAutoSendDirectSms(it) },
                            onToggleAutoLaunchAlert = { viewModel.setAutoLaunchAlertAction(it) },
                            onRequestSmsPermission = {
                                smsPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.SEND_SMS,
                                        Manifest.permission.READ_PHONE_STATE
                                    )
                                )
                            },
                            onTestAlarmBuzz = { viewModel.testAlarmBuzz() },
                            onPreviewMap = { viewModel.generatePreviewMap() },
                            onDismissPreviewMap = { viewModel.dismissPreviewMap() },
                            onTestSmsMapAlert = { contact, withMap ->
                                viewModel.launchSmsOrMapAlert(contact, withMap)
                            },
                            onTestDirectSms = { contact ->
                                viewModel.sendTestDirectSms(contact)
                            },
                            onTestWebhook = { viewModel.testWebhook(it) },
                            modifier = contentModifier
                        )
                    }

                    AppTab.SETTINGS -> {
                        SettingsScreen(
                            settings = settings,
                            isAlarmVolumeMuted = isAlarmMuted,
                            hasNotificationPermission = hasNotificationPermission,
                            lockScreenStatus = lockScreenStatus,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    openAppNotificationSettings()
                                }
                            },
                            onOpenChannelSettings = { LockScreenDiagnostics.openMonitorChannelSettings(context) },
                            onOpenSystemLockSettings = { LockScreenDiagnostics.openSystemSecurityLockSettings(context) },
                            onTestLockScreenNotification = {
                                viewModel.postTestLockScreenNotification()
                                lockScreenStatus = LockScreenDiagnostics.inspect(context)
                            },
                            onSetIdleTimeoutSeconds = { viewModel.setIdleTimeoutSeconds(it) },
                            onSetAlarmIntervalSeconds = { viewModel.setAlarmIntervalSeconds(it) },
                            onSetStationaryGraceSeconds = { viewModel.setStationaryGraceSeconds(it) },
                            onSetMotionSensitivity = { viewModel.setMotionSensitivity(it) },
                            onSetEnergyEfficientMode = { viewModel.setEnergyEfficientMode(it) },
                            onSetDarkModeEnabled = { viewModel.setDarkModeEnabled(it) },
                            onSetAlarmSoundEnabled = { viewModel.setAlarmSoundEnabled(it) },
                            onSetAlarmSoundStyle = { viewModel.setAlarmSoundStyle(it) },
                            onTestAlarmBuzz = { viewModel.testAlarmBuzz() },
                            modifier = contentModifier
                        )
                    }

                    AppTab.ABOUT -> {
                        AboutScreen(
                            onFeedback = { viewModel.showFeedback(it) },
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}
