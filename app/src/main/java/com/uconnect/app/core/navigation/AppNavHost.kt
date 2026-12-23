package com.uconnect.app.core.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.uconnect.app.data.repository.DiscussionRepository
import com.uconnect.app.data.repository.HomeRepository
import com.uconnect.app.data.repository.SupabaseAuthRepository
import com.uconnect.app.data.repository.SupabaseProfileRepository
import com.uconnect.app.presentation.screens.auth.LoginScreen
import com.uconnect.app.presentation.screens.auth.RegisterScreen
import com.uconnect.app.presentation.screens.discussion.DiscussionDetailScreen
import com.uconnect.app.presentation.screens.discussion.DiscussionFeedScreen
import com.uconnect.app.presentation.screens.home.HomeScreen
import com.uconnect.app.presentation.screens.profile.ProfileScreen
import com.uconnect.app.presentation.viewmodel.AuthViewModel
import com.uconnect.app.presentation.viewmodel.AuthViewModelFactory
import com.uconnect.app.presentation.viewmodel.DiscussionDetailViewModel
import com.uconnect.app.presentation.viewmodel.DiscussionDetailViewModelFactory
import com.uconnect.app.presentation.viewmodel.DiscussionFeedViewModel
import com.uconnect.app.presentation.viewmodel.DiscussionFeedViewModelFactory
import com.uconnect.app.presentation.viewmodel.HomeViewModel
import com.uconnect.app.presentation.viewmodel.HomeViewModelFactory
import com.uconnect.app.presentation.viewmodel.ProfileViewModel
import com.uconnect.app.presentation.viewmodel.ProfileViewModelFactory
import kotlinx.coroutines.launch

private object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val VERIFY_EMAIL = "verify_email"
    const val PENDING = "pending"
    const val REJECTED = "rejected"
    const val RESTRICTED = "restricted"
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val ACTIVITY = "activity"
    const val DISCUSSION = "discussion"
    const val PROFILE = "profile"
    const val NOTIFICATION = "notification"
    const val ACTIVITY_DETAIL = "activity_detail/{activityId}"
    const val DISCUSSION_DETAIL = "discussion_detail/{postId}"
    const val CREATE_POST = "create_post"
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
fun AppNavHost(gate: Gate? = null) {

    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val authRepository = remember {
        SupabaseAuthRepository()
    }

    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModelFactory(authRepository)
    )

    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()

    // LOGOUT BERSAMA
    val onLogout: () -> Unit = {
        scope.launch {
            try {
                authRepository.logout()
            } catch (exception: Exception) {
                android.util.Log.e(
                    "UCONNECT_AUTH",
                    "Logout gagal: ${exception.javaClass.simpleName}"
                )
            } finally {
                authViewModel.clearDestination()
                authViewModel.clearError()

                navController.navigate(Routes.LOGIN) {
                    popUpTo(navController.graph.id) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            }
        }
    }

    // HALAMAN AWAL BERDASARKAN STATUS AKUN
    val startDestination = when (gate) {
        null -> Routes.LOGIN
        Gate.VERIFY_EMAIL -> Routes.VERIFY_EMAIL
        Gate.PENDING -> Routes.PENDING
        Gate.ACTIVE -> Routes.HOME
        Gate.REJECTED -> Routes.REJECTED
        Gate.RESTRICTED -> Routes.RESTRICTED
    }

    // REFRESH STATUS AKUN SAAT APLIKASI KEMBALI AKTIF
    DisposableEffect(
        lifecycleOwner,
        authViewModel,
        navController
    ) {
        val observer = LifecycleEventObserver { _, event ->

            if (event == Lifecycle.Event.ON_RESUME) {

                val currentRoute =
                    navController.currentDestination?.route

                val isInMainArea = currentRoute in setOf(
                    Routes.HOME,
                    Routes.ACTIVITY,
                    Routes.DISCUSSION,
                    Routes.PROFILE
                )

                val isOnStatusPage = currentRoute in setOf(
                    Routes.VERIFY_EMAIL,
                    Routes.PENDING,
                    Routes.REJECTED,
                    Routes.RESTRICTED
                )

                if (isInMainArea || isOnStatusPage) {
                    authViewModel.refreshAccountGate(
                        shouldNavigateToHome = isOnStatusPage
                    )
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // NAVIGASI BERDASARKAN HASIL LOGIN DAN REFRESH STATUS
    LaunchedEffect(uiState.destinationGate) {

        val destination = when (uiState.destinationGate) {
            Gate.VERIFY_EMAIL -> Routes.VERIFY_EMAIL
            Gate.PENDING -> Routes.PENDING
            Gate.ACTIVE -> Routes.HOME
            Gate.REJECTED -> Routes.REJECTED
            Gate.RESTRICTED -> Routes.RESTRICTED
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

        // LOGIN
        composable(Routes.LOGIN) {
            LoginScreen(
                onLogin = { email, password ->
                    authViewModel.login(email, password)
                },
                onRegister = {
                    authViewModel.clearError()
                    navController.navigate(Routes.REGISTER)
                },
                isLoading = uiState.isLoading,
                errorMessage = uiState.errorMessage,
                onClearError = {
                    authViewModel.clearError()
                }
            )
        }

        // REGISTER
        composable(Routes.REGISTER) {
            RegisterScreen(
                isLoading = uiState.isLoading,
                errorMessage = uiState.errorMessage,
                onRegister = { email, password, confirmPassword ->
                    authViewModel.register(
                        email,
                        password,
                        confirmPassword
                    )
                },
                onBack = {
                    authViewModel.clearError()
                    navController.popBackStack()
                },
                onClearError = {
                    authViewModel.clearError()
                }
            )
        }

        // EMAIL VERIFICATION
        composable(Routes.VERIFY_EMAIL) {
            VerifyEmailScreen(
                message = uiState.successMessage,
                onBackToLogin = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(navController.graph.id) {
                            inclusive = true
                        }
                    }
                }
            )
        }

        // PENDING
        composable(Routes.PENDING) {
            PendingStatusScreen(
                onContinueOnboarding = {
                    navController.navigate(Routes.ONBOARDING)
                },
                onLogout = onLogout
            )
        }

        // REJECTED
        composable(Routes.REJECTED) {
            AccountStatusScreen(
                title = "Verifikasi Ditolak",
                message = "Pengajuan akun kamu belum dapat disetujui. " +
                        "Silakan hubungi administrator untuk informasi lebih lanjut.",
                onLogout = onLogout
            )
        }

        // RESTRICTED
        composable(Routes.RESTRICTED) {
            AccountStatusScreen(
                title = "Akun Dibatasi",
                message = "Akses akun kamu sedang dibatasi. " +
                        "Silakan hubungi administrator.",
                onLogout = onLogout
            )
        }

        // ONBOARDING
        composable(Routes.ONBOARDING) {
            OnboardingPlaceholderScreen(
                onBack = {
                    navController.popBackStack()
                },
                onLogout = onLogout
            )
        }

        // HOME (WP-04 Live)
        composable(Routes.HOME) {
            val homeRepository = remember { HomeRepository() }
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModelFactory(homeRepository)
            )
            val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by homeViewModel.requireStatusGate.collectAsStateWithLifecycle()

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            HomeScreen(
                uiState = homeUiState,
                onNotificationClick = {
                    navController.navigate(Routes.NOTIFICATION)
                },
                onSeeAllActivitiesClick = {
                    navigateToTab(navController, Routes.ACTIVITY)
                },
                onActivityClick = { activityId ->
                    navController.navigate("activity_detail/$activityId")
                },
                onRetryActivities = {
                    homeViewModel.retryActivities()
                },
                onSeeAllDiscussionsClick = {
                    navigateToTab(navController, Routes.DISCUSSION)
                },
                onDiscussionClick = { postId ->
                    navController.navigate("discussion_detail/$postId")
                },
                onRetryDiscussions = {
                    homeViewModel.retryDiscussions()
                },
                onTabSelected = { index ->
                    val destination = when (index) {
                        0 -> Routes.HOME
                        1 -> Routes.ACTIVITY
                        2 -> Routes.DISCUSSION
                        3 -> Routes.PROFILE
                        else -> Routes.HOME
                    }
                    navigateToTab(navController, destination)
                }
            )
        }

        // ACTIVITY
        composable(Routes.ACTIVITY) {
            MainTabScreen(
                selectedRoute = Routes.ACTIVITY,
                onTabSelected = { route ->
                    navigateToTab(navController, route)
                }
            )
        }

        // DISCUSSION (UI-10 Live)
        composable(Routes.DISCUSSION) {
            val discussionRepository = remember { DiscussionRepository() }
            val feedViewModel: DiscussionFeedViewModel = viewModel(
                factory = DiscussionFeedViewModelFactory(discussionRepository)
            )
            val feedUiState by feedViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by feedViewModel.requireStatusGate.collectAsStateWithLifecycle()

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            DiscussionFeedScreen(
                uiState = feedUiState,
                onCategorySelected = { category ->
                    feedViewModel.selectCategory(category)
                },
                onPostClick = { postId ->
                    navController.navigate("discussion_detail/$postId")
                },
                onCreatePostClick = {
                    navController.navigate(Routes.CREATE_POST)
                },
                onRetry = {
                    feedViewModel.refresh()
                },
                onLoadMore = {
                    feedViewModel.loadMore()
                },
                onTabSelected = { index ->
                    val destination = when (index) {
                        0 -> Routes.HOME
                        1 -> Routes.ACTIVITY
                        2 -> Routes.DISCUSSION
                        3 -> Routes.PROFILE
                        else -> Routes.DISCUSSION
                    }
                    navigateToTab(navController, destination)
                }
            )
        }

        // PROFILE - WP02 + WP03
        composable(Routes.PROFILE) {

            val profileRepository = remember {
                SupabaseProfileRepository()
            }

            val profileViewModel: ProfileViewModel = viewModel(
                factory = ProfileViewModelFactory(
                    authRepository,
                    profileRepository
                )
            )

            val profileUiState by
            profileViewModel.uiState.collectAsStateWithLifecycle()

            ProfileScreen(
                uiState = profileUiState,

                onLoad = {
                    profileViewModel.loadMyProfile()
                },

                onSave = { name, faculty, program, cohort, npm ->
                    profileViewModel.saveProfile(
                        name,
                        faculty,
                        program,
                        cohort,
                        npm
                    )
                },

                onUploadPhoto = { photo ->
                    profileViewModel.uploadProfilePhoto(photo)
                },

                onLogout = onLogout,

                onTabSelected = { route ->
                    navigateToTab(navController, route)
                }
            )
        }

        // PLACEHOLDER NOTIFICATION & ACTIVITY DETAIL
        composable(Routes.NOTIFICATION) {
            PlaceholderDetailScreen(
                title = "Notifikasi (UI-13)",
                subtitle = "Menunggu integrasi WP-15",
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.ACTIVITY_DETAIL,
            arguments = listOf(navArgument("activityId") { type = NavType.StringType })
        ) { backStackEntry ->
            val activityId = backStackEntry.arguments?.getString("activityId").orEmpty()
            PlaceholderDetailScreen(
                title = "Detail Aktivitas (UI-06)",
                subtitle = "ID: $activityId",
                onBack = { navController.popBackStack() }
            )
        }

        // DISCUSSION DETAIL (UI-11 Live)
        composable(
            route = Routes.DISCUSSION_DETAIL,
            arguments = listOf(navArgument("postId") { type = NavType.StringType })
        ) { backStackEntry ->
            val postId = backStackEntry.arguments?.getString("postId").orEmpty()
            val discussionRepository = remember { DiscussionRepository() }
            val detailViewModel: DiscussionDetailViewModel = viewModel(
                factory = DiscussionDetailViewModelFactory(postId, discussionRepository)
            )
            val detailUiState by detailViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by detailViewModel.requireStatusGate.collectAsStateWithLifecycle()

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            DiscussionDetailScreen(
                uiState = detailUiState,
                onBack = { navController.popBackStack() },
                onRetry = { detailViewModel.loadDetail() },
                onLoadMoreComments = { detailViewModel.loadMoreComments() }
            )
        }

        composable(Routes.CREATE_POST) {
            PlaceholderDetailScreen(
                title = "Buat Diskusi (UI-12)",
                subtitle = "Menunggu integrasi WP-11",
                onBack = { navController.popBackStack() }
            )
        }
    }
}

// NAVIGASI ANTAR TAB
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

// VERIFY EMAIL SCREEN
@Composable
private fun VerifyEmailScreen(
    message: String?,
    onBackToLogin: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Verifikasi Email",
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                message ?: "Silakan periksa email dan lakukan konfirmasi akun."
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(onClick = onBackToLogin) {
                Text("Kembali ke Login")
            }
        }
    }
}

// PENDING STATUS SCREEN
@Composable
private fun PendingStatusScreen(
    onContinueOnboarding: () -> Unit,
    onLogout: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Menunggu Persetujuan",
                style = MaterialTheme.typography.headlineSmall
            )

            Text(
                "Akun kamu sedang menunggu pemeriksaan administrator."
            )

            Button(
                onClick = onContinueOnboarding,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Lanjutkan Onboarding")
            }

            TextButton(onClick = onLogout) {
                Text("Keluar")
            }
        }
    }
}

// ACCOUNT STATUS SCREEN
@Composable
private fun AccountStatusScreen(
    title: String,
    message: String,
    onLogout: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall
            )

            Text(message)

            Button(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Keluar")
            }
        }
    }
}

// ONBOARDING PLACEHOLDER
@Composable
private fun OnboardingPlaceholderScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Onboarding",
                style = MaterialTheme.typography.headlineSmall
            )

            Text(
                "Halaman ini masih sementara. " +
                        "Menunggu integrasi UI-15 dari tim."
            )

            Button(onClick = onBack) {
                Text("Kembali")
            }

            TextButton(onClick = onLogout) {
                Text("Keluar")
            }
        }
    }
}

// PLACEHOLDER DETAIL / NOTIFICATION
@Composable
private fun PlaceholderDetailScreen(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = onBack) {
                Text("Kembali")
            }
        }
    }
}

// MAIN TAB SCREEN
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
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            if (selectedRoute == Routes.PROFILE && onLogout != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Profil")

                    Button(onClick = onLogout) {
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