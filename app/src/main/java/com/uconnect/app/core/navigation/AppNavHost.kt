
package com.uconnect.app.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.uconnect.app.data.repository.SupabaseAuthRepository
import com.uconnect.app.presentation.screens.auth.LoginScreen
import com.uconnect.app.presentation.viewmodel.AuthViewModel
import com.uconnect.app.presentation.viewmodel.AuthViewModelFactory
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()

    val authRepository = remember {
        SupabaseAuthRepository()
    }

    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModelFactory(authRepository)
    )

    val uiState = authViewModel.uiState.collectAsStateWithLifecycle()
    val destinationGate = uiState.value.destinationGate

    // Fungsi logout bersama untuk Profil, Pending, dan Blocked.
    val onLogout: () -> Unit = {
        scope.launch {
            try {
                authRepository.logout()

                navController.navigate(Routes.LOGIN) {
                    popUpTo(navController.graph.id) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            } catch (exception: Exception) {
                // Tetap di halaman saat logout gagal.
            }
        }
    }

    val startDestination = when (gate) {
        null -> Routes.LOGIN
        Gate.VERIFY_EMAIL -> Routes.VERIFY_EMAIL
        Gate.PENDING -> Routes.PENDING
        Gate.ACTIVE -> Routes.HOME
        Gate.BLOCKED -> Routes.BLOCKED
    }

    // Mengarahkan pengguna berdasarkan hasil pemeriksaan Gate.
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
            LogoutStatusScreen(
                title = "Menunggu Persetujuan",
                onLogout = onLogout
            )
        }

        composable(Routes.BLOCKED) {
            LogoutStatusScreen(
                title = "Akun Dibatasi",
                onLogout = onLogout
            )
        }

        composable(Routes.HOME) {
            MainTabScreen(
                selectedRoute = Routes.HOME,
                onTabSelected = { route ->
                    navigateToTab(navController, route)
                }
            )
        }

        composable(Routes.ACTIVITY) {
            MainTabScreen(
                selectedRoute = Routes.ACTIVITY,
                onTabSelected = { route ->
                    navigateToTab(navController, route)
                }
            )
        }

        composable(Routes.DISCUSSION) {
            MainTabScreen(
                selectedRoute = Routes.DISCUSSION,
                onTabSelected = { route ->
                    navigateToTab(navController, route)
                }
            )
        }

        composable(Routes.PROFILE) {
            MainTabScreen(
                selectedRoute = Routes.PROFILE,
                onTabSelected = { route ->
                    navigateToTab(navController, route)
                },
                onLogout = onLogout
            )
        }
    }
}

private fun navigateToTab(
    navController: NavHostController,
    route: String
) {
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

@Composable
private fun MainTabScreen(
    selectedRoute: String,
    onTabSelected: (String) -> Unit,
    onLogout: (() -> Unit)? = null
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
            if (selectedRoute == Routes.PROFILE && onLogout != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Profil")

                    Button(
                        onClick = onLogout
                    ) {
                        Text("Logout")
                    }
                }
            } else {
                Text(
                    text = mainTabs.first {
                        it.route == selectedRoute
                    }.label
                )
            }
        }
    }
}

@Composable
private fun LogoutStatusScreen(
    title: String,
    onLogout: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title)

            Button(
                onClick = onLogout
            ) {
                Text("Logout")
            }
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
