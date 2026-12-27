package com.bharath.focusguard.ui.main

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bharath.focusguard.data.local.entities.MonitoredApp
import com.bharath.focusguard.ui.onboarding.OnboardingActivity
import com.bharath.focusguard.ui.theme.FgColor
import com.bharath.focusguard.ui.theme.KatonColors
import com.bharath.focusguard.ui.theme.KatonFonts
import com.bharath.focusguard.ui.theme.KatonRadius
import com.bharath.focusguard.ui.theme.SketchButton
import com.bharath.focusguard.ui.theme.SketchCard
import com.bharath.focusguard.ui.theme.SketchTheme
import com.bharath.focusguard.ui.theme.TideLine
import com.bharath.focusguard.ui.theme.dotGridBackground
import com.bharath.focusguard.ui.theme.katonStyle
import com.bharath.focusguard.ui.theme.sketchBorder
import com.bharath.focusguard.ui.theme.verdiqtBox
import com.bharath.focusguard.util.PermissionUtils
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    /** Keep Usage Access state in Compose state so returning from Settings refreshes the UI. */
    private val usageAccessGranted = mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.bharath.focusguard.data.prefs.UserPreferences.applyWindowTheme(this)

        usageAccessGranted.value = PermissionUtils.hasUsageAccess(this)

        if (!PermissionUtils.hasAccessibilityPermission(this) || !PermissionUtils.hasOverlayPermission(this)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!PermissionUtils.hasNotificationPermission(this)) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            SketchTheme {
                var showPerms by remember { mutableStateOf(false) }
                var tab by remember { mutableStateOf(0) }
                var showEditor by remember { mutableStateOf(false) }
                var showBlockNow by remember { mutableStateOf(false) }
                if (showPerms) {
                    PermissionHealthScreen(onBack = { showPerms = false })
                } else {
                    val apps by viewModel.monitoredApps.collectAsState()
                    val token by viewModel.notionToken.collectAsState()
                    val databaseId by viewModel.notionDatabaseId.collectAsState()
                    val controllerEnabled by viewModel.controllerEnabled.collectAsState()
                    val katonDarkTheme by viewModel.katonDarkTheme.collectAsState()
                    LaunchedEffect(katonDarkTheme) {
                        com.bharath.focusguard.ui.theme.KatonThemeState.darkTheme = katonDarkTheme
                        com.bharath.focusguard.data.prefs.UserPreferences.setDarkThemeSync(this@MainActivity, katonDarkTheme)
                        com.bharath.focusguard.data.prefs.UserPreferences.applyWindowTheme(this@MainActivity, katonDarkTheme)
                    }
                    LaunchedEffect(controllerEnabled) {
                        if (!controllerEnabled) {
                            com.bharath.focusguard.ui.theme.KatonThemeState.damage = 1f
                        }
                    }

                    val rootView = LocalView.current
                    var revealSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
                    var revealOrigin by remember { mutableStateOf(Offset.Zero) }
                    val revealProgress = remember { Animatable(0f) }

                    LaunchedEffect(revealSnapshot) {
                        if (revealSnapshot != null) {
                            revealProgress.snapTo(0f)
                            revealProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                            )
                            revealSnapshot = null
                        }
                    }

                    val triggerThemeReveal: (Offset) -> Unit = { origin ->
                        if (rootView.width > 0 && rootView.height > 0) {
                            try {
                                val bmp = Bitmap.createBitmap(rootView.width, rootView.height, Bitmap.Config.ARGB_8888)
                                val canvas = Canvas(bmp)
                                rootView.draw(canvas)
                                revealOrigin = origin
                                revealSnapshot = bmp.asImageBitmap()
                            } catch (_: Exception) {
                                revealSnapshot = null
                            }
                        }
                        viewModel.setKatonDarkTheme(!katonDarkTheme)
                    }

                    val installedApps by produceState<List<ApplicationInfo>>(initialValue = emptyList()) {
                        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
                                .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
                        }
                    }

                    CompositionLocalProvider(
                        com.bharath.focusguard.ui.theme.LocalThemeReveal provides triggerThemeReveal,
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            MainScreen(
                                apps = apps,
                                installedApps = installedApps,
                                packageManager = packageManager,
                                notionToken = token,
                                notionDatabaseId = databaseId,
                                controllerEnabled = controllerEnabled,
                                onSetControllerEnabled = viewModel::setControllerEnabled,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        PermissionUtils.openNotificationSettings(this@MainActivity)
                                    }
                                },
                                onAddApp = { info, budget -> viewModel.addApp(info, packageManager, budget) },
                                onUpdateBudget = viewModel::updateBudget,
                                onRemove = viewModel::removeApp,
                                onSaveNotion = viewModel::saveNotion,
                                onOpenPermissions = { showPerms = true },
                                currentTab = tab,
                                onTab = {
                                    tab = it
                                    // Refresh whenever Home or Stats tab is opened; otherwise
                                    // session/usage rows written while the app was in the
                                    // background may not be reflected until the next resume.
                                    if (it == 0 || it == 1) {
                                        viewModel.refreshStats()
                                        viewModel.loadUsageCard(application)
                                    }
                                },
                                windows = viewModel.windows.collectAsState().value,
                                streak = viewModel.streakDays.collectAsState().value,
                                weekly = viewModel.weeklyAppMinutes,
                                realWeekly = viewModel.weeklyRealUsage,
                                budgetPerDay = viewModel.defaultDailyBudgetMinutes.collectAsState().value,
                                onToggleWindow = { viewModel.saveWindow(it) },
                                onDeleteWindow = { viewModel.deleteWindow(it) },
                                onAddWindow = { showEditor = true },
                                onBlockNow = { showBlockNow = true },
                                usageGranted = usageAccessGranted.value,
                                usageTop = viewModel.usageTop,
                                todayPhoneUsage = viewModel.todayPhoneUsage,
                                onRequestUsage = { PermissionUtils.requestUsageAccess(this@MainActivity) },
                                darkTheme = katonDarkTheme,
                                onToggleTheme = { viewModel.setKatonDarkTheme(!katonDarkTheme) },
                                checklistSource = viewModel.checklistSource.collectAsState().value,
                                onSelectChecklistSource = viewModel::setChecklistSource,
                                localChecklist = viewModel.localChecklist.collectAsState().value,
                                onAddLocalTask = viewModel::addLocalTask,
                                onToggleLocalTask = viewModel::toggleLocalTask,
                                onDeleteLocalTask = viewModel::deleteLocalTask,
                                onSwapLocalTask = viewModel::swapLocalTask,
                                onAddLocalSubTask = viewModel::addLocalSubTask,
                                onToggleLocalSubTask = viewModel::toggleLocalSubTask,
                                onDeleteLocalSubTask = viewModel::deleteLocalSubTask,
                                notionTasks = viewModel.notionTasks.collectAsState().value,
                                isSyncingNotion = viewModel.isSyncingNotion,
                                onSyncNotionTasks = viewModel::syncNotionTasks,
                                onToggleNotionTask = viewModel::toggleNotionTask,
                                onSwapNotionTask = viewModel::swapNotionTask,
                                defaultDailyBudgetMinutes = viewModel.defaultDailyBudgetMinutes.collectAsState().value,
                                onSetDefaultDailyBudgetMinutes = viewModel::setDefaultDailyBudgetMinutes,
                            )

                            val snapshot = revealSnapshot
                            if (snapshot != null) {
                                ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                                    val dx = maxOf(revealOrigin.x, size.width - revealOrigin.x)
                                    val dy = maxOf(revealOrigin.y, size.height - revealOrigin.y)
                                    val maxRadius = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                                    val radius = maxRadius * revealProgress.value

                                    val fullRect = Path().apply {
                                        addRect(Rect(0f, 0f, size.width, size.height))
                                    }
                                    val revealCircle = Path().apply {
                                        addOval(
                                            Rect(
                                                left = revealOrigin.x - radius,
                                                top = revealOrigin.y - radius,
                                                right = revealOrigin.x + radius,
                                                bottom = revealOrigin.y + radius,
                                            )
                                        )
                                    }
                                    val remainingMask = Path.combine(
                                        PathOperation.Difference,
                                        fullRect,
                                        revealCircle,
                                    )
                                    clipPath(remainingMask) {
                                        drawImage(snapshot)
                                    }
                                }
                            }
                        }
                    }
                    if (showEditor) {
                        WindowEditorDialog(
                            existing = viewModel.windows.collectAsState().value,
                            onDismiss = { showEditor = false },
                            onSave = { viewModel.saveWindow(it) { showEditor = false } })
                    }
                    if (showBlockNow) {
                        AlertDialog(
                            onDismissRequest = { showBlockNow = false },
                            containerColor = FgColor.Paper,
                            title = {
                                Text("Block now", fontWeight = FontWeight.Bold, color = FgColor.Ink)
                            },
                            text = {
                                Text("Start a focus block immediately.", color = FgColor.Slate)
                            },
                            confirmButton = {
                                Column {
                                    listOf(30, 60, 120).forEach { m ->
                                        TextButton(onClick = { viewModel.blockNow(m); showBlockNow = false }) {
                                            Text("$m min", color = FgColor.Blue)
                                        }
                                    }
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showBlockNow = false }) {
                                    Text("Cancel", color = FgColor.Slate)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        usageAccessGranted.value = PermissionUtils.hasUsageAccess(this)
        viewModel.refreshStats()
        viewModel.loadUsageCard(application)
        com.bharath.focusguard.service.WindowAlarmScheduler.rescheduleAll(this)
        if (!PermissionUtils.hasAccessibilityPermission(this) || !PermissionUtils.hasOverlayPermission(this)) {
            com.bharath.focusguard.util.NotificationHelper.showPermissionLost(this)
        }
    }
}

// Keep alias so any stale reference compiles
@Composable
fun FocusGuardTheme(content: @Composable () -> Unit) = SketchTheme(content = content)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    apps: List<MonitoredAppUi>,
    installedApps: List<ApplicationInfo>,
    packageManager: PackageManager,
    notionToken: String,
    notionDatabaseId: String,
    controllerEnabled: Boolean = true,
    onSetControllerEnabled: (Boolean) -> Unit = {},
    onRequestNotificationPermission: () -> Unit = {},
    onAddApp: (ApplicationInfo, Int) -> Unit,
    onUpdateBudget: (MonitoredApp, Int) -> Unit,
    onRemove: (MonitoredApp) -> Unit,
    onSaveNotion: (String, String, () -> Unit) -> Unit,
    onOpenPermissions: () -> Unit = {},
    currentTab: Int = 0, onTab: (Int) -> Unit = {},
    windows: List<com.bharath.focusguard.data.local.entities.BlockWindow> = emptyList(),
    streak: Int = 0,
    weekly: List<com.bharath.focusguard.data.local.entities.AppDaily> = emptyList(),
    realWeekly: List<com.bharath.focusguard.data.local.entities.AppDaily> = emptyList(),
    budgetPerDay: Int = 0,
    onToggleWindow: (com.bharath.focusguard.data.local.entities.BlockWindow) -> Unit = {},
    onDeleteWindow: (Long) -> Unit = {},
    onAddWindow: () -> Unit = {},
    onBlockNow: () -> Unit = {},
    usageGranted: Boolean = false,
    usageTop: List<Pair<String, Long>> = emptyList(),
    todayPhoneUsage: List<Pair<String, Long>> = emptyList(),
    onRequestUsage: () -> Unit = {},
    darkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {},
    checklistSource: String = "local",
    onSelectChecklistSource: (String) -> Unit = {},
    localChecklist: List<LocalChecklistItem> = emptyList(),
    onAddLocalTask: (String) -> Unit = {},
    onToggleLocalTask: (String) -> Unit = {},
    onDeleteLocalTask: (String) -> Unit = {},
    onSwapLocalTask: (Int, Int) -> Unit = { _, _ -> },
    onAddLocalSubTask: (String, String) -> Unit = { _, _ -> },
    onToggleLocalSubTask: (String, String) -> Unit = { _, _ -> },
    onDeleteLocalSubTask: (String, String) -> Unit = { _, _ -> },
    notionTasks: List<com.bharath.focusguard.data.local.entities.NotionTask> = emptyList(),
    isSyncingNotion: Boolean = false,
    onSyncNotionTasks: () -> Unit = {},
    onToggleNotionTask: (com.bharath.focusguard.data.local.entities.NotionTask) -> Unit = {},
    onSwapNotionTask: (Int, Int) -> Unit = { _, _ -> },
    defaultDailyBudgetMinutes: Int = 30,
    onSetDefaultDailyBudgetMinutes: (Int) -> Unit = {},
) {
    var showPicker by remember { mutableStateOf(false) }
    var showNotion by remember { mutableStateOf(false) }
    var showDefaultBudget by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<MonitoredApp?>(null) }

    // Real package names are ugly (com.instagram.android would show as
    // "android" with substringAfterLast); resolve labels from monitored apps + PackageManager.
    val appLabels = remember(apps, realWeekly) {
        val map = mutableMapOf<String, String>()
        apps.forEach { map[it.app.packageName] = it.app.displayName }
        realWeekly.forEach { row ->
            if (row.packageName !in map) {
                val label = try {
                    packageManager.getApplicationLabel(
                        packageManager.getApplicationInfo(row.packageName, 0)
                    ).toString()
                } catch (_: Exception) { null }
                if (!label.isNullOrBlank()) map[row.packageName] = label
            }
        }
        map
    }

    val totalBudget = apps.sumOf { it.app.dailyBudgetMinutes }
    val totalUsed = apps.sumOf { it.minutesUsedToday }

    // Sketch tab bar colours
    val tabColors = listOf(FgColor.YellowPad, FgColor.BlueSoft, FgColor.GreenSoft)
    val tabLabels = listOf("Home", "Stats", "Settings")
    val tabEmojis = listOf("🏠", "📊", "⚙️")

    val katonColors = com.bharath.focusguard.ui.theme.LocalKatonColors.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            KatonSettingsDrawerContent(
                colors = katonColors,
                darkTheme = darkTheme,
                notionConnected = notionToken.isNotBlank(),
                defaultDailyBudgetMinutes = defaultDailyBudgetMinutes,
                onToggleTheme = onToggleTheme,
                onOpenDefaultBudget = {
                    scope.launch { drawerState.close() }
                    showDefaultBudget = true
                },
                onOpenPermissions = {
                    scope.launch { drawerState.close() }
                    onOpenPermissions()
                },
                onOpenNotion = {
                    scope.launch { drawerState.close() }
                    showNotion = true
                },
                onClose = {
                    scope.launch { drawerState.close() }
                },
            )
        },
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = katonColors.bgStart,
            bottomBar = {
                KatonBottomTabBar(
                    darkTheme = darkTheme,
                    currentTab = currentTab,
                    onTab = onTab,
                )
            },
            topBar = {
                if (currentTab != 0) {
                    com.bharath.focusguard.ui.main.KatonTopBar(
                        colors = katonColors,
                        darkTheme = darkTheme,
                        subtitle = if (currentTab == 1) "analytics" else "checklist",
                        onToggleTheme = onToggleTheme,
                        onOpenMenu = { scope.launch { drawerState.open() } },
                    )
                }
            }
        ) { padding ->
            val context = androidx.compose.ui.platform.LocalContext.current
            var hasNotificationAccess by remember { mutableStateOf(PermissionUtils.hasNotificationPermission(context)) }

            if (currentTab == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    KatonHomeScreen(
                        apps = apps,
                        packageManager = packageManager,
                        controllerEnabled = controllerEnabled,
                        darkTheme = darkTheme,
                        onToggleTheme = onToggleTheme,
                        onOpenMenu = { scope.launch { drawerState.open() } },
                        onSetControllerEnabled = onSetControllerEnabled,
                        usageGranted = usageGranted,
                        todayPhoneUsage = todayPhoneUsage,
                        onRequestUsage = onRequestUsage,
                        notificationGranted = hasNotificationAccess,
                        onRequestNotification = {
                            onRequestNotificationPermission()
                            hasNotificationAccess = PermissionUtils.hasNotificationPermission(context)
                        },
                        onOpenPermissions = onOpenPermissions,
                        onAddAppClick = { showPicker = true },
                        onEditBudget = { editingApp = it },
                        onRemoveApp = onRemove,
                        onBlockNow = onBlockNow,
                        notionConnected = notionToken.isNotBlank(),
                        onOpenNotion = { showNotion = true },
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .dotGridBackground()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(horizontal = 14.dp)
                    ) {
                        PermissionBanner(onFix = onOpenPermissions)

                        when (currentTab) {
                            1 -> {
                                AnalyticsScreen(
                                    weekly = weekly,
                                    budgetPerDay = budgetPerDay,
                                    usageGranted = usageGranted,
                                    realWeekly = realWeekly,
                                    onRequestUsage = onRequestUsage,
                                    appLabels = appLabels,
                                    trailingContent = {
                                        blockWindowsSection(
                                            windows = windows,
                                            activeNow = false,
                                            onToggle = onToggleWindow,
                                            onDelete = onDeleteWindow,
                                            onAdd = onAddWindow,
                                        )
                                    },
                                )
                                return@Column
                            }
                            2 -> {
                                NotesChecklistScreen(
                                    source = checklistSource,
                                    onSelectSource = onSelectChecklistSource,
                                    localItems = localChecklist,
                                    onAddLocal = onAddLocalTask,
                                    onToggleLocal = onToggleLocalTask,
                                    onDeleteLocal = onDeleteLocalTask,
                                    onSwapLocal = onSwapLocalTask,
                                    onAddLocalSub = onAddLocalSubTask,
                                    onToggleLocalSub = onToggleLocalSubTask,
                                    onDeleteLocalSub = onDeleteLocalSubTask,
                                    notionTasks = notionTasks,
                                    notionConnected = notionToken.isNotBlank() && notionDatabaseId.isNotBlank(),
                                    isSyncingNotion = isSyncingNotion,
                                    onSyncNotion = onSyncNotionTasks,
                                    onOpenNotionSettings = { showNotion = true },
                                    onToggleNotion = onToggleNotionTask,
                                    onSwapNotion = onSwapNotionTask,
                                )
                                return@Column
                            }
                        }
                    }
                }
            }
        }
    }


    if (showPicker) {
        AppPickerDialog(
            installedApps = installedApps,
            packageManager = packageManager,
            alreadyMonitored = apps.map { it.app.packageName }.toSet(),
            defaultBudgetMinutes = defaultDailyBudgetMinutes,
            onDismiss = { showPicker = false },
            onPick = { info, budget ->
                onAddApp(info, budget)
                showPicker = false
            }
        )
    }

    if (showDefaultBudget) {
        DefaultMaxTimeDialog(
            initialMinutes = defaultDailyBudgetMinutes,
            colors = katonColors,
            onDismiss = { showDefaultBudget = false },
            onSave = { mins ->
                onSetDefaultDailyBudgetMinutes(mins)
                showDefaultBudget = false
            },
        )
    }

    if (showNotion) {
        NotionSettingsDialog(
            initialToken = notionToken,
            initialDatabaseId = notionDatabaseId,
            onDismiss = { showNotion = false },
            onSave = { token, dbId ->
                onSaveNotion(token, dbId) { showNotion = false }
            }
        )
    }

    editingApp?.let { app ->
        EditBudgetDialog(
            app = app,
            onDismiss = { editingApp = null },
            onSave = { minutes ->
                onUpdateBudget(app, minutes)
                editingApp = null
            }
        )
    }
}

@Composable
fun MonitoredAppCard(
    row: MonitoredAppUi,
    packageManager: PackageManager,
    onEditBudget: () -> Unit,
    onRemove: () -> Unit
) {
    val iconBitmap = remember(row.app.packageName) {
        try {
            val drawable = packageManager.getApplicationIcon(row.app.packageName)
            drawableToBitmap(drawable)
        } catch (e: Exception) {
            null
        }
    }

    val progress = if (row.app.dailyBudgetMinutes > 0) {
        (row.minutesUsedToday.toFloat() / row.app.dailyBudgetMinutes).coerceIn(0f, 1f)
    } else 0f

    val isExhausted = row.minutesLeft <= 0

    SketchCard(
        modifier = Modifier.fillMaxWidth(),
        bgColor = if (isExhausted) FgColor.FlagField else FgColor.Paper
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // App Icon
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap.asImageBitmap(),
                        contentDescription = row.app.displayName,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(FgColor.BlueSoft)
                            .sketchBorder(FgColor.Blue, strokeWidth = 1.5.dp, cornerRadius = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(row.app.displayName.take(1), color = FgColor.Blue, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        row.app.displayName,
                        color = FgColor.Ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        "${row.minutesUsedToday}m / ${row.app.dailyBudgetMinutes}m",
                        color = FgColor.Slate,
                        fontSize = 12.sp
                    )
                }

                // Status pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isExhausted) FgColor.FlagField else FgColor.GreenSoft)
                        .sketchBorder(
                            if (isExhausted) FgColor.Red else FgColor.Green,
                            strokeWidth = 1.5.dp, cornerRadius = 8.dp
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isExhausted) "🔒 Locked" else "${row.minutesLeft}m left",
                        color = if (isExhausted) FgColor.Red else FgColor.TideInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            TideLine(
                progress = progress,
                color = when {
                    progress >= 1f -> FgColor.Red
                    progress >= 0.7f -> Color(0xFFF59E0B)
                    else -> FgColor.Green
                },
                modifier = Modifier.fillMaxWidth(),
                height = 8.dp
            )

            Spacer(Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEditBudget) {
                    Text("Edit Budget", color = FgColor.Blue, fontSize = 13.sp)
                }
                TextButton(onClick = onRemove) {
                    Text("Remove", color = FgColor.Red, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun EditBudgetDialog(
    app: MonitoredApp,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var text by remember { mutableStateOf(app.dailyBudgetMinutes.toString()) }
    val presets = listOf(30, 45, 60, 90, 120)
    val parsedMinutes = text.toIntOrNull()
    val isValid = parsedMinutes != null && parsedMinutes >= 1

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FgColor.Paper,
        title = {
            Text("Daily Limit — ${app.displayName}", color = FgColor.Ink, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(
                    "Pick a preset or enter minutes:",
                    color = FgColor.Slate,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.take(4).forEach { preset ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (text == preset.toString()) FgColor.YellowPad else FgColor.BgDot)
                                .sketchBorder(
                                    if (text == preset.toString()) FgColor.Ink else FgColor.Line,
                                    strokeWidth = 1.5.dp, cornerRadius = 8.dp
                                )
                                .clickable { text = preset.toString() }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${preset}m",
                                color = FgColor.Ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(3) },
                    label = { Text("Budget (minutes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = !isValid && text.isNotEmpty(),
                    supportingText = {
                        if (!isValid && text.isNotEmpty()) {
                            Text("Minimum 1 minute", color = FgColor.Red, fontSize = 11.sp)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FgColor.Blue,
                        unfocusedBorderColor = FgColor.Line,
                        focusedTextColor = FgColor.Ink,
                        unfocusedTextColor = FgColor.Ink,
                        errorBorderColor = FgColor.Red
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (isValid) onSave(parsedMinutes!!) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FgColor.Blue,
                    disabledContainerColor = FgColor.Line
                )
            ) {
                Text("Save Limit", color = FgColor.Paper)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = FgColor.Slate) }
        }
    )
}

@Composable
private fun AppPickerDialog(
    installedApps: List<ApplicationInfo>,
    packageManager: PackageManager,
    alreadyMonitored: Set<String>,
    defaultBudgetMinutes: Int = 30,
    onDismiss: () -> Unit,
    onPick: (ApplicationInfo, Int) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, installedApps) {
        installedApps.filter {
            it.loadLabel(packageManager).toString().contains(query, ignoreCase = true) &&
                it.packageName !in alreadyMonitored
        }.take(30)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FgColor.Paper,
        title = { Text("Select App to Gate", color = FgColor.Ink, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search apps") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FgColor.Blue,
                        unfocusedBorderColor = FgColor.Line,
                        focusedTextColor = FgColor.Ink,
                        unfocusedTextColor = FgColor.Ink
                    )
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.packageName }) { info ->
                        val iconBitmap = remember(info.packageName) {
                            try {
                                val drawable = info.loadIcon(packageManager)
                                drawableToBitmap(drawable)
                            } catch (e: Exception) {
                                null
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(FgColor.BgDot)
                                .sketchBorder(FgColor.Line, strokeWidth = 1.5.dp, cornerRadius = 10.dp)
                                .clickable { onPick(info, defaultBudgetMinutes) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (iconBitmap != null) {
                                    Image(
                                        bitmap = iconBitmap.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text(
                                    info.loadLabel(packageManager).toString(),
                                    color = FgColor.Ink,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = FgColor.Slate) }
        }
    )
}

@Composable
private fun NotionSettingsDialog(
    initialToken: String,
    initialDatabaseId: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var token by remember { mutableStateOf(initialToken) }
    var databaseId by remember { mutableStateOf(initialDatabaseId) }
    var testResult by remember { mutableStateOf<Boolean?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val testContext = androidx.compose.ui.platform.LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FgColor.Paper,
        title = { Text("Notion Checklist", color = FgColor.Ink, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    "Connect your Notion tasks database to show priorities before opening distracting apps.",
                    color = FgColor.Slate,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Integration Token (secret_...)") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FgColor.Blue,
                        unfocusedBorderColor = FgColor.Line,
                        focusedTextColor = FgColor.Ink,
                        unfocusedTextColor = FgColor.Ink
                    )
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = databaseId,
                    onValueChange = { databaseId = it },
                    label = { Text("Database ID (32 chars)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FgColor.Blue,
                        unfocusedBorderColor = FgColor.Line,
                        focusedTextColor = FgColor.Ink,
                        unfocusedTextColor = FgColor.Ink
                    )
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            testing = true; testResult = null
                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                val ok = try {
                                    val db = com.bharath.focusguard.data.local.AppDatabase.getInstance(testContext)
                                    com.bharath.focusguard.data.remote.NotionRepository(
                                        api = com.bharath.focusguard.data.remote.NotionClient.create(token),
                                        dao = db.notionTaskDao(), databaseId = databaseId
                                    ).testConnection()
                                } catch (_: Exception) { false }
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    testing = false; testResult = ok
                                }
                            }
                        },
                        enabled = token.isNotBlank() && databaseId.isNotBlank() && !testing,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = FgColor.Blue)
                    ) { Text(if (testing) "Testing…" else "Test connection") }
                    Spacer(Modifier.width(8.dp))
                    when (testResult) {
                        true -> Text("Connected ✓", color = FgColor.Green, fontSize = 13.sp)
                        false -> Text("Failed. Check token & DB ID.", color = FgColor.Red, fontSize = 12.sp)
                        null -> {}
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(token, databaseId) },
                colors = ButtonDefaults.buttonColors(containerColor = FgColor.Blue)
            ) {
                Text("Save & Sync", color = FgColor.Paper)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = FgColor.Slate) }
        }
    )
}

@Composable
private fun DefaultMaxTimeDialog(
    initialMinutes: Int,
    colors: KatonColors,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var text by remember { mutableStateOf(initialMinutes.toString()) }
    val presets = listOf(15, 30, 45, 60, 90, 120)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardBg,
        title = {
            Text(
                "DEFAULT MAX TIME",
                style = katonStyle(KatonFonts.Display, 16.sp, colors.ink),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Sets max usable time/day for all apps now and resets Home edits back to this value at midnight.",
                    style = katonStyle(KatonFonts.Ui, 12.sp, colors.muted),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presets.take(3).forEach { mins ->
                        val selected = text.toIntOrNull() == mins
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .verdiqtBox(
                                    colors = colors,
                                    background = if (selected) colors.orange else colors.cardNestedBg,
                                    cornerRadius = KatonRadius.Control,
                                    shadowOffset = 0.dp,
                                )
                                .clickable { text = mins.toString() }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${mins}m",
                                style = katonStyle(
                                    KatonFonts.Display,
                                    12.sp,
                                    if (selected) colors.onOrange else colors.ink,
                                ),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presets.drop(3).forEach { mins ->
                        val selected = text.toIntOrNull() == mins
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .verdiqtBox(
                                    colors = colors,
                                    background = if (selected) colors.orange else colors.cardNestedBg,
                                    cornerRadius = KatonRadius.Control,
                                    shadowOffset = 0.dp,
                                )
                                .clickable { text = mins.toString() }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${mins}m",
                                style = katonStyle(
                                    KatonFonts.Display,
                                    12.sp,
                                    if (selected) colors.onOrange else colors.ink,
                                ),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) text = it },
                    label = { Text("Custom minutes / day") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val mins = (text.toIntOrNull() ?: initialMinutes).coerceIn(1, 1440)
                onSave(mins)
            }) {
                Text("Apply to All", color = colors.orange, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.muted)
            }
        },
    )
}

@Composable
private fun KatonSettingsDrawerContent(
    colors: KatonColors,
    darkTheme: Boolean,
    notionConnected: Boolean,
    defaultDailyBudgetMinutes: Int,
    onToggleTheme: () -> Unit,
    onOpenDefaultBudget: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenNotion: () -> Unit,
    onClose: () -> Unit,
) {
    ModalDrawerSheet(
        modifier = Modifier.width(300.dp),
        drawerContainerColor = colors.sheetBg,
        drawerContentColor = colors.ink,
        drawerShape = RoundedCornerShape(topEnd = KatonRadius.SheetTop, bottomEnd = KatonRadius.SheetTop),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = buildAnnotatedString {
                            append("kat")
                            withStyle(SpanStyle(color = colors.orangeLogo)) { append("o") }
                            append("n")
                        },
                        style = katonStyle(KatonFonts.Display, 24.sp, colors.ink, letterSpacing = (-0.5).sp),
                    )
                    Text(
                        text = "settings",
                        style = katonStyle(KatonFonts.Ui, 11.sp, colors.muted, FontWeight.Medium),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .verdiqtBox(
                            colors = colors,
                            background = colors.cardBg,
                            cornerRadius = KatonRadius.Control,
                            shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                        )
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", style = katonStyle(KatonFonts.Display, 14.sp, colors.ink))
                }
            }

            Spacer(Modifier.height(6.dp))

            // Theme Switcher
            val triggerReveal = com.bharath.focusguard.ui.theme.LocalThemeReveal.current
            var themeCardCenter by remember { mutableStateOf(Offset.Zero) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords -> themeCardCenter = coords.boundsInRoot().center }
                    .verdiqtBox(
                        colors = colors,
                        background = colors.cardBg,
                        cornerRadius = KatonRadius.Card,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable {
                        if (triggerReveal != null) triggerReveal(themeCardCenter) else onToggleTheme()
                    }
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "THEME",
                            style = katonStyle(KatonFonts.Display, 10.sp, colors.muted, letterSpacing = 0.6.sp),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (darkTheme) "Dark Grid" else "White Studio Light",
                            style = katonStyle(KatonFonts.Ui, 15.sp, colors.ink, FontWeight.Bold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .verdiqtBox(
                                colors = colors,
                                background = if (darkTheme) colors.cardNestedBg else colors.amber,
                                cornerRadius = KatonRadius.Control,
                                shadowOffset = 0.dp,
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (darkTheme) "DARK" else "LIGHT",
                            style = katonStyle(
                                KatonFonts.Display,
                                10.sp,
                                if (darkTheme) colors.amber else Color(0xFF14131A),
                                letterSpacing = 0.6.sp,
                            ),
                        )
                    }
                }
            }

            // Default Max Daily Time
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verdiqtBox(
                        colors = colors,
                        background = colors.cardBg,
                        cornerRadius = KatonRadius.Card,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable { onOpenDefaultBudget() }
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DEFAULT MAX TIME",
                            style = katonStyle(KatonFonts.Display, 10.sp, colors.muted, letterSpacing = 0.6.sp),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${defaultDailyBudgetMinutes}m / day (resets at midnight)",
                            style = katonStyle(KatonFonts.Ui, 14.sp, colors.ink, FontWeight.Bold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .verdiqtBox(
                                colors = colors,
                                background = colors.cardNestedBg,
                                cornerRadius = KatonRadius.Control,
                                shadowOffset = 0.dp,
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "${defaultDailyBudgetMinutes}M",
                            style = katonStyle(KatonFonts.Display, 10.sp, colors.orange, letterSpacing = 0.6.sp),
                        )
                    }
                }
            }

            // Permissions
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verdiqtBox(
                        colors = colors,
                        background = colors.cardBg,
                        cornerRadius = KatonRadius.Card,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable { onOpenPermissions() }
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PERMISSIONS",
                            style = katonStyle(KatonFonts.Display, 10.sp, colors.muted, letterSpacing = 0.6.sp),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Accessibility, Overlay & Usage",
                            style = katonStyle(KatonFonts.Ui, 14.sp, colors.ink, FontWeight.Bold),
                        )
                    }
                    Text("→", style = katonStyle(KatonFonts.Display, 16.sp, colors.muted))
                }
            }

            // Notion Connection
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verdiqtBox(
                        colors = colors,
                        background = colors.cardBg,
                        cornerRadius = KatonRadius.Card,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable { onOpenNotion() }
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NOTION CONNECTION",
                            style = katonStyle(KatonFonts.Display, 10.sp, colors.muted, letterSpacing = 0.6.sp),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (notionConnected) "Connected" else "Disconnected",
                            style = katonStyle(KatonFonts.Ui, 14.sp, colors.ink, FontWeight.Bold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .verdiqtBox(
                                colors = colors,
                                background = if (notionConnected) colors.greenSoft else colors.cardNestedBg,
                                borderColor = if (notionConnected) colors.green else colors.border,
                                cornerRadius = KatonRadius.Control,
                                shadowOffset = 0.dp,
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (notionConnected) "CONNECTED" else "SETUP",
                            style = katonStyle(
                                KatonFonts.Display,
                                10.sp,
                                if (notionConnected) colors.green else colors.muted,
                                letterSpacing = 0.6.sp,
                            ),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = "Version ${com.bharath.focusguard.BuildConfig.VERSION_NAME} (${com.bharath.focusguard.BuildConfig.VERSION_CODE})",
                modifier = Modifier.fillMaxWidth(),
                style = katonStyle(KatonFonts.Ui, 12.sp, colors.muted),
                textAlign = TextAlign.Center,
            )
        }
    }
}

internal fun drawableToBitmap(drawable: Drawable): Bitmap {
    // BUG-017 fix: Cap icon dimensions at 96px to prevent loading 22MB+ of adaptive icon bitmaps.
    val maxSize = 96
    val rawWidth = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else maxSize
    val rawHeight = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else maxSize
    val width = minOf(rawWidth, maxSize)
    val height = minOf(rawHeight, maxSize)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}
