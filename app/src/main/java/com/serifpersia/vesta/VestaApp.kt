package com.serifpersia.vesta

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.serifpersia.vesta.data.repository.ThemeMode
import com.serifpersia.vesta.ui.navigation.Screen
import com.serifpersia.vesta.ui.navigation.bottomNavItems
import com.serifpersia.vesta.ui.screens.detail.MedicationDetailScreen
import com.serifpersia.vesta.ui.screens.history.HistoryScreen
import com.serifpersia.vesta.ui.screens.home.HomeScreen
import com.serifpersia.vesta.ui.screens.medications.AddEditMedicationScreen
import com.serifpersia.vesta.ui.screens.medications.MedicationsScreen
import com.serifpersia.vesta.ui.screens.settings.SettingsScreen
import com.serifpersia.vesta.ui.theme.VestaTheme
import com.serifpersia.vesta.viewmodel.SettingsViewModel

@Composable
fun VestaApp(startMedicationId: Long? = null) {
    val navController = rememberNavController()
    val settingsViewModel: SettingsViewModel = viewModel()
    val themeMode by settingsViewModel.themeMode.collectAsState()
    val isDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val window = (LocalContext.current as? androidx.activity.ComponentActivity)?.window
    SideEffect {
        window?.let {
            WindowCompat.getInsetsController(it, it.decorView)
                .isAppearanceLightStatusBars = !isDarkTheme
        }
    }

    VestaTheme(darkTheme = isDarkTheme, dynamicColor = false) {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        val showBottomBar = currentDestination?.route in bottomNavItems.map { it.route }

        LaunchedEffect(startMedicationId) {
            startMedicationId?.let { id ->
                navController.navigate(Screen.MedicationDetail.createRoute(id)) {
                    popUpTo(navController.graph.startDestinationId) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }

        Scaffold(
            bottomBar = {
                AnimatedVisibility(
                    visible = showBottomBar,
                    enter = slideInVertically(initialOffsetY = { it }),
                    exit = slideOutVertically(targetOffsetY = { it }),
                ) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        bottomNavItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route == item.route
                            } == true

                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Screen.Home.route,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(Screen.Home.route) {
                    HomeScreen(
                        onAddMedication = {
                            navController.navigate(Screen.AddEditMedication.createRoute())
                        },
                        onMedicationClick = { id ->
                            navController.navigate(Screen.MedicationDetail.createRoute(id))
                        },
                    )
                }

                composable(Screen.Medications.route) {
                    MedicationsScreen(
                        onAddMedication = {
                            navController.navigate(Screen.AddEditMedication.createRoute())
                        },
                        onMedicationClick = { id ->
                            navController.navigate(Screen.MedicationDetail.createRoute(id))
                        },
                    )
                }

                composable(
                    route = Screen.AddEditMedication.route,
                    arguments = listOf(
                        navArgument("medicationId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    ),
                ) { backStackEntry ->
                    val medicationId = backStackEntry.arguments?.getLong("medicationId") ?: -1L
                    AddEditMedicationScreen(
                        medicationId = medicationId,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = Screen.MedicationDetail.route,
                    arguments = listOf(
                        navArgument("medicationId") { type = NavType.LongType }
                    ),
                ) { backStackEntry ->
                    val medicationId = backStackEntry.arguments?.getLong("medicationId") ?: return@composable
                    MedicationDetailScreen(
                        medicationId = medicationId,
                        onBack = { navController.popBackStack() },
                        onEdit = { id ->
                            navController.navigate(Screen.AddEditMedication.createRoute(id))
                        },
                    )
                }

                composable(Screen.History.route) {
                    HistoryScreen()
                }

                composable(Screen.Settings.route) {
                    SettingsScreen()
                }
            }
        }
    }
}
