package com.uconnect.app.core.navigation

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uconnect.app.R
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
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.uconnect.app.core.components.ActivityPosterCache
import com.uconnect.app.core.components.AvatarPhotoCache
import com.uconnect.app.core.notifications.UConnectLocalNotifier
import com.uconnect.app.core.notifications.UConnectNotificationMonitor
import com.uconnect.app.data.repository.DiscussionRepository
import com.uconnect.app.data.repository.HomeRepository
import com.uconnect.app.data.repository.SupabaseActivityRepository
import com.uconnect.app.data.repository.SupabaseAuthRepository
import com.uconnect.app.data.repository.SupabaseProfileRepository
import com.uconnect.app.presentation.screens.activity.ActivityDetailScreen
import com.uconnect.app.presentation.screens.activity.ActivityDiscoveryScreen
import com.uconnect.app.presentation.screens.activity.ActivityFormScreen
import com.uconnect.app.presentation.screens.activity.ActivityParticipantsScreen
import com.uconnect.app.presentation.screens.activity.MyActivitiesScreen
import com.uconnect.app.presentation.screens.auth.LoginScreen
import com.uconnect.app.presentation.screens.auth.RegisterScreen
import com.uconnect.app.presentation.screens.auth.WelcomeOnboardingScreen
import com.uconnect.app.presentation.screens.discussion.CreateEditPostScreen
import com.uconnect.app.presentation.screens.discussion.DiscussionDetailScreen
import com.uconnect.app.presentation.screens.discussion.DiscussionDetailUiState
import com.uconnect.app.presentation.screens.discussion.DiscussionFeedScreen
import com.uconnect.app.presentation.screens.home.HomeScreen
import com.uconnect.app.presentation.screens.profile.ProfileInfoScreen
import com.uconnect.app.presentation.screens.profile.ProfileOnboardingScreen
import com.uconnect.app.presentation.screens.profile.ProfileScreen
import com.uconnect.app.presentation.viewmodel.ActivityDetailViewModel
import com.uconnect.app.presentation.viewmodel.ActivityDetailViewModelFactory
import com.uconnect.app.presentation.viewmodel.ActivityDiscoveryViewModel
import com.uconnect.app.presentation.viewmodel.ActivityDiscoveryViewModelFactory
import com.uconnect.app.presentation.viewmodel.ActivityFormMode
import com.uconnect.app.presentation.viewmodel.ActivityFormViewModel
import com.uconnect.app.presentation.viewmodel.ActivityFormViewModelFactory
import com.uconnect.app.presentation.viewmodel.ActivityParticipantsViewModel
import com.uconnect.app.presentation.viewmodel.ActivityParticipantsViewModelFactory
import com.uconnect.app.presentation.viewmodel.MyActivitiesViewModel
import com.uconnect.app.presentation.viewmodel.MyActivitiesViewModelFactory
import com.uconnect.app.presentation.viewmodel.AuthViewModel
import com.uconnect.app.presentation.viewmodel.AuthViewModelFactory
import com.uconnect.app.presentation.viewmodel.DiscussionDetailViewModel
import com.uconnect.app.presentation.viewmodel.DiscussionDetailViewModelFactory
import com.uconnect.app.presentation.viewmodel.DiscussionFeedViewModel
import com.uconnect.app.presentation.viewmodel.DiscussionFeedViewModelFactory
import com.uconnect.app.presentation.viewmodel.HomeViewModel
import com.uconnect.app.presentation.viewmodel.HomeViewModelFactory
import com.uconnect.app.presentation.viewmodel.PostEditorViewModel
import com.uconnect.app.presentation.viewmodel.PostEditorViewModelFactory
import com.uconnect.app.presentation.viewmodel.ProfileDiscussionsViewModel
import com.uconnect.app.presentation.viewmodel.ProfileDiscussionsViewModelFactory
import com.uconnect.app.presentation.viewmodel.ProfileViewModel
import com.uconnect.app.presentation.viewmodel.ProfileViewModelFactory
import com.uconnect.app.data.repository.NotificationRepository
import com.uconnect.app.presentation.screens.notification.NotificationCenterScreen
import com.uconnect.app.presentation.screens.notification.NotificationNavigationTarget
import com.uconnect.app.presentation.viewmodel.NotificationViewModel
import com.uconnect.app.presentation.viewmodel.NotificationViewModelFactory
import kotlinx.coroutines.launch

private object Routes {
    const val WELCOME = "welcome"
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
    const val PROFILE_INFO = "profile_info"
    const val NOTIFICATION = "notification"
    const val ACTIVITY_DETAIL = "activity_detail/{activityId}"
    const val ACTIVITY_PARTICIPANTS = "activity_participants/{activityId}"
    const val MY_ACTIVITIES = "my_activities"
    const val CREATE_ACTIVITY = "create_activity"
    const val EDIT_ACTIVITY = "edit_activity/{activityId}"
    const val DISCUSSION_DETAIL = "discussion_detail/{postId}"
    const val CREATE_POST = "create_post"
    const val EDIT_POST = "edit_post/{postId}"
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
    val context = LocalContext.current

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
                AvatarPhotoCache.clear()
                ActivityPosterCache.clear()
                UConnectLocalNotifier.clearSeenNotifications(context)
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

    val welcomePrefs = remember(context) {
        context.getSharedPreferences("uconnect_onboarding", Context.MODE_PRIVATE)
    }
    val hasSeenWelcome = remember(welcomePrefs) {
        welcomePrefs.getBoolean("welcome_seen", false)
    }

    // HALAMAN AWAL BERDASARKAN STATUS AKUN
    val startDestination = when (gate) {
        null -> if (hasSeenWelcome) Routes.LOGIN else Routes.WELCOME
        Gate.VERIFY_EMAIL -> Routes.VERIFY_EMAIL
        Gate.PENDING -> Routes.ONBOARDING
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

    // NAVIGASI BERDASARKAN HASIL LOGIN
    LaunchedEffect(uiState.destinationGate) {

        val destination = when (uiState.destinationGate) {
            Gate.VERIFY_EMAIL -> Routes.VERIFY_EMAIL
            Gate.PENDING -> Routes.ONBOARDING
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

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isActiveSession = currentRoute != null && currentRoute !in setOf(
        Routes.WELCOME,
        Routes.LOGIN,
        Routes.REGISTER,
        Routes.VERIFY_EMAIL,
        Routes.PENDING,
        Routes.REJECTED,
        Routes.RESTRICTED,
        Routes.ONBOARDING
    )

    UConnectNotificationMonitor(isActiveSession = isActiveSession)

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {

        // WELCOME ONBOARDING (Perkenalan U-Connect sebelum Login)
        composable(Routes.WELCOME) {
            WelcomeOnboardingScreen(
                onFinish = {
                    welcomePrefs.edit().putBoolean("welcome_seen", true).apply()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.WELCOME) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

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

        // ONBOARDING (Lengkapi Profil untuk akun pending -> otomatis masuk Beranda saat active)
        composable(Routes.ONBOARDING) {
            val profileRepository = remember {
                SupabaseProfileRepository()
            }
            val profileViewModel: ProfileViewModel = viewModel(
                factory = ProfileViewModelFactory(
                    authRepository,
                    profileRepository
                )
            )
            val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(profileUiState.me?.status) {
                if (profileUiState.me?.status.equals("active", ignoreCase = true)) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            }

            ProfileOnboardingScreen(
                uiState = profileUiState,
                onLoad = { profileViewModel.loadMyProfile() },
                onSave = { name, faculty, program, cohort, npm ->
                    profileViewModel.saveProfile(
                        name = name,
                        faculty = faculty,
                        program = program,
                        cohort = cohort,
                        npm = npm
                    )
                },
                onBack = if (navController.previousBackStackEntry != null) {
                    { navController.popBackStack() }
                } else {
                    null
                },
                onLogout = onLogout
            )
        }

        // HOME (WP-04 Live)
        composable(Routes.HOME) { backStackEntry ->
            val homeRepository = remember { HomeRepository() }
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModelFactory(homeRepository)
            )
            val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by homeViewModel.requireStatusGate.collectAsStateWithLifecycle()
            val shouldRefreshHome by backStackEntry.savedStateHandle
                .getStateFlow("forum_refresh", false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(shouldRefreshHome) {
                if (shouldRefreshHome) {
                    homeViewModel.loadHome()
                    backStackEntry.savedStateHandle["forum_refresh"] = false
                }
            }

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
                onRefresh = {
                    homeViewModel.loadHome()
                },
                onCreateDiscussionClick = {
                    navController.navigate(Routes.CREATE_POST)
                },
                onCreateActivityClick = {
                    navController.navigate(Routes.CREATE_ACTIVITY)
                },
                onLikeDiscussionClick = { postId ->
                    homeViewModel.toggleDiscussionLike(postId)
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

        // ACTIVITY DISCOVERY (UI-05 - WP-05)
        composable(Routes.ACTIVITY) { backStackEntry ->
            val activityRepository = remember { SupabaseActivityRepository() }
            val discoveryViewModel: ActivityDiscoveryViewModel = viewModel(
                factory = ActivityDiscoveryViewModelFactory(
                    authRepository = authRepository,
                    activityRepository = activityRepository
                )
            )
            val discoveryUiState by discoveryViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by discoveryViewModel.requireStatusGate.collectAsStateWithLifecycle()
            val shouldRefreshActivities by backStackEntry.savedStateHandle
                .getStateFlow("activity_refresh", false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(shouldRefreshActivities) {
                if (shouldRefreshActivities) {
                    discoveryViewModel.refresh()
                    backStackEntry.savedStateHandle["activity_refresh"] = false
                }
            }

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            ActivityDiscoveryScreen(
                uiState = discoveryUiState,
                onQueryChange = discoveryViewModel::onQueryChange,
                onSearchSubmit = discoveryViewModel::onSearchSubmit,
                onTypeSelected = discoveryViewModel::onTypeSelected,
                onCategorySelected = discoveryViewModel::onCategorySelected,
                onResetFilters = discoveryViewModel::onResetFilters,
                onRetry = discoveryViewModel::refresh,
                onLoadMore = discoveryViewModel::loadMore,
                onActivityClick = { activityId ->
                    navController.navigate("activity_detail/$activityId")
                },
                onCreateClick = {
                    navController.navigate(Routes.CREATE_ACTIVITY)
                },
                onTabSelected = { index ->
                    val destination = when (index) {
                        0 -> Routes.HOME
                        1 -> Routes.ACTIVITY
                        2 -> Routes.DISCUSSION
                        3 -> Routes.PROFILE
                        else -> Routes.ACTIVITY
                    }
                    navigateToTab(navController, destination)
                }
            )
        }

        // DISCUSSION (UI-10 Live)
        composable(Routes.DISCUSSION) { backStackEntry ->
            val discussionRepository = remember { DiscussionRepository() }
            val feedViewModel: DiscussionFeedViewModel = viewModel(
                factory = DiscussionFeedViewModelFactory(discussionRepository)
            )
            val feedUiState by feedViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by feedViewModel.requireStatusGate.collectAsStateWithLifecycle()
            val shouldRefreshForum by backStackEntry.savedStateHandle
                .getStateFlow("forum_refresh", false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(shouldRefreshForum) {
                if (shouldRefreshForum) {
                    feedViewModel.refresh()
                    backStackEntry.savedStateHandle["forum_refresh"] = false
                }
            }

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
                onLikeClick = { postId ->
                    feedViewModel.toggleLike(postId)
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

        // PROFILE - WP02 + WP03 + Embedded Aktivitas & Diskusi Saya
        composable(Routes.PROFILE) { backStackEntry ->
            val profileRepository = remember { SupabaseProfileRepository() }
            val activityRepository = remember { SupabaseActivityRepository() }
            val discussionRepository = remember { DiscussionRepository() }

            val profileViewModel: ProfileViewModel = viewModel(
                factory = ProfileViewModelFactory(
                    authRepository,
                    profileRepository
                )
            )
            val myActivitiesViewModel: MyActivitiesViewModel = viewModel(
                factory = MyActivitiesViewModelFactory(
                    authRepository = authRepository,
                    activityRepository = activityRepository
                )
            )
            val profileDiscussionsViewModel: ProfileDiscussionsViewModel = viewModel(
                factory = ProfileDiscussionsViewModelFactory(discussionRepository)
            )

            val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
            val myActivitiesUiState by myActivitiesViewModel.uiState.collectAsStateWithLifecycle()
            val myDiscussionsUiState by profileDiscussionsViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by myActivitiesViewModel.requireStatusGate.collectAsStateWithLifecycle()

            val shouldRefreshProfile by backStackEntry.savedStateHandle
                .getStateFlow("profile_refresh", false)
                .collectAsStateWithLifecycle()
            val shouldRefreshMyActivities by backStackEntry.savedStateHandle
                .getStateFlow("my_activities_refresh", false)
                .collectAsStateWithLifecycle()
            val shouldRefreshMyDiscussions by backStackEntry.savedStateHandle
                .getStateFlow("my_discussions_refresh", false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(shouldRefreshProfile) {
                if (shouldRefreshProfile) {
                    profileViewModel.loadMyProfile()
                    backStackEntry.savedStateHandle["profile_refresh"] = false
                }
            }

            LaunchedEffect(shouldRefreshMyActivities) {
                if (shouldRefreshMyActivities) {
                    myActivitiesViewModel.refresh()
                    backStackEntry.savedStateHandle["my_activities_refresh"] = false
                }
            }

            LaunchedEffect(shouldRefreshMyDiscussions) {
                if (shouldRefreshMyDiscussions) {
                    profileDiscussionsViewModel.refresh()
                    backStackEntry.savedStateHandle["my_discussions_refresh"] = false
                }
            }

            LaunchedEffect(requireGate) {
                if (requireGate) onLogout()
            }

            ProfileScreen(
                uiState = profileUiState,
                myActivitiesUiState = myActivitiesUiState,
                myDiscussionsUiState = myDiscussionsUiState,
                onLoad = { profileViewModel.loadMyProfile() },
                onEditProfileClick = { navController.navigate(Routes.PROFILE_INFO) },
                onActivityTabSelected = myActivitiesViewModel::selectTab,
                onRetryActivities = myActivitiesViewModel::refresh,
                onLoadMoreActivities = myActivitiesViewModel::loadMore,
                onActivityClick = { id -> navController.navigate("activity_detail/$id") },
                onRetryDiscussions = profileDiscussionsViewModel::refresh,
                onDiscussionClick = { postId -> navController.navigate("discussion_detail/$postId") },
                onLikeDiscussionClick = profileDiscussionsViewModel::toggleLike,
                onLogout = onLogout,
                onTabSelected = { route -> navigateToTab(navController, route) }
            )
        }

        // PROFILE INFO & EDIT (Informasi Profil + Ganti Foto)
        composable(Routes.PROFILE_INFO) {
            val profileRepository = remember { SupabaseProfileRepository() }
            val profileViewModel: ProfileViewModel = viewModel(
                factory = ProfileViewModelFactory(
                    authRepository,
                    profileRepository
                )
            )
            val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()

            ProfileInfoScreen(
                uiState = profileUiState,
                onLoad = { profileViewModel.loadMyProfile() },
                onSave = { name, faculty, program, cohort, npm ->
                    profileViewModel.saveProfile(name, faculty, program, cohort, npm)
                },
                onUploadPhoto = { photo ->
                    profileViewModel.uploadProfilePhoto(photo)
                },
                onBack = {
                    runCatching {
                        navController.getBackStackEntry(Routes.PROFILE)
                            .savedStateHandle["profile_refresh"] = true
                    }
                    navController.popBackStack()
                }
            )
        }

        // NOTIFICATION CENTER (UI-13 - WP-15)
        composable(Routes.NOTIFICATION) {
            val notificationRepository = remember { NotificationRepository() }
            val notificationViewModel: NotificationViewModel = viewModel(
                factory = NotificationViewModelFactory(notificationRepository)
            )
            val notificationUiState by notificationViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by notificationViewModel.requireStatusGate.collectAsStateWithLifecycle()

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            LaunchedEffect(notificationUiState.navigationTarget) {
                when (val target = notificationUiState.navigationTarget) {
                    is NotificationNavigationTarget.PostDetail -> {
                        notificationViewModel.consumeNavigationTarget()
                        navController.navigate("discussion_detail/${target.postId}")
                    }
                    is NotificationNavigationTarget.ActivityDetail -> {
                        notificationViewModel.consumeNavigationTarget()
                        navController.navigate("activity_detail/${target.activityId}")
                    }
                    null -> Unit
                }
            }

            DisposableEffect(Unit) {
                onDispose {
                    runCatching {
                        navController.getBackStackEntry(Routes.HOME)
                            .savedStateHandle["forum_refresh"] = true
                    }
                }
            }

            NotificationCenterScreen(
                uiState = notificationUiState,
                onBack = { navController.popBackStack() },
                onRefresh = { notificationViewModel.loadNotifications() },
                onLoadMore = { notificationViewModel.loadMore() },
                onNotificationClick = { notificationViewModel.onNotificationClick(it) },
                onDismissSnackbar = { notificationViewModel.clearSnackbar() }
            )
        }

        // ACTIVITY DETAIL (UI-06 - WP-07)
        composable(
            route = Routes.ACTIVITY_DETAIL,
            arguments = listOf(navArgument("activityId") { type = NavType.StringType })
        ) { backStackEntry ->
            val activityId = backStackEntry.arguments?.getString("activityId").orEmpty()
            val activityRepository = remember { SupabaseActivityRepository() }
            val profileRepository = remember { SupabaseProfileRepository() }
            val detailViewModel: ActivityDetailViewModel = viewModel(
                factory = ActivityDetailViewModelFactory(
                    activityId = activityId,
                    authRepository = authRepository,
                    activityRepository = activityRepository,
                    profileRepository = profileRepository
                )
            )
            val detailUiState by detailViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by detailViewModel.requireStatusGate.collectAsStateWithLifecycle()
            val shouldRefreshDetail by backStackEntry.savedStateHandle
                .getStateFlow("activity_detail_refresh", false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(shouldRefreshDetail) {
                if (shouldRefreshDetail) {
                    detailViewModel.loadDetail()
                    backStackEntry.savedStateHandle["activity_detail_refresh"] = false
                }
            }

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            DisposableEffect(detailViewModel) {
                onDispose {
                    if (detailViewModel.hasActivityMutated()) {
                        runCatching {
                            navController.getBackStackEntry(Routes.HOME)
                                .savedStateHandle["forum_refresh"] = true
                        }
                        runCatching {
                            navController.getBackStackEntry(Routes.ACTIVITY)
                                .savedStateHandle["activity_refresh"] = true
                        }
                        runCatching {
                            navController.getBackStackEntry(Routes.MY_ACTIVITIES)
                                .savedStateHandle["my_activities_refresh"] = true
                        }
                        runCatching {
                            navController.getBackStackEntry(Routes.PROFILE)
                                .savedStateHandle["my_activities_refresh"] = true
                        }
                    }
                }
            }

            ActivityDetailScreen(
                uiState = detailUiState,
                onBack = { navController.popBackStack() },
                onRetry = detailViewModel::loadDetail,
                onEditClick = { id ->
                    navController.navigate("edit_activity/$id")
                },
                onConfirmCancel = detailViewModel::cancelActivity,
                onDismissCancelError = detailViewModel::clearCancelError,
                onJoinClick = detailViewModel::joinActivity,
                onLeaveClick = detailViewModel::leaveActivity,
                onDismissParticipationError = detailViewModel::clearParticipationError,
                onViewParticipantsClick = { id ->
                    navController.navigate("activity_participants/$id")
                }
            )
        }

        // PARTICIPANT LIST (UI-08 - WP-09)
        composable(
            route = Routes.ACTIVITY_PARTICIPANTS,
            arguments = listOf(navArgument("activityId") { type = NavType.StringType })
        ) { backStackEntry ->
            val activityId = backStackEntry.arguments?.getString("activityId").orEmpty()
            val activityRepository = remember { SupabaseActivityRepository() }
            val participantsViewModel: ActivityParticipantsViewModel = viewModel(
                factory = ActivityParticipantsViewModelFactory(
                    activityId = activityId,
                    authRepository = authRepository,
                    activityRepository = activityRepository
                )
            )
            val participantsUiState by participantsViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by participantsViewModel.requireStatusGate.collectAsStateWithLifecycle()

            LaunchedEffect(requireGate) {
                if (requireGate) onLogout()
            }

            ActivityParticipantsScreen(
                uiState = participantsUiState,
                onBack = { navController.popBackStack() },
                onRetry = participantsViewModel::refresh,
                onLoadMore = participantsViewModel::loadMore
            )
        }

        // MY ACTIVITIES (UI-09 - WP-09)
        composable(Routes.MY_ACTIVITIES) { backStackEntry ->
            val activityRepository = remember { SupabaseActivityRepository() }
            val myActivitiesViewModel: MyActivitiesViewModel = viewModel(
                factory = MyActivitiesViewModelFactory(
                    authRepository = authRepository,
                    activityRepository = activityRepository
                )
            )
            val myUiState by myActivitiesViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by myActivitiesViewModel.requireStatusGate.collectAsStateWithLifecycle()
            val shouldRefresh by backStackEntry.savedStateHandle
                .getStateFlow("my_activities_refresh", false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(shouldRefresh) {
                if (shouldRefresh) {
                    myActivitiesViewModel.refresh()
                    backStackEntry.savedStateHandle["my_activities_refresh"] = false
                }
            }

            LaunchedEffect(requireGate) {
                if (requireGate) onLogout()
            }

            MyActivitiesScreen(
                uiState = myUiState,
                onBack = { navController.popBackStack() },
                onTabSelected = myActivitiesViewModel::selectTab,
                onRetry = myActivitiesViewModel::refresh,
                onLoadMore = myActivitiesViewModel::loadMore,
                onActivityClick = { id ->
                    navController.navigate("activity_detail/$id")
                }
            )
        }

        // CREATE ACTIVITY (UI-07 - WP-06)
        composable(Routes.CREATE_ACTIVITY) {
            val activityRepository = remember { SupabaseActivityRepository() }
            val formViewModel: ActivityFormViewModel = viewModel(
                factory = ActivityFormViewModelFactory(
                    mode = ActivityFormMode.CREATE,
                    activityId = null,
                    authRepository = authRepository,
                    activityRepository = activityRepository
                )
            )
            val formUiState by formViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by formViewModel.requireStatusGate.collectAsStateWithLifecycle()

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            LaunchedEffect(formUiState.savedActivityId) {
                val createdId = formUiState.savedActivityId
                if (createdId != null) {
                    runCatching {
                        navController.getBackStackEntry(Routes.ACTIVITY)
                            .savedStateHandle["activity_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.HOME)
                            .savedStateHandle["forum_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.PROFILE)
                            .savedStateHandle["my_activities_refresh"] = true
                    }
                    navController.navigate("activity_detail/$createdId") {
                        popUpTo(Routes.CREATE_ACTIVITY) { inclusive = true }
                    }
                }
            }

            ActivityFormScreen(
                uiState = formUiState,
                onTitleChange = formViewModel::onTitleChange,
                onDescriptionChange = formViewModel::onDescriptionChange,
                onLocationChange = formViewModel::onLocationChange,
                onTypeSelected = formViewModel::onTypeSelected,
                onCategorySelected = formViewModel::onCategorySelected,
                onStartDateChange = formViewModel::onStartDateChange,
                onStartTimeChange = formViewModel::onStartTimeChange,
                onEndDateChange = formViewModel::onEndDateChange,
                onEndTimeChange = formViewModel::onEndTimeChange,
                onPosterSelected = formViewModel::onPosterSelected,
                onPosterRemoved = formViewModel::onPosterRemoved,
                onSubmit = formViewModel::submitToRepository,
                onBack = { navController.popBackStack() }
            )
        }

        // EDIT ACTIVITY (UI-07 - WP-06)
        composable(
            route = Routes.EDIT_ACTIVITY,
            arguments = listOf(navArgument("activityId") { type = NavType.StringType })
        ) { backStackEntry ->
            val activityId = backStackEntry.arguments?.getString("activityId").orEmpty()
            val activityRepository = remember { SupabaseActivityRepository() }
            val formViewModel: ActivityFormViewModel = viewModel(
                factory = ActivityFormViewModelFactory(
                    mode = ActivityFormMode.EDIT,
                    activityId = activityId,
                    authRepository = authRepository,
                    activityRepository = activityRepository
                )
            )
            val formUiState by formViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by formViewModel.requireStatusGate.collectAsStateWithLifecycle()

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            LaunchedEffect(formUiState.savedActivityId) {
                if (formUiState.savedActivityId != null) {
                    runCatching {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set("activity_detail_refresh", true)
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.HOME)
                            .savedStateHandle["forum_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.ACTIVITY)
                            .savedStateHandle["activity_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.PROFILE)
                            .savedStateHandle["my_activities_refresh"] = true
                    }
                    navController.popBackStack()
                }
            }

            ActivityFormScreen(
                uiState = formUiState,
                onTitleChange = formViewModel::onTitleChange,
                onDescriptionChange = formViewModel::onDescriptionChange,
                onLocationChange = formViewModel::onLocationChange,
                onTypeSelected = formViewModel::onTypeSelected,
                onCategorySelected = formViewModel::onCategorySelected,
                onStartDateChange = formViewModel::onStartDateChange,
                onStartTimeChange = formViewModel::onStartTimeChange,
                onEndDateChange = formViewModel::onEndDateChange,
                onEndTimeChange = formViewModel::onEndTimeChange,
                onPosterSelected = formViewModel::onPosterSelected,
                onPosterRemoved = formViewModel::onPosterRemoved,
                onSubmit = formViewModel::submitToRepository,
                onBack = { navController.popBackStack() }
            )
        }

        // DISCUSSION DETAIL (UI-11 Live + Delete Post WP-11)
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
            val shouldRefreshDetail by backStackEntry.savedStateHandle
                .getStateFlow("post_detail_refresh", false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(shouldRefreshDetail) {
                if (shouldRefreshDetail) {
                    detailViewModel.loadDetail()
                    backStackEntry.savedStateHandle["post_detail_refresh"] = false
                }
            }

            val isPostDeleted = (detailUiState as? DiscussionDetailUiState.Loaded)?.isPostDeleted == true
            LaunchedEffect(isPostDeleted) {
                if (isPostDeleted) {
                    runCatching {
                        navController.getBackStackEntry(Routes.DISCUSSION)
                            .savedStateHandle["forum_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.HOME)
                            .savedStateHandle["forum_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.ACTIVITY)
                            .savedStateHandle["activity_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.PROFILE)
                            .savedStateHandle["my_activities_refresh"] = true
                    }
                    navController.popBackStack()
                }
            }

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }
            DisposableEffect(detailViewModel) {
                onDispose {
                    if (detailViewModel.hasCommentMutated()) {
                        runCatching {
                            navController.getBackStackEntry(Routes.DISCUSSION)
                                .savedStateHandle["forum_refresh"] = true
                        }
                        runCatching {
                            navController.getBackStackEntry(Routes.HOME)
                                .savedStateHandle["forum_refresh"] = true
                        }
                        runCatching {
                            navController.getBackStackEntry(Routes.PROFILE)
                                .savedStateHandle["my_discussions_refresh"] = true
                        }
                    }
                }
            }

            DiscussionDetailScreen(
                uiState = detailUiState,
                onBack = { navController.popBackStack() },
                onRetry = { detailViewModel.loadDetail() },
                onLoadMoreComments = { detailViewModel.loadMoreComments() },
                onEditPostClick = { id ->
                    navController.navigate("edit_post/$id")
                },
                onConfirmDeletePost = {
                    detailViewModel.deletePost()
                },
                onDismissDeleteError = {
                    detailViewModel.clearDeleteError()
                },
                onReportPostClick = {
                    detailViewModel.openReportPost()
                },
                onCommentDraftChange = { detailViewModel.updateCommentDraft(it) },
                onSubmitComment = { detailViewModel.submitComment() },
                onConfirmDeleteComment = { detailViewModel.deleteComment(it) },
                onDismissCommentActionMessage = { detailViewModel.clearCommentActionMessage() },
                onReportCommentClick = { commentId ->
                    detailViewModel.openReportComment(commentId)
                },
                onReportReasonChange = { detailViewModel.updateReportReason(it) },
                onSubmitReport = { detailViewModel.submitReport() },
                onDismissReportSheet = { detailViewModel.dismissReportSheet() },
                onToggleLike = { detailViewModel.toggleLike() }
            )
        }

        // CREATE POST (UI-12 Create Mode - WP-11)
        composable(Routes.CREATE_POST) {
            val discussionRepository = remember { DiscussionRepository() }
            val editorViewModel: PostEditorViewModel = viewModel(
                factory = PostEditorViewModelFactory(postId = null, repository = discussionRepository)
            )
            val editorUiState by editorViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by editorViewModel.requireStatusGate.collectAsStateWithLifecycle()

            LaunchedEffect(editorUiState.savedPostId) {
                val createdId = editorUiState.savedPostId
                if (createdId != null) {
                    runCatching {
                        navController.getBackStackEntry(Routes.DISCUSSION)
                            .savedStateHandle["forum_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.HOME)
                            .savedStateHandle["forum_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.PROFILE)
                            .savedStateHandle["my_discussions_refresh"] = true
                    }
                    navController.navigate("discussion_detail/$createdId") {
                        popUpTo(Routes.CREATE_POST) { inclusive = true }
                    }
                }
            }

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            CreateEditPostScreen(
                uiState = editorUiState,
                onCategorySelected = { editorViewModel.selectCategory(it) },
                onTitleChange = { editorViewModel.updateTitle(it) },
                onBodyChange = { editorViewModel.updateBody(it) },
                onSubmit = { editorViewModel.submit() },
                onRetryLoad = {},
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // EDIT POST (UI-12 Edit Mode - WP-11)
        composable(
            route = Routes.EDIT_POST,
            arguments = listOf(navArgument("postId") { type = NavType.StringType })
        ) { backStackEntry ->
            val postId = backStackEntry.arguments?.getString("postId").orEmpty()
            val discussionRepository = remember { DiscussionRepository() }
            val editorViewModel: PostEditorViewModel = viewModel(
                factory = PostEditorViewModelFactory(postId = postId, repository = discussionRepository)
            )
            val editorUiState by editorViewModel.uiState.collectAsStateWithLifecycle()
            val requireGate by editorViewModel.requireStatusGate.collectAsStateWithLifecycle()

            LaunchedEffect(editorUiState.savedPostId) {
                if (editorUiState.savedPostId != null) {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("post_detail_refresh", true)
                    runCatching {
                        navController.getBackStackEntry(Routes.DISCUSSION)
                            .savedStateHandle["forum_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.HOME)
                            .savedStateHandle["forum_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.ACTIVITY)
                            .savedStateHandle["activity_refresh"] = true
                    }
                    runCatching {
                        navController.getBackStackEntry(Routes.PROFILE)
                            .savedStateHandle["my_activities_refresh"] = true
                    }
                    navController.popBackStack()
                }
            }

            LaunchedEffect(requireGate) {
                if (requireGate) {
                    onLogout()
                }
            }

            CreateEditPostScreen(
                uiState = editorUiState,
                onCategorySelected = { editorViewModel.selectCategory(it) },
                onTitleChange = { editorViewModel.updateTitle(it) },
                onBodyChange = { editorViewModel.updateBody(it) },
                onSubmit = { editorViewModel.submit() },
                onRetryLoad = { editorViewModel.loadPostForEdit() },
                onNavigateBack = { navController.popBackStack() }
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
    val context = LocalContext.current
    var emailAppHint by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF0FDF4))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.uconnect_logo_mark),
                contentDescription = "Logo U-Connect",
                modifier = Modifier.size(64.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFB7D3C4))
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD1FAE5)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = "Verifikasi Email",
                            tint = Color(0xFF047857),
                            modifier = Modifier.size(44.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFD1FAE5)
                    ) {
                        Text(
                            text = "Langkah 1 dari 2 • Cek Kotak Masuk",
                            color = Color(0xFF047857),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    Text(
                        text = "Verifikasi Email Kamu",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F291E),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = message ?: "Kami sudah mengirim tautan verifikasi ke email kamu. Konfirmasi dulu untuk melanjutkan ke pengisian profil.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF46534D),
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF0FDF4),
                        border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "1. Buka kotak masuk email (cek juga folder Spam).",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF0F291E)
                            )
                            Text(
                                text = "2. Klik tautan konfirmasi dari U-Connect / Supabase Auth.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF0F291E)
                            )
                            Text(
                                text = "3. Kembali ke sini lalu masuk untuk melengkapi profil.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF0F291E)
                            )
                        }
                    }

                    emailAppHint?.let { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            val opened = runCatching {
                                val intent = Intent(Intent.ACTION_MAIN).apply {
                                    addCategory(Intent.CATEGORY_APP_EMAIL)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                                true
                            }.getOrDefault(false)
                            emailAppHint = if (opened) null else "Buka aplikasi email kamu secara manual untuk mengecek kotak masuk."
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Buka Aplikasi Email",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = onBackToLogin,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Saya Sudah Verifikasi — Masuk")
                    }
                }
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
            .background(Color(0xFFF0FDF4))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.uconnect_logo_mark),
                contentDescription = "Logo U-Connect",
                modifier = Modifier.size(72.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFB7D3C4))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Menunggu Persetujuan",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F291E)
                    )

                    Text(
                        text = "Akun kamu sedang menunggu pemeriksaan administrator. " +
                                "Pastikan data profil dan NPM sudah dilengkapi.",
                        textAlign = TextAlign.Center,
                        color = Color(0xFF46534D)
                    )

                    Button(
                        onClick = onContinueOnboarding,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Lengkapi Profil")
                    }

                    TextButton(onClick = onLogout) {
                        Text("Keluar")
                    }
                }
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