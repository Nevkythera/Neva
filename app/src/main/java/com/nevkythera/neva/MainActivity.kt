/**
 * Single-activity entry point. Hosts Wear Navigation, system-bar/theme/scaling setup,
 * crash forwarding, token-expiry handling, and system-back exit animation.
 */

package com.nevkythera.neva

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavType
import androidx.navigation.createGraph
import androidx.navigation.navArgument
import androidx.wear.compose.foundation.SwipeToDismissBoxState
import androidx.wear.compose.foundation.SwipeToDismissValue
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.foundation.rememberSwipeToDismissBoxState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.currentBackStackEntryAsState
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import androidx.wear.compose.navigation.rememberSwipeDismissableNavHostState
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.LocalFlatList
import com.nevkythera.neva.ui.components.LocalNevaDensity
import com.nevkythera.neva.ui.components.LocalShowStatusBar
import com.nevkythera.neva.ui.components.LocalSquareShape
import com.nevkythera.neva.ui.components.NevaShimmerHost
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.components.SquareEdgeButton
import kotlinx.coroutines.flow.collect
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import com.nevkythera.neva.api.TokenExpiredBus
import com.nevkythera.neva.data.ProfileStore
import com.nevkythera.neva.data.SessionStore
import com.nevkythera.neva.data.SettingsStore
import com.nevkythera.neva.ui.NevaRoutes
import com.nevkythera.neva.ui.Route
import com.nevkythera.neva.ui.screens.AboutScreen
import com.nevkythera.neva.ui.screens.AlbumPickerScreen
import com.nevkythera.neva.ui.screens.AccountScreen
import com.nevkythera.neva.ui.screens.AppColorScreen
import com.nevkythera.neva.ui.screens.AppDetailScreen
import com.nevkythera.neva.ui.screens.AppPlazaScreen
import com.nevkythera.neva.ui.screens.AppSearchScreen
import com.nevkythera.neva.ui.screens.CommunityScreen
import com.nevkythera.neva.ui.screens.CreatePostScreen
import com.nevkythera.neva.ui.screens.DeveloperOptionsScreen
import com.nevkythera.neva.ui.screens.DisplaySettingsScreen
import com.nevkythera.neva.ui.screens.DownloadProgressScreen
import com.nevkythera.neva.ui.screens.FeedSource
import com.nevkythera.neva.ui.screens.HomeScreen
import com.nevkythera.neva.ui.screens.LoginScreen
import com.nevkythera.neva.ui.screens.MessageScreen
import com.nevkythera.neva.ui.screens.PostDetailScreen
import com.nevkythera.neva.ui.screens.PostSearchScreen
import com.nevkythera.neva.ui.screens.SettingsScreen
import com.nevkythera.neva.ui.screens.SplashScreen
import com.nevkythera.neva.ui.screens.UserDetailScreen
import com.nevkythera.neva.ui.theme.NevaTheme
import com.nevkythera.neva.util.CrashHandler
import com.nevkythera.neva.util.DownloadBus

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (CrashHandler.hasReport(this)) {
            runCatching { CrashHandler.launchCrashActivity(this) }
            finish()
            return
        }

        val sessionStore = SessionStore(this)
        val settingsStore = SettingsStore(this)
        val profileStore = ProfileStore(this)
        var showStatusBar by mutableStateOf(settingsStore.showStatusBar)
        val view = window.decorView
        val insetsController = WindowCompat.getInsetsController(window, view)
        fun applyStatusBar(show: Boolean) {
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (show) insetsController.show(WindowInsetsCompat.Type.statusBars())
            else insetsController.hide(WindowInsetsCompat.Type.statusBars())
        }
        applyStatusBar(showStatusBar)
        setContent {
            NevaShimmerHost()
            val baseDensity = LocalDensity.current
            var displayScale by remember { mutableFloatStateOf(settingsStore.displayScale) }
            val scaledDensity = Density(
                baseDensity.density * displayScale,
                baseDensity.fontScale,
            )
            var followSystemColor by remember { mutableStateOf(settingsStore.followSystemColor) }
            var customColorIndex by remember { mutableIntStateOf(settingsStore.customColorIndex) }
            var disableSwipeBack by remember { mutableStateOf(settingsStore.disableSwipeBack) }
            var screenShape by remember { mutableIntStateOf(settingsStore.screenShape) }
            val systemRound = LocalConfiguration.current.isScreenRound
            val squareShape = when (screenShape) {
                SCREEN_SHAPE_SQUARE -> true
                SCREEN_SHAPE_ROUND -> false
                else -> !systemRound
            }
            var flatList by remember { mutableStateOf(settingsStore.flatList) }
            val effectiveFlat = squareShape && flatList
            CompositionLocalProvider(
                LocalDensity provides scaledDensity,
                LocalNevaDensity provides scaledDensity,
                LocalSquareShape provides squareShape,
                LocalFlatList provides effectiveFlat,
                LocalShowStatusBar provides showStatusBar,
            ) {
                NevaTheme(
                    followSystemColor = followSystemColor,
                    customColorIndex = customColorIndex,
                ) {
                    NevaApp(
                        sessionStore = sessionStore,
                        profileStore = profileStore,
                        displayScale = displayScale,
                        onDisplayScaleChange = { scale ->
                            displayScale = scale
                            settingsStore.displayScale = scale
                        },
                        followSystemColor = followSystemColor,
                        customColorIndex = customColorIndex,
                        onFollowSystemColorChange = { value ->
                            followSystemColor = value
                            settingsStore.followSystemColor = value
                        },
                        onCustomColorIndexChange = { index ->
                            customColorIndex = index
                            settingsStore.customColorIndex = index
                        },
                        showStatusBar = showStatusBar,
                        onShowStatusBarChange = { value ->
                            showStatusBar = value
                            settingsStore.showStatusBar = value
                            applyStatusBar(value)
                        },
                        disableSwipeBack = disableSwipeBack,
                        onDisableSwipeBackChange = { value ->
                            disableSwipeBack = value
                            settingsStore.disableSwipeBack = value
                        },
                        screenShape = screenShape,
                        onScreenShapeChange = { shape ->
                            screenShape = shape
                            settingsStore.screenShape = shape
                        },
                        flatList = flatList,
                        onFlatListChange = { value ->
                            flatList = value
                            settingsStore.flatList = value
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NevaApp(
    sessionStore: SessionStore,
    profileStore: ProfileStore,
    displayScale: Float,
    onDisplayScaleChange: (Float) -> Unit,
    followSystemColor: Boolean,
    customColorIndex: Int,
    onFollowSystemColorChange: (Boolean) -> Unit,
    onCustomColorIndexChange: (Int) -> Unit,
    showStatusBar: Boolean,
    onShowStatusBarChange: (Boolean) -> Unit,
    disableSwipeBack: Boolean,
    onDisableSwipeBackChange: (Boolean) -> Unit,
    screenShape: Int,
    onScreenShapeChange: (Int) -> Unit,
    flatList: Boolean,
    onFlatListChange: (Boolean) -> Unit,
) {
    val navController = rememberSwipeDismissableNavController()
    val currentEntry by navController.currentBackStackEntryAsState()
    val canGoBack = currentEntry?.destination?.route != NevaRoutes.HOME
    var accountName by remember { mutableStateOf("") }
    var networkReady by remember { mutableStateOf(false) }
    var splashVisible by remember { mutableStateOf(true) }

    var tokenExpired by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        TokenExpiredBus.events.collect {
            if (sessionStore.isLoggedIn) tokenExpired = true
        }
    }

    val swipeState = rememberSwipeToDismissBoxState(
        animationSpec = tween(durationMillis = BASIC_EXIT_DURATION_MS, easing = LinearOutSlowInEasing),
    )
    val navHostState = rememberSwipeDismissableNavHostState(swipeState)
    val interceptSystemBack = Build.VERSION.SDK_INT <= Build.VERSION_CODES.VANILLA_ICE_CREAM
    var systemBackAnimating by remember { mutableStateOf(false) }

    val dismissAnimating = swipeState.isAnimationRunning || systemBackAnimating

    fun animateExitThenPop() {
        if (!canGoBack || dismissAnimating) return
        systemBackAnimating = true
    }

    LaunchedEffect(systemBackAnimating) {
        if (!systemBackAnimating) return@LaunchedEffect
        val dismissed = triggerOfficialDismiss(swipeState)
        if (!dismissed && systemBackAnimating) {
            navController.popBackStack()
            systemBackAnimating = false
        }
    }

    LaunchedEffect(currentEntry) {
        if (systemBackAnimating) systemBackAnimating = false
    }

    fun openPage(target: Route, replace: Boolean = false) {
        if (dismissAnimating && !replace) return
        val targetRoute = NevaRoutes.navRoute(target)
        if (replace) {
            navController.navigate(targetRoute) {
                popUpTo(NevaRoutes.HOME) { inclusive = target == Route.Home }
                launchSingleTop = true
            }
        } else {
            navController.navigate(targetRoute)
        }
    }

    val splashAlpha by animateFloatAsState(
        targetValue = if (splashVisible) 1f else 0f,
        animationSpec = tween(durationMillis = LAUNCH_DURATION_MS),
        label = "splashFadeOut",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (networkReady) 1f else 0f,
        animationSpec = tween(durationMillis = LAUNCH_DURATION_MS, easing = FastOutSlowInEasing),
        label = "contentFadeIn",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = contentAlpha
                    val scale = FADE_THROUGH_INITIAL_SCALE + (1f - FADE_THROUGH_INITIAL_SCALE) * contentAlpha
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            val renderHost = remember(sessionStore, profileStore) { NavRenderHost(sessionStore, profileStore) }
            renderHost.update(
                sessionStore = sessionStore,
                profileStore = profileStore,
                displayScale = displayScale,
                onDisplayScaleChange = onDisplayScaleChange,
                followSystemColor = followSystemColor,
                customColorIndex = customColorIndex,
                onFollowSystemColorChange = onFollowSystemColorChange,
                onCustomColorIndexChange = onCustomColorIndexChange,
                showStatusBar = showStatusBar,
                onShowStatusBarChange = onShowStatusBarChange,
                disableSwipeBack = disableSwipeBack,
                onDisableSwipeBackChange = onDisableSwipeBackChange,
                screenShape = screenShape,
                onScreenShapeChange = onScreenShapeChange,
                flatList = flatList,
                onFlatListChange = onFlatListChange,
                accountName = accountName,
                onAccountClick = {
                    if (sessionStore.isLoggedIn) {
                        accountName = sessionStore.username
                        openPage(Route.Account)
                    } else {
                        openPage(Route.Login)
                    }
                },
                onLoginSuccess = {
                    accountName = sessionStore.username
                    openPage(Route.Account, replace = true)
                },
                onLogout = {
                    sessionStore.clear()
                    openPage(Route.Home, replace = true)
                },
                onMessageClick = { openPage(Route.Message) },
                onBrowseHistoryClick = { openPage(Route.BrowseHistory) },
                onLikedClick = { openPage(Route.LikedPosts) },
                onCommunityClick = { openPage(Route.Community) },
                onSearchClick = { openPage(Route.PostSearch) },
                onCreatePostClick = { openPage(Route.CreatePost) },
                onLoginClick = { openPage(Route.Login) },
                onPostClick = { postId -> openPage(Route.PostDetail(postId)) },
                onUserClick = { userId -> openPage(Route.UserDetail(userId)) },
                onAppPlazaClick = { openPage(Route.AppPlaza) },
                onAppSearchClick = { openPage(Route.AppSearch("")) },
                onAppClick = { appsId, versionId -> openPage(Route.AppDetail(appsId, versionId)) },
                onAboutClick = { openPage(Route.About) },
                onSettingsClick = { openPage(Route.Settings) },
                onAppColorClick = { openPage(Route.AppColor) },
                onDisplaySettingsClick = { openPage(Route.DisplaySettings) },
                onDeveloperOptionsClick = { openPage(Route.DeveloperOptions) },
                onAlbumPickerClick = { openPage(Route.AlbumPicker) },
                onBack = { animateExitThenPop() },
            )

            DisposableEffect(Unit) {
                DownloadBus.onNavigateToProgress = { openPage(Route.DownloadProgress) }
                onDispose { DownloadBus.onNavigateToProgress = null }
            }

            val navGraph = remember(navController) {
                navController.createGraph(startDestination = NevaRoutes.HOME) {
                    composable(NevaRoutes.HOME) { renderHost.render(Route.Home) }
                    composable(NevaRoutes.ABOUT) { renderHost.render(Route.About) }
                    composable(NevaRoutes.LOGIN) { renderHost.render(Route.Login) }
                    composable(NevaRoutes.ACCOUNT) { renderHost.render(Route.Account) }
                    composable(NevaRoutes.MESSAGE) { renderHost.render(Route.Message) }
                    composable(NevaRoutes.BROWSE_HISTORY) { renderHost.render(Route.BrowseHistory) }
                    composable(NevaRoutes.LIKED_POSTS) { renderHost.render(Route.LikedPosts) }
                    composable(NevaRoutes.SETTINGS) { renderHost.render(Route.Settings) }
                    composable(NevaRoutes.DISPLAY_SETTINGS) { renderHost.render(Route.DisplaySettings) }
                    composable(NevaRoutes.APP_COLOR) { renderHost.render(Route.AppColor) }
                    composable(NevaRoutes.DEVELOPER_OPTIONS) { renderHost.render(Route.DeveloperOptions) }
                    composable(NevaRoutes.ALBUM_PICKER) { renderHost.render(Route.AlbumPicker) }
                    composable(NevaRoutes.COMMUNITY) { renderHost.render(Route.Community) }
                    composable(NevaRoutes.POST_SEARCH) { renderHost.render(Route.PostSearch) }
                    composable(NevaRoutes.CREATE_POST) { renderHost.render(Route.CreatePost) }
                    composable(
                        NevaRoutes.POST_DETAIL,
                        arguments = listOf(navArgument(NevaRoutes.ARG_POST_ID) { type = NavType.LongType }),
                    ) { entry -> NevaRoutes.fromEntry(entry)?.let { renderHost.render(it) } }
                    composable(
                        NevaRoutes.USER_DETAIL,
                        arguments = listOf(navArgument(NevaRoutes.ARG_USER_ID) { type = NavType.LongType }),
                    ) { entry -> NevaRoutes.fromEntry(entry)?.let { renderHost.render(it) } }
                    composable(
                        NevaRoutes.SEARCH_RESULT,
                        arguments = listOf(navArgument(NevaRoutes.ARG_QUERY) { type = NavType.StringType }),
                    ) { entry -> NevaRoutes.fromEntry(entry)?.let { renderHost.render(it) } }
                    composable(NevaRoutes.APP_PLAZA) { renderHost.render(Route.AppPlaza) }
                    composable(
                        NevaRoutes.APP_SEARCH,
                        arguments = listOf(navArgument(NevaRoutes.ARG_QUERY) { type = NavType.StringType }),
                    ) { entry -> NevaRoutes.fromEntry(entry)?.let { renderHost.render(it) } }
                    composable(
                        NevaRoutes.APP_DETAIL,
                        arguments = listOf(
                            navArgument(NevaRoutes.ARG_APPS_ID) { type = NavType.LongType },
                            navArgument(NevaRoutes.ARG_VERSION_ID) { type = NavType.LongType },
                        ),
                    ) { entry -> NevaRoutes.fromEntry(entry)?.let { renderHost.render(it) } }
                    composable(NevaRoutes.DOWNLOAD_PROGRESS) { renderHost.render(Route.DownloadProgress) }
                }
            }

            SwipeDismissableNavHost(
                navController = navController,
                graph = navGraph,
                state = navHostState,
                modifier = Modifier,
                userSwipeEnabled = networkReady && (!disableSwipeBack || systemBackAnimating),
            )

            if (interceptSystemBack) {
                BackHandler(enabled = networkReady && canGoBack) {
                    animateExitThenPop()
                }
            }

            if (dismissAnimating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial,
                                )
                                down.consume()
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                )
            }
        }

        if (splashAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(splashAlpha),
            ) {
                SplashScreen(
                    onSuccess = {
                        networkReady = true
                        splashVisible = false
                    },
                )
            }
        }

        AlertDialog(
            visible = tokenExpired,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = {
                tokenExpired = false
                sessionStore.clear()
                openPage(Route.Home, replace = true)
            },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text("登录已失效")
                }
            },
            text = { DialogScaledDensity { Text("登录状态已过期，请重新登录") } },
            edgeButton = {
                DialogScaledDensity {
                    SquareEdgeButton(onClick = {
                        tokenExpired = false
                        sessionStore.clear()
                        openPage(Route.Home, replace = true)
                    }) {
                        Text("知道了")
                    }
                }
            },
        )
    }
}

private suspend fun triggerOfficialDismiss(state: SwipeToDismissBoxState): Boolean {
    if (state.isAnimationRunning) return true
    val swipeable: Any = try {
        val getter = state.javaClass.getMethod("getSwipeableState\$compose_foundation")
        getter.isAccessible = true
        getter.invoke(state)
    } catch (_: Throwable) {
        return false
    } ?: return false
    var invoked = false
    try {
        suspendCoroutine<Unit> { cont ->
            try {
                val animateTo = swipeable.javaClass.getMethod(
                    "animateTo",
                    Any::class.java,
                    Float::class.javaPrimitiveType,
                    Continuation::class.java,
                )
                animateTo.isAccessible = true
                invoked = true
                animateTo.invoke(swipeable, SwipeToDismissValue.Dismissed, 0f, cont)
            } catch (_: Throwable) {
                invoked = false
                cont.resume(Unit)
            }
        }
    } catch (_: Throwable) {
        return false
    }
    return invoked
}

private const val SCREEN_SHAPE_FOLLOW = 0
private const val SCREEN_SHAPE_ROUND = 1
private const val SCREEN_SHAPE_SQUARE = 2
private const val LAUNCH_DURATION_MS = 500
private const val BASIC_EXIT_DURATION_MS = 300
private const val FADE_THROUGH_INITIAL_SCALE = 0.92f

@Composable
private fun RouteContent(
    route: Route,
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
    profileStore: ProfileStore,
    displayScale: Float,
    onDisplayScaleChange: (Float) -> Unit,
    followSystemColor: Boolean,
    customColorIndex: Int,
    onFollowSystemColorChange: (Boolean) -> Unit,
    onCustomColorIndexChange: (Int) -> Unit,
    showStatusBar: Boolean,
    onShowStatusBarChange: (Boolean) -> Unit,
    disableSwipeBack: Boolean,
    onDisableSwipeBackChange: (Boolean) -> Unit,
    screenShape: Int,
    onScreenShapeChange: (Int) -> Unit,
    flatList: Boolean,
    onFlatListChange: (Boolean) -> Unit,
    accountName: String,
    onAccountClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onAppColorClick: () -> Unit,
    onDisplaySettingsClick: () -> Unit,
    onDeveloperOptionsClick: () -> Unit,
    onAlbumPickerClick: () -> Unit,
    onLoginSuccess: () -> Unit,
    onLogout: () -> Unit,
    onMessageClick: () -> Unit,
    onBrowseHistoryClick: () -> Unit,
    onLikedClick: () -> Unit,
    onCommunityClick: () -> Unit,
    onSearchClick: () -> Unit,
    onCreatePostClick: () -> Unit,
    onLoginClick: () -> Unit,
    onPostClick: (Long) -> Unit,
    onUserClick: (Long) -> Unit,
    onAppPlazaClick: () -> Unit,
    onAppSearchClick: () -> Unit,
    onAppClick: (Long, Long) -> Unit,
    onAboutClick: () -> Unit,
    onBack: () -> Unit,
    interactive: Boolean,
) {
    val noOp: () -> Unit = {}
    val noOpScale: (Float) -> Unit = {}
    val noOpBool: (Boolean) -> Unit = {}
    val noOpInt: (Int) -> Unit = {}
    val noOpLong: (Long) -> Unit = {}
    val noOpLongLong: (Long, Long) -> Unit = { _, _ -> }
    when (route) {
        Route.Home -> HomeScreen(
            listState = listState,
            onAccountClick = if (interactive) onAccountClick else noOp,
            onSettingsClick = if (interactive) onSettingsClick else noOp,
            onCommunityClick = if (interactive) onCommunityClick else noOp,
            onAppPlazaClick = if (interactive) onAppPlazaClick else noOp,
            onAboutClick = if (interactive) onAboutClick else noOp,
        )

        Route.About -> AboutScreen(
            listState = listState,
            onBack = if (interactive) onBack else noOp,
        )

        Route.Login -> LoginScreen(
            listState = listState,
            sessionStore = sessionStore,
            onLoginSuccess = if (interactive) onLoginSuccess else noOp,
        )

                        Route.Account -> AccountScreen(
                            listState = listState,
                            sessionStore = sessionStore,
                            profileStore = profileStore,
                            onLogout = if (interactive) onLogout else noOp,
                            onBack = if (interactive) onBack else noOp,
                            onMessageClick = if (interactive) onMessageClick else noOp,
                            onBrowseHistoryClick = if (interactive) onBrowseHistoryClick else noOp,
                            onLikedClick = if (interactive) onLikedClick else noOp,
                        )

                        Route.Message -> MessageScreen(
                            listState = listState,
                            sessionStore = sessionStore,
                            source = FeedSource.Message,
                        )

                        Route.BrowseHistory -> MessageScreen(
                            listState = listState,
                            sessionStore = sessionStore,
                            source = FeedSource.BrowseHistory,
                            onPostClick = if (interactive) onPostClick else noOpLong,
                        )

                        Route.LikedPosts -> MessageScreen(
                            listState = listState,
                            sessionStore = sessionStore,
                            source = FeedSource.Liked,
                            onPostClick = if (interactive) onPostClick else noOpLong,
                        )

                        Route.Community -> CommunityScreen(
                            listState = listState,
                            sessionStore = sessionStore,
                            onPostClick = if (interactive) onPostClick else noOpLong,
                            onSearchClick = if (interactive) onSearchClick else noOp,
                            onPublishClick = if (interactive) onCreatePostClick else noOp,
                            onLoginClick = if (interactive) onLoginClick else noOp,
                            onUserClick = if (interactive) onUserClick else noOpLong,
                        )

                        Route.PostSearch -> PostSearchScreen(
                            listState = listState,
                            onPostClick = if (interactive) onPostClick else noOpLong,
                        )

                        Route.CreatePost -> CreatePostScreen(
                            listState = listState,
                            sessionStore = sessionStore,
                            onLoginClick = if (interactive) onLoginClick else noOp,
                            onBack = if (interactive) onBack else noOp,
                        )

                        is Route.SearchResult -> MessageScreen(
                            listState = listState,
                            sessionStore = sessionStore,
                            source = FeedSource.Search(route.query),
                            onPostClick = if (interactive) onPostClick else noOpLong,
                        )

                        is Route.PostDetail -> PostDetailScreen(
                            postId = route.postId,
                            listState = listState,
                            sessionStore = sessionStore,
                            onPostClick = if (interactive) onPostClick else noOpLong,
                            onUserClick = if (interactive) onUserClick else noOpLong,
                        )

                        is Route.UserDetail -> UserDetailScreen(
                            userId = route.userId,
                            listState = listState,
                            sessionStore = sessionStore,
                            onPostClick = if (interactive) onPostClick else noOpLong,
                        )

                        Route.AppPlaza -> AppPlazaScreen(
                            listState = listState,
                            onAppClick = if (interactive) onAppClick else noOpLongLong,
                            onSearchClick = if (interactive) onAppSearchClick else noOp,
                        )

                        is Route.AppSearch -> AppSearchScreen(
                            listState = listState,
                            initialQuery = route.query,
                            onAppClick = if (interactive) onAppClick else noOpLongLong,
                        )

                        is Route.AppDetail -> AppDetailScreen(
                            appsId = route.appsId,
                            appsVersionId = route.appsVersionId,
                            listState = listState,
                            sessionStore = sessionStore,
                        )

                        is Route.DownloadProgress -> DownloadProgressScreen(
                            listState = listState,
                            onBack = if (interactive) onBack else noOp,
                        )

        Route.Settings -> SettingsScreen(
            listState = listState,
            disableSwipeBack = disableSwipeBack,
            onDisableSwipeBackChange = if (interactive) onDisableSwipeBackChange else noOpBool,
            onAppColorClick = if (interactive) onAppColorClick else noOp,
            onDisplaySettingsClick = if (interactive) onDisplaySettingsClick else noOp,
            onDeveloperOptionsClick = if (interactive) onDeveloperOptionsClick else noOp,
        )

        Route.DeveloperOptions -> DeveloperOptionsScreen(
            listState = listState,
            onAlbumPickerClick = if (interactive) onAlbumPickerClick else noOp,
        )

        Route.AlbumPicker -> AlbumPickerScreen(
            listState = listState,
        )

        Route.DisplaySettings -> DisplaySettingsScreen(
            listState = listState,
            displayScale = displayScale,
            onDisplayScaleChange = if (interactive) onDisplayScaleChange else noOpScale,
            showStatusBar = showStatusBar,
            onShowStatusBarChange = if (interactive) onShowStatusBarChange else noOpBool,
            screenShape = screenShape,
            onScreenShapeChange = if (interactive) onScreenShapeChange else noOpInt,
            flatList = flatList,
            onFlatListChange = if (interactive) onFlatListChange else noOpBool,
        )

        Route.AppColor -> AppColorScreen(
            listState = listState,
            followSystem = followSystemColor,
            selectedIndex = customColorIndex,
            onFollowSystemChange = if (interactive) onFollowSystemColorChange else noOpBool,
            onSelectedIndexChange = if (interactive) onCustomColorIndexChange else noOpInt,
            onBack = if (interactive) onBack else noOp,
        )
    }
}

@Stable
private class NavRenderHost(
    sessionStore: SessionStore,
    profileStore: ProfileStore,
) {
    var sessionStore: SessionStore by mutableStateOf(sessionStore)
    var profileStore: ProfileStore by mutableStateOf(profileStore)
    var displayScale: Float by mutableFloatStateOf(1f)
    var onDisplayScaleChange: (Float) -> Unit by mutableStateOf({})
    var followSystemColor: Boolean by mutableStateOf(true)
    var customColorIndex: Int by mutableIntStateOf(0)
    var onFollowSystemColorChange: (Boolean) -> Unit by mutableStateOf({})
    var onCustomColorIndexChange: (Int) -> Unit by mutableStateOf({})
    var showStatusBar: Boolean by mutableStateOf(false)
    var onShowStatusBarChange: (Boolean) -> Unit by mutableStateOf({})
    var disableSwipeBack: Boolean by mutableStateOf(false)
    var onDisableSwipeBackChange: (Boolean) -> Unit by mutableStateOf({})
    var screenShape: Int by mutableIntStateOf(0)
    var onScreenShapeChange: (Int) -> Unit by mutableStateOf({})
    var flatList: Boolean by mutableStateOf(true)
    var onFlatListChange: (Boolean) -> Unit by mutableStateOf({})
    var accountName: String by mutableStateOf("")
    var onAccountClick: () -> Unit by mutableStateOf({})
    var onLoginSuccess: () -> Unit by mutableStateOf({})
    var onLogout: () -> Unit by mutableStateOf({})
    var onMessageClick: () -> Unit by mutableStateOf({})
    var onBrowseHistoryClick: () -> Unit by mutableStateOf({})
    var onLikedClick: () -> Unit by mutableStateOf({})
    var onCommunityClick: () -> Unit by mutableStateOf({})
    var onSearchClick: () -> Unit by mutableStateOf({})
    var onCreatePostClick: () -> Unit by mutableStateOf({})
    var onLoginClick: () -> Unit by mutableStateOf({})
    var onPostClick: (Long) -> Unit by mutableStateOf({})
    var onUserClick: (Long) -> Unit by mutableStateOf({})
    var onAppPlazaClick: () -> Unit by mutableStateOf({})
    var onAppSearchClick: () -> Unit by mutableStateOf({})
    var onAppClick: (Long, Long) -> Unit by mutableStateOf({ _, _ -> })
    var onAboutClick: () -> Unit by mutableStateOf({})
    var onSettingsClick: () -> Unit by mutableStateOf({})
    var onAppColorClick: () -> Unit by mutableStateOf({})
    var onDisplaySettingsClick: () -> Unit by mutableStateOf({})
    var onDeveloperOptionsClick: () -> Unit by mutableStateOf({})
    var onAlbumPickerClick: () -> Unit by mutableStateOf({})
    var onBack: () -> Unit by mutableStateOf({})

    fun update(
        sessionStore: SessionStore,
        profileStore: ProfileStore,
        displayScale: Float,
        onDisplayScaleChange: (Float) -> Unit,
        followSystemColor: Boolean,
        customColorIndex: Int,
        onFollowSystemColorChange: (Boolean) -> Unit,
        onCustomColorIndexChange: (Int) -> Unit,
        showStatusBar: Boolean,
        onShowStatusBarChange: (Boolean) -> Unit,
        disableSwipeBack: Boolean,
        onDisableSwipeBackChange: (Boolean) -> Unit,
        screenShape: Int,
        onScreenShapeChange: (Int) -> Unit,
        flatList: Boolean,
        onFlatListChange: (Boolean) -> Unit,
        accountName: String,
        onAccountClick: () -> Unit,
        onLoginSuccess: () -> Unit,
        onLogout: () -> Unit,
        onMessageClick: () -> Unit,
        onBrowseHistoryClick: () -> Unit,
        onLikedClick: () -> Unit,
        onCommunityClick: () -> Unit,
        onSearchClick: () -> Unit,
        onCreatePostClick: () -> Unit,
        onLoginClick: () -> Unit,
        onPostClick: (Long) -> Unit,
        onUserClick: (Long) -> Unit,
        onAppPlazaClick: () -> Unit,
        onAppSearchClick: () -> Unit,
        onAppClick: (Long, Long) -> Unit,
        onAboutClick: () -> Unit,
        onSettingsClick: () -> Unit,
        onAppColorClick: () -> Unit,
        onDisplaySettingsClick: () -> Unit,
        onDeveloperOptionsClick: () -> Unit,
        onAlbumPickerClick: () -> Unit,
        onBack: () -> Unit,
    ) {
        this.sessionStore = sessionStore
        this.profileStore = profileStore
        this.displayScale = displayScale
        this.onDisplayScaleChange = onDisplayScaleChange
        this.followSystemColor = followSystemColor
        this.customColorIndex = customColorIndex
        this.onFollowSystemColorChange = onFollowSystemColorChange
        this.onCustomColorIndexChange = onCustomColorIndexChange
        this.showStatusBar = showStatusBar
        this.onShowStatusBarChange = onShowStatusBarChange
        this.disableSwipeBack = disableSwipeBack
        this.onDisableSwipeBackChange = onDisableSwipeBackChange
        this.screenShape = screenShape
        this.onScreenShapeChange = onScreenShapeChange
        this.flatList = flatList
        this.onFlatListChange = onFlatListChange
        this.accountName = accountName
        this.onAccountClick = onAccountClick
        this.onLoginSuccess = onLoginSuccess
        this.onLogout = onLogout
        this.onMessageClick = onMessageClick
        this.onBrowseHistoryClick = onBrowseHistoryClick
        this.onLikedClick = onLikedClick
        this.onCommunityClick = onCommunityClick
        this.onSearchClick = onSearchClick
        this.onCreatePostClick = onCreatePostClick
        this.onLoginClick = onLoginClick
        this.onPostClick = onPostClick
        this.onUserClick = onUserClick
        this.onAppPlazaClick = onAppPlazaClick
        this.onAppSearchClick = onAppSearchClick
        this.onAppClick = onAppClick
        this.onAboutClick = onAboutClick
        this.onSettingsClick = onSettingsClick
        this.onAppColorClick = onAppColorClick
        this.onDisplaySettingsClick = onDisplaySettingsClick
        this.onDeveloperOptionsClick = onDeveloperOptionsClick
        this.onAlbumPickerClick = onAlbumPickerClick
        this.onBack = onBack
    }

    @Composable
    fun render(route: Route, interactive: Boolean = true) {
        RouteContent(
            route = route,
            listState = rememberScalingLazyListState(),
            sessionStore = sessionStore,
            profileStore = profileStore,
            displayScale = displayScale,
            onDisplayScaleChange = onDisplayScaleChange,
            followSystemColor = followSystemColor,
            customColorIndex = customColorIndex,
            onFollowSystemColorChange = onFollowSystemColorChange,
            onCustomColorIndexChange = onCustomColorIndexChange,
            showStatusBar = showStatusBar,
            onShowStatusBarChange = onShowStatusBarChange,
            disableSwipeBack = disableSwipeBack,
            onDisableSwipeBackChange = onDisableSwipeBackChange,
            screenShape = screenShape,
            onScreenShapeChange = onScreenShapeChange,
            flatList = flatList,
            onFlatListChange = onFlatListChange,
            accountName = accountName,
            onAccountClick = onAccountClick,
            onLoginSuccess = onLoginSuccess,
            onLogout = onLogout,
            onMessageClick = onMessageClick,
            onBrowseHistoryClick = onBrowseHistoryClick,
            onLikedClick = onLikedClick,
            onCommunityClick = onCommunityClick,
            onSearchClick = onSearchClick,
            onCreatePostClick = onCreatePostClick,
            onLoginClick = onLoginClick,
            onPostClick = onPostClick,
            onUserClick = onUserClick,
            onAppPlazaClick = onAppPlazaClick,
            onAppSearchClick = onAppSearchClick,
            onAppClick = onAppClick,
            onAboutClick = onAboutClick,
            onSettingsClick = onSettingsClick,
            onAppColorClick = onAppColorClick,
            onDisplaySettingsClick = onDisplaySettingsClick,
            onDeveloperOptionsClick = onDeveloperOptionsClick,
            onAlbumPickerClick = onAlbumPickerClick,
            onBack = onBack,
            interactive = interactive,
        )
    }
}
