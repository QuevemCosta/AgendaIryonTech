package com.iryontech.agenda

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.iryontech.agenda.backup.BackupManager
import com.iryontech.agenda.data.repository.SettingsRepository
import com.iryontech.agenda.domain.model.AppSettings
import com.iryontech.agenda.platform.notification.NotificationHelper
import com.iryontech.agenda.presentation.agenda.AdvancedSearchScreen
import com.iryontech.agenda.presentation.agenda.AgendaScreen
import com.iryontech.agenda.presentation.appointment.AppointmentDetailScreen
import com.iryontech.agenda.presentation.appointment.AppointmentFormScreen
import com.iryontech.agenda.presentation.clients.ClientsScreen
import com.iryontech.agenda.presentation.history.HistoryScreen
import com.iryontech.agenda.presentation.home.HomeScreen
import com.iryontech.agenda.presentation.settings.SettingsScreen
import com.iryontech.agenda.presentation.theme.AgendaIryonTechTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

private enum class TopLevelRoute(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Início", Icons.Default.Home),
    AGENDA("agenda", "Agenda", Icons.Default.CalendarMonth),
    CLIENTS("clients", "Clientes", Icons.Default.People),
    HISTORY("history", "Histórico", Icons.Default.History),
    SETTINGS("settings", "Configurações", Icons.Default.Settings)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var backupManager: BackupManager

    private var deepLinkAppointment by mutableStateOf<Pair<Long, String?>?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLink(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        lifecycleScope.launch {
            backupManager.checkAndRunPendingAutoBackup()
        }

        setContent {
            val settings by settingsRepository.settingsFlow
                .collectAsStateWithLifecycle(initialValue = AppSettings())

            AgendaIryonTechTheme(themeMode = settings.themeMode) {
                AgendaAppRoot(
                    deepLink = deepLinkAppointment,
                    onConsumeDeepLink = { deepLinkAppointment = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val id = intent?.getLongExtra(NotificationHelper.EXTRA_APPOINTMENT_ID, -1L) ?: -1L
        if (id > 0L) {
            val action = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_ACTION)
            deepLinkAppointment = id to action
        }
    }
}

@Composable
private fun AgendaAppRoot(
    deepLink: Pair<Long, String?>?,
    onConsumeDeepLink: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = TopLevelRoute.entries.any { it.route == currentRoute }

    val configuration = LocalConfiguration.current
    val useRail = configuration.screenWidthDp >= 600

    LaunchedEffect(deepLink) {
        deepLink?.let { (apptId, action) ->
            val route = if (action != null) {
                "appointment_detail/$apptId?action=$action"
            } else {
                "appointment_detail/$apptId"
            }
            navController.navigate(route)
            onConsumeDeepLink()
        }
    }

    val onNavigateTopLevel: (TopLevelRoute) -> Unit = { target ->
        navController.navigate(target.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (isTopLevel && !useRail) {
                NavigationBar {
                    TopLevelRoute.entries.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = { onNavigateTopLevel(item) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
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
            if (isTopLevel && useRail) {
                NavigationRail {
                    TopLevelRoute.entries.forEach { item ->
                        NavigationRailItem(
                            selected = currentRoute == item.route,
                            onClick = { onNavigateTopLevel(item) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }

            NavHost(
                navController = navController,
                startDestination = TopLevelRoute.HOME.route,
                modifier = Modifier.weight(1f)
            ) {
                composable(TopLevelRoute.HOME.route) {
                    HomeScreen(
                        onOpenAppointment = { id -> navController.navigate("appointment_detail/$id") },
                        onNewAppointment = { navController.navigate("appointment_form?appointmentId=0&epochDay=0") }
                    )
                }

                composable(TopLevelRoute.AGENDA.route) {
                    AgendaScreen(
                        onOpenAppointment = { id -> navController.navigate("appointment_detail/$id") },
                        onNewAppointment = { date ->
                            navController.navigate("appointment_form?appointmentId=0&epochDay=${date.toEpochDay()}")
                        },
                        onOpenAdvancedSearch = { navController.navigate("advanced_search") }
                    )
                }

                composable(TopLevelRoute.CLIENTS.route) {
                    ClientsScreen()
                }

                composable(TopLevelRoute.HISTORY.route) {
                    HistoryScreen(
                        onOpenAppointment = { id -> navController.navigate("appointment_detail/$id") }
                    )
                }

                composable(TopLevelRoute.SETTINGS.route) {
                    SettingsScreen()
                }

                composable("advanced_search") {
                    AdvancedSearchScreen(
                        onBack = { navController.popBackStack() },
                        onOpenAppointment = { id -> navController.navigate("appointment_detail/$id") }
                    )
                }

                composable(
                    route = "appointment_form?appointmentId={appointmentId}&epochDay={epochDay}",
                    arguments = listOf(
                        navArgument("appointmentId") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("epochDay") { type = NavType.LongType; defaultValue = 0L }
                    )
                ) {
                    AppointmentFormScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { savedId ->
                            navController.popBackStack()
                            navController.navigate("appointment_detail/$savedId")
                        }
                    )
                }

                composable(
                    route = "appointment_detail/{appointmentId}?action={action}",
                    arguments = listOf(
                        navArgument("appointmentId") { type = NavType.LongType },
                        navArgument("action") { type = NavType.StringType; nullable = true; defaultValue = null }
                    )
                ) { entry ->
                    val action = entry.arguments?.getString("action")
                    AppointmentDetailScreen(
                        initialAction = action,
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate("appointment_form?appointmentId=$id&epochDay=0") },
                        onOpenAppointment = { id -> navController.navigate("appointment_detail/$id") }
                    )
                }
            }
        }
    }
}
