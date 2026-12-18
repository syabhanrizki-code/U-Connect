
package com.uconnect.app.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.uconnect.app.data.repository.SupabaseAuthRepository
import com.uconnect.app.presentation.screens.auth.LoginScreen
import com.uconnect.app.presentation.viewmodel.AuthViewModel
import com.uconnect.app.presentation.viewmodel.AuthViewModelFactory

private object Routes {
    const val LOGIN = "login"
    const val VERIFY_EMAIL = "verify_email"
    const val PENDING = "pending"
    const val BLOCKED = "blocked"
    const val HOME = "home"
    const val ACTIVITY = "activity"
    const val DISCUSSION = "discussion"
    const val PROFILE = "profile"
}

private data class TabItem(
    val route: String,
    val label: String
)

private val mainTabs = listOf(
    TabItem(Routes.HOME, "Beranda"),
    TabItem(Routes.ACTIVITY, "Aktivitas"),
    TabItem(Routes.DISCUSSION, "Diskusi"),
    TabItem(Routes.PROFILE, "Profil")
)

@Composable
fun AppNavHost(
    gate: Gate? = null
) {
    val navController = rememberNavController()

    val authRepository = remember {
        SupabaseAuthRepository()
    }

    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModelFactory(authRepository)
    )

    val uiState = authViewModel.uiState.collectAsStateWithLifecycle()
    val destinationGate = uiState.value.destinationGate

    val startDestination = when (gate) {
        null -> Routes.LOGIN
        Gate.VERIFY_EMAIL -> Routes.VERIFY_EMAIL
        Gate.PENDING -> Routes.PENDING
        Gate.ACTIVE -> Routes.HOME
        Gate.BLOCKED -> Routes.BLOCKED
    }

    LaunchedEffect(destinationGate) {
        val destination = when (destinationGate) {
            Gate.VERIFY_EMAIL -> Routes.VERIFY_EMAIL
            Gate.PENDING -> Routes.PENDING
            Gate.ACTIVE -> Routes.HOME
            Gate.BLOCKED -> Routes.BLOCKED
            null -> null
        }

        if (destination != null) {
            navController.navigate(destination) {
                popUpTo(
                    navController.graph.findStartDestination().id
                ) {
                    inclusive = true
                }
                launchSingleTop = true
            }

            authViewModel.clearDestination()
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Routes.LOGIN) {
            LoginScreen(
                onLogin = { email, password ->
                    authViewModel.login(email, password)
                },
                onRegister = {
                    // Akan disambungkan ke halaman registrasi.
                },
                isLoading = uiState.value.isLoading,
                errorMessage = uiState.value.errorMessage,
                onClearError = {
                    authViewModel.clearError()
                }
            )
        }

        composable(Routes.VERIFY_EMAIL) {
            PlaceholderScreen("Verifikasi Email")
        }

        composable(Routes.PENDING) {
            PlaceholderScreen("Menunggu Persetujuan")
        }

        composable(Routes.BLOCKED) {
            PlaceholderScreen("Akun Dibatasi")
        }

        composable(Routes.HOME) {
            MainTabScreen(
                selectedRoute = Routes.HOME,
                onTabSelected = { route ->
                    navController.navigate(route) {
                        popUpTo(
                            navController.graph.findStartDestination().id
                        ) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }

        composable(Routes.ACTIVITY) {
            MainTabScreen(
                selectedRoute = Routes.ACTIVITY,
                onTabSelected = { route ->
                    navController.navigate(route) {
                        popUpTo(
                            navController.graph.findStartDestination().id
                        ) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }

        composable(Routes.DISCUSSION) {
            MainTabScreen(
                selectedRoute = Routes.DISCUSSION,
                onTabSelected = { route ->
                    navController.navigate(route) {
                        popUpTo(
                            navController.graph.findStartDestination().id
                        ) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }

        composable(Routes.PROFILE) {
            MainTabScreen(
                selectedRoute = Routes.PROFILE,
                onTabSelected = { route ->
                    navController.navigate(route) {
                        popUpTo(
                            navController.graph.findStartDestination().id
                        ) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}

@Composable
private fun MainTabScreen(
    selectedRoute: String,
    onTabSelected: (String) -> Unit
) {
    Scaffold(
        bottomBar = {
            NavigationBar {
                mainTabs.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedRoute == tab.route,
                        onClick = {
                            onTabSelected(tab.route)
                        },
                        icon = {},
                        label = {
                            Text(tab.label)
                        }
                    )
                }
            }
        }
    ) { _ ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = mainTabs.first {
                    it.route == selectedRoute
                }.label
            )
        }
    }
}

@Composable
private fun PlaceholderScreen(
    title: String
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(title)
    }
}
