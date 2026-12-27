package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import com.example.data.AppDatabase
import com.example.data.MIGRATION_15_16
import com.example.data.MIGRATION_16_17
import com.example.data.MIGRATION_17_18
import com.example.data.MIGRATION_18_19
import com.example.data.UserProfile

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val database = remember {
        Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "budget-database"
        )
        .addMigrations(MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19)
        .fallbackToDestructiveMigration()
        .build()
    }

    val navController = rememberNavController()

    val profileViewModel: ProfileViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ProfileViewModel(database.budgetDao(), context.applicationContext, database) as T
            }
        }
    )
    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return DashboardViewModel(database.budgetDao()) as T
            }
        }
    )
    val validationViewModel: ValidationViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ValidationViewModel(database.budgetDao()) as T
            }
        }
    )
    val driveBackupViewModel: GoogleDriveBackupViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return GoogleDriveBackupViewModel(database, database.budgetDao(), context.applicationContext) as T
            }
        }
    )

    val driveState by driveBackupViewModel.uiState.collectAsState()
    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        driveBackupViewModel.handleAuthorizationActivityResult(result.resultCode, result.data)
    }

    androidx.compose.runtime.LaunchedEffect(driveState.pendingResolution) {
        val pending = driveState.pendingResolution
        if (pending != null) {
            driveBackupViewModel.consumePendingResolution()
            driveAuthLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
        }
    }

    val profiles by profileViewModel.profiles.collectAsState()
    val activeProfile by profileViewModel.activeProfile.collectAsState()
    val activeProfileId by profileViewModel.activeProfileId.collectAsState()
    val incompleteProfile = profiles.firstOrNull { !it.isSetupComplete }
    val isSetupComplete = profiles.isNotEmpty() && incompleteProfile == null

    var isAddingNewProfile by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(profiles, activeProfileId) {
        if (profiles.isNotEmpty()) {
            val isCurrentValid = activeProfileId != null && profiles.any { it.id == activeProfileId }
            if (!isCurrentValid) {
                val savedId = profileViewModel.getSavedActiveProfileId()
                val resolvedId = profiles.firstOrNull { it.id == savedId }?.id ?: profiles.first().id
                profileViewModel.setActiveProfileId(resolvedId)
                dashboardViewModel.setActiveProfileId(resolvedId)
                validationViewModel.setActiveProfileId(resolvedId)
            } else {
                val validId = activeProfileId!!
                dashboardViewModel.setActiveProfileId(validId)
                validationViewModel.setActiveProfileId(validId)
            }
        }
    }

    if (!isSetupComplete || isAddingNewProfile) {
        OnboardingScreen(
            profileViewModel = profileViewModel,
            dashboardViewModel = dashboardViewModel,
            validationViewModel = validationViewModel,
            driveBackupViewModel = driveBackupViewModel,
            onCancel = {
                isAddingNewProfile = false
            },
            onFinish = {
                isAddingNewProfile = false
            }
        )
    } else {
        Scaffold(
            topBar = {
                ActiveProfileTopBar(
                    activeProfile = activeProfile,
                    profiles = profiles,
                    onSelectProfile = { selectedId ->
                        profileViewModel.setActiveProfileId(selectedId)
                        dashboardViewModel.setActiveProfileId(selectedId)
                        validationViewModel.setActiveProfileId(selectedId)
                    }
                )
            },
            bottomBar = {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route == "dashboard" } == true,
                        onClick = {
                            navController.navigate("dashboard") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Accueil") },
                        label = { Text("ACCUEIL", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route == "routine" } == true,
                        onClick = {
                            navController.navigate("routine") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Routine Mensuelle") },
                        label = { Text("ROUTINE", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route == "report" } == true,
                        onClick = {
                            navController.navigate("report") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        modifier = Modifier.testTag("nav_report"),
                        icon = { Icon(Icons.Default.BarChart, contentDescription = "Rapport") },
                        label = { Text("RAPPORT", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route == "settings" } == true,
                        onClick = {
                            navController.navigate("settings") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Paramètres") },
                        label = { Text("PARAMÈTRES", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }
        ) { innerPadding ->
            NavHost(navController = navController, startDestination = "dashboard", modifier = Modifier.padding(innerPadding)) {
                composable("dashboard") {
                    DashboardScreen(
                        viewModel = dashboardViewModel,
                        profileViewModel = profileViewModel,
                        onImportClicked = {
                            navController.navigate("routine")
                        }
                    )
                }
                composable("routine") {
                    ValidationScreen(
                        viewModel = validationViewModel,
                        profileViewModel = profileViewModel,
                        driveBackupViewModel = driveBackupViewModel,
                        onBack = {
                            navController.popBackStack()
                        }
                    )
                }
                composable("settings") {
                    ProfileScreen(
                        viewModel = profileViewModel,
                        driveBackupViewModel = driveBackupViewModel,
                        onStartNewProfile = {
                            isAddingNewProfile = true
                        }
                    )
                }
                composable("report") {
                    ReportScreen(
                        dashboardViewModel = dashboardViewModel,
                        profileViewModel = profileViewModel
                    )
                }
            }
        }
    }
}
