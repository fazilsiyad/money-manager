@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fazilsiyad.moneymanager.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.fazilsiyad.moneymanager.data.FixedPayment
import com.fazilsiyad.moneymanager.data.Repository
import com.fazilsiyad.moneymanager.data.Txn
import com.fazilsiyad.moneymanager.notify.Reminders
import com.fazilsiyad.moneymanager.util.Fmt
import java.time.LocalDate

enum class Tab(val title: String) {
    HOME("Money Manager"),
    HISTORY("Transactions"),
    FIXED("EMIs, Rent & Deposits"),
    ROLLING("Rolling capital"),
    STATS("Reports")
}

/** Which full-screen editor is open, if any. */
sealed interface Editor {
    data class TxnEdit(val txn: Txn?, val date: LocalDate) : Editor
    data class FixedEdit(val fixed: FixedPayment?, val date: LocalDate? = null) : Editor
}

@Composable
fun MoneyApp(repo: Repository) {
    val data by repo.data.collectAsState()
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var editor by remember { mutableStateOf<Editor?>(null) }
    var rollingUnlocked by remember { mutableStateOf(false) }

    // The Rolling tab locks again whenever you switch tabs or the app goes to the background.
    LaunchedEffect(tab) { if (tab != Tab.ROLLING) rollingUnlocked = false }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) rollingUnlocked = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val context = LocalContext.current

    // Ask once for permission to show payment reminders (Android 13+).
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) Reminders.checkAndNotify(context)
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.hasPermission(context)) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = settingsOpen) { settingsOpen = false }
    BackHandler(enabled = !settingsOpen && tab != Tab.HOME) { tab = Tab.HOME }

    if (settingsOpen) {
        SettingsScreen(data = data, repo = repo, onBack = { settingsOpen = false })
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(tab.title, fontWeight = FontWeight.SemiBold)
                            if (tab == Tab.HOME) {
                                Text(
                                    "Balance " + Fmt.money(data.totalBalance, data.settings.currency),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        if (tab == Tab.ROLLING && rollingUnlocked) {
                            IconButton(onClick = { rollingUnlocked = false }) {
                                Icon(Icons.Filled.Lock, contentDescription = "Lock")
                            }
                        }
                        IconButton(onClick = { settingsOpen = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Settings")
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == Tab.HOME,
                        onClick = { tab = Tab.HOME },
                        icon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
                        label = { NavLabel("Calendar") }
                    )
                    NavigationBarItem(
                        selected = tab == Tab.HISTORY,
                        onClick = { tab = Tab.HISTORY },
                        icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                        label = { NavLabel("History") }
                    )
                    // The big + button in the middle of the bar.
                    Box(
                        Modifier
                            .weight(1f)
                            .height(80.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        FloatingActionButton(
                            onClick = { editor = Editor.TxnEdit(null, LocalDate.now()) },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add expense", modifier = Modifier.size(32.dp))
                        }
                    }
                    NavigationBarItem(
                        selected = tab == Tab.FIXED,
                        onClick = { tab = Tab.FIXED },
                        icon = { Icon(Icons.Filled.Payments, contentDescription = null) },
                        label = { NavLabel("EMIs") }
                    )
                    NavigationBarItem(
                        selected = tab == Tab.ROLLING,
                        onClick = { tab = Tab.ROLLING },
                        icon = { Icon(Icons.Filled.Autorenew, contentDescription = null) },
                        label = { NavLabel("Rolling") }
                    )
                    NavigationBarItem(
                        selected = tab == Tab.STATS,
                        onClick = { tab = Tab.STATS },
                        icon = { Icon(Icons.Filled.PieChart, contentDescription = null) },
                        label = { NavLabel("Reports") }
                    )
                }
            }
        ) { padding ->
            Box(
                Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                when (tab) {
                    Tab.HOME -> HomeScreen(
                        data = data,
                        repo = repo,
                        onAddOn = { editor = Editor.TxnEdit(null, it) },
                        onEditTxn = { editor = Editor.TxnEdit(it, it.date) },
                        onOpenFixed = { tab = Tab.FIXED },
                        onAddFixed = { editor = Editor.FixedEdit(null, it) }
                    )
                    Tab.HISTORY -> HistoryScreen(data = data, onEdit = { editor = Editor.TxnEdit(it, it.date) })
                    Tab.FIXED -> FixedScreen(data = data, repo = repo, onEdit = { editor = Editor.FixedEdit(it) })
                    Tab.ROLLING -> RollingTab(
                        data = data,
                        repo = repo,
                        unlocked = rollingUnlocked,
                        onUnlock = { rollingUnlocked = true },
                        onLock = { rollingUnlocked = false }
                    )
                    Tab.STATS -> StatsScreen(data = data)
                }
            }
        }
    }

    when (val e = editor) {
        is Editor.TxnEdit -> TxnEditorDialog(
            data = data,
            repo = repo,
            existing = e.txn,
            initialDate = e.date,
            onDismiss = { editor = null },
            onSwitchToFixed = { editor = Editor.FixedEdit(null, it) }
        )
        is Editor.FixedEdit -> FixedEditorDialog(
            data = data,
            repo = repo,
            existing = e.fixed,
            initialDate = e.date,
            onDismiss = { editor = null }
        )
        null -> Unit
    }
}

@Composable
private fun NavLabel(text: String) {
    Text(text, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall)
}
