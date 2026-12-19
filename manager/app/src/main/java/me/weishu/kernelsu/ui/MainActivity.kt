package me.weishu.kernelsu.ui

import io.github.suqi8.coui.kmp.basic.FloatingNavigationBarScrim

import me.weishu.kernelsu.ui.component.bottombar.NavigationRailCoui
import me.weishu.kernelsu.ui.component.bottombar.LandscapeNavigation
import me.weishu.kernelsu.ui.component.bottombar.LandscapeNavPosition
import me.weishu.kernelsu.ui.component.bottombar.miuixSafeInsets
import me.weishu.kernelsu.ui.util.isLandscapeWindow

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults.flingBehavior
import androidx.compose.foundation.pager.PagerDefaults.pageNestedScrollConnection
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.bottombar.BottomBar
import me.weishu.kernelsu.ui.component.bottombar.BottomBarDestination
import me.weishu.kernelsu.ui.component.bottombar.MainPagerState
import me.weishu.kernelsu.ui.component.bottombar.NavigationBadgeState
import me.weishu.kernelsu.ui.component.bottombar.NavigationRailMaterial
import me.weishu.kernelsu.ui.component.bottombar.NavigationRailMiuix
import me.weishu.kernelsu.ui.component.bottombar.WithMiuixPageRailInsets
import me.weishu.kernelsu.ui.component.bottombar.indexForSavedPage
import me.weishu.kernelsu.ui.component.bottombar.mainPagerDestinations
import me.weishu.kernelsu.ui.component.bottombar.rememberMainPagerState
import me.weishu.kernelsu.ui.component.bottombar.rememberMaterialNavigationRailState
import me.weishu.kernelsu.ui.component.bottombar.rememberMiuixNavigationRailState
import me.weishu.kernelsu.ui.component.bottombar.useNavigationRail
import me.weishu.kernelsu.ui.component.dialog.GlassModalFocusHost
import me.weishu.kernelsu.ui.component.miuix.GlassMenuHost
import me.weishu.kernelsu.ui.component.miuix.GlassSearchRoute
import me.weishu.kernelsu.ui.navigation3.IntentDispatcher
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.navigation3.rememberNavigator
import me.weishu.kernelsu.ui.screen.about.AboutScreen
import me.weishu.kernelsu.ui.screen.appprofile.AppProfileScreen
import me.weishu.kernelsu.ui.screen.appearance.AppearanceIconScreen
import me.weishu.kernelsu.ui.screen.appearance.ThemeLibraryScreen
import me.weishu.kernelsu.ui.screen.appearance.AppearanceTextScreen
import me.weishu.kernelsu.ui.screen.appearance.AppearancePreferences
import me.weishu.kernelsu.ui.screen.appearance.AppBackground
import me.weishu.kernelsu.ui.screen.appearance.FileWorkspaceScreen
import me.weishu.kernelsu.ui.screen.home.BuiltinExtensionsScreen
import me.weishu.kernelsu.ui.screen.home.NyaZygiskScreen
import me.weishu.kernelsu.ui.screen.home.HomeServiceMode
import me.weishu.kernelsu.ui.screen.appearance.LocalTerminalScreen
import me.weishu.kernelsu.ui.screen.appearance.rememberAppearanceTransition
import me.weishu.kernelsu.ui.screen.appearance.interfaceAnimationsEnabled
import me.weishu.kernelsu.ui.screen.appearance.LocalCouiWallpaperBackdrop
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.util.BackgroundNavTransition
import me.weishu.kernelsu.ui.screen.appearance.appPageColor
import me.weishu.kernelsu.ui.screen.appearance.hasAppWallpaper
import me.weishu.kernelsu.ui.component.animateCatSplash
import me.weishu.kernelsu.ui.screen.colorpalette.ColorPaletteScreen
import me.weishu.kernelsu.ui.screen.executemoduleaction.ExecuteModuleActionScreen
import me.weishu.kernelsu.ui.screen.flash.FlashScreen
import me.weishu.kernelsu.ui.screen.home.HomePager
import me.weishu.kernelsu.ui.screen.install.InstallScreen
import me.weishu.kernelsu.ui.screen.module.ModulePager
import me.weishu.kernelsu.ui.screen.modulerepo.ModuleRepoDetailScreen
import me.weishu.kernelsu.ui.screen.modulerepo.ModuleRepoScreen
import me.weishu.kernelsu.ui.screen.scriptrun.ScriptRunScreen
import me.weishu.kernelsu.ui.screen.settings.SettingPager
import me.weishu.kernelsu.ui.screen.sulog.SulogScreen
import me.weishu.kernelsu.ui.screen.superuser.SuperUserPager
import me.weishu.kernelsu.ui.screen.template.AppProfileTemplateScreen
import me.weishu.kernelsu.ui.screen.templateeditor.TemplateEditorScreen
import me.weishu.kernelsu.ui.theme.KernelSUTheme
import me.weishu.kernelsu.ui.theme.LocalColorMode
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.theme.LocalEnableFloatingBottomBar
import me.weishu.kernelsu.ui.theme.LocalEnableNavigationBadge
import me.weishu.kernelsu.ui.theme.LocalModuleDescriptionMaxLines
import me.weishu.kernelsu.ui.util.LocalPageBackdrop
import me.weishu.kernelsu.ui.util.getSuperuserCount
import me.weishu.kernelsu.ui.util.install
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import me.weishu.kernelsu.ui.util.rememberContentReady
import me.weishu.kernelsu.ui.viewmodel.MainActivityViewModel
import me.weishu.kernelsu.ui.viewmodel.HomeViewModel
import me.weishu.kernelsu.ui.viewmodel.ModuleViewModel
import me.weishu.kernelsu.ui.viewmodel.SuperUserViewModel
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import io.github.suqi8.coui.kmp.blur.layerBackdrop as couiLayerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop as rememberCouiLayerBackdrop
import io.github.suqi8.coui.kmp.shader.isRuntimeShaderSupported as isCouiShaderSupported

class MainActivity : ComponentActivity() {

    private val intentChannel = Channel<Intent>(capacity = Channel.BUFFERED)
    private var contentReady = false


    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { !contentReady }
        if (savedInstanceState == null && AppearancePreferences.get(this).startupAnimation &&
            android.animation.ValueAnimator.areAnimatorsEnabled()
        ) splashScreen.setOnExitAnimationListener { animateCatSplash(it) }

        val isManager = Natives.isManager
        if (isManager && Natives.kernelUAPIVersion == Natives.managerUAPIVersion) install()

        if (savedInstanceState == null) intent?.let { intentChannel.trySend(it) }

        setContent {
            val viewModel = viewModel<MainActivityViewModel>()
            val moduleViewModel = viewModel<ModuleViewModel>()
            val homeViewModel = viewModel<HomeViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val selectedMainPage by viewModel.selectedMainPage.collectAsStateWithLifecycle()
            val appSettings = uiState.appSettings
            val uiStyle = uiState.uiStyle
            val uiMode = uiStyle.compatibilityMode
            val darkMode = appSettings.colorMode.isDark || (appSettings.colorMode.isSystem && isSystemInDarkTheme())
            val appearanceTransition = rememberAppearanceTransition(uiStyle, appSettings, darkMode)

            DisposableEffect(darkMode) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                )
                window.isNavigationBarContrastEnforced = false
                onDispose { }
            }

            val navigator = rememberNavigator(Route.Main)
            val context = LocalContext.current
            val uriHandler = LocalUriHandler.current
            val systemDensity = LocalDensity.current
            val density = remember(systemDensity, uiState.pageScale) {
                Density(systemDensity.density * uiState.pageScale, systemDensity.fontScale)
            }

            CompositionLocalProvider(
                LocalUriHandler provides object : UriHandler {
                    override fun openUri(uri: String) {
                        try {
                            uriHandler.openUri(uri)
                        } catch (_: IllegalArgumentException) {
                            Toast.makeText(context, R.string.external_link_open_failed, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                LocalNavigator provides navigator,
                LocalDensity provides density,
                LocalColorMode provides appSettings.colorMode.value,
                LocalEnableBlur provides uiState.enableBlur,
                LocalEnableFloatingBottomBar provides uiState.enableFloatingBottomBar,
                LocalEnableNavigationBadge provides uiState.enableNavigationBadge,
                LocalModuleDescriptionMaxLines provides uiState.moduleDescriptionMaxLines,
                LocalUiMode provides uiMode,
                LocalUiStyle provides uiStyle,
            ) {
                KernelSUTheme(appSettings = appSettings, uiMode = uiMode) {
                    val swipeDismiss = if (uiState.enableSwipeDismiss) {
                        if (LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) {
                            NavSwipeDirection.RightToLeft
                        } else {
                            NavSwipeDirection.LeftToRight
                        }
                    } else {
                        NavSwipeDirection.None
                    }
                    val flashRoute = navigator.current() as? Route.Flash
                    var flashBackEnabled by remember(flashRoute) { mutableStateOf(false) }
                    val scriptRunRoute = navigator.current() as? Route.ScriptRun
                    var scriptRunBackEnabled by remember(scriptRunRoute) { mutableStateOf(true) }
                    // Read here, not inside the NavDisplay builder: NavDisplay only rebuilds its entries
                    // (and their swipeDismiss) when the builder lambda changes, so it must capture the value.
                    val scriptRunSwipeDismiss = if (scriptRunBackEnabled) swipeDismiss else NavSwipeDirection.None
                    val mainScreenEntry: @Composable (Route) -> Unit = { route ->
                        GlassSearchRoute(active = navigator.current() == route) {
                            MainScreen(
                                initialPage = selectedMainPage,
                                moduleViewModel = moduleViewModel,
                                homeViewModel = homeViewModel,
                                pagerInterceptionMode = uiState.pagerInterceptionMode,
                                onPageChanged = viewModel::setSelectedMainPage,
                            )
                        }
                    }

                    IntentDispatcher(intentChannel = intentChannel)
                    val navDisplay = @Composable { hasWallpaper: Boolean ->
                        NavDisplay(
                            backStack = navigator.backStack,
                            transition = if (hasWallpaper) BackgroundNavTransition else NavTransitions.MiuixDefault,
                            effects = NavDisplayEffects(
                                cornerClipRadius = rememberNavSystemCornerRadius(),
                                dimAmount = if (hasWallpaper) 0f else 0.5f,
                            ),
                            onBack = {
                                when (val top = navigator.current()) {
                                    is Route.TemplateEditor -> {
                                        if (!top.readOnly) {
                                            navigator.setResult("template_edit", true)
                                        } else {
                                            navigator.pop()
                                        }
                                    }

                                    else -> navigator.pop()
                                }
                            }) {
                            entry<Route.Main>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                            entry<Route.About>(swipeDismiss = swipeDismiss) { AboutScreen() }
                            entry<Route.Sulog>(swipeDismiss = swipeDismiss) { key ->
                                GlassSearchRoute(active = navigator.current() == key) { SulogScreen() }
                            }
                            entry<Route.ColorPalette>(swipeDismiss = swipeDismiss) { ColorPaletteScreen(homeViewModel) }
                            entry<Route.AppearanceText>(swipeDismiss = swipeDismiss) { AppearanceTextScreen() }
                            entry<Route.AppearanceIcons>(swipeDismiss = swipeDismiss) { AppearanceIconScreen() }
                            entry<Route.ThemeLibrary>(swipeDismiss = swipeDismiss) {
                                val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
                                ThemeLibraryScreen(homeState)
                            }
                            entry<Route.AppProfileTemplate>(swipeDismiss = swipeDismiss) { AppProfileTemplateScreen() }
                            entry<Route.TemplateEditor>(swipeDismiss = swipeDismiss) { key -> TemplateEditorScreen(key.template, key.readOnly) }
                            entry<Route.AppProfile>(swipeDismiss = swipeDismiss) { key -> AppProfileScreen(key.uid) }
                            entry<Route.ModuleRepo>(swipeDismiss = swipeDismiss) { key ->
                                GlassSearchRoute(active = navigator.current() == key) { ModuleRepoScreen(moduleViewModel) }
                            }
                            entry<Route.ModuleRepoDetail>(swipeDismiss = swipeDismiss) { key ->
                                ModuleRepoDetailScreen(
                                    key.module,
                                    moduleViewModel
                                )
                            }
                            entry<Route.Install>(swipeDismiss = swipeDismiss) { InstallScreen() }
                            entry<Route.FileWorkspace>(swipeDismiss = swipeDismiss) { FileWorkspaceScreen(it) }
                            entry<Route.BuiltinExtensions>(swipeDismiss = swipeDismiss) { BuiltinExtensionsScreen() }
                            entry<Route.NyaZygisk>(swipeDismiss = swipeDismiss) { NyaZygiskScreen() }
                            entry<Route.Terminal>(swipeDismiss = swipeDismiss) { LocalTerminalScreen() }
                            entry<Route.Flash>(swipeDismiss = if (flashBackEnabled) swipeDismiss else NavSwipeDirection.None) { key ->
                                FlashScreen(
                                    key.flashIt,
                                    onBackEnabledChange = { enabled ->
                                        if (navigator.current() == key) flashBackEnabled = enabled
                                    },
                                    onModuleFlashFinished = {
                                        moduleViewModel.markNeedRefresh()
                                        moduleViewModel.fetchModuleList()
                                    },
                                )
                            }
                            entry<Route.ExecuteModuleAction>(swipeDismiss = swipeDismiss) { key ->
                                ExecuteModuleActionScreen(
                                    key.moduleId,
                                    key.fromShortcut
                                )
                            }
                            entry<Route.ScriptRun>(swipeDismiss = scriptRunSwipeDismiss) { key ->
                                ScriptRunScreen(
                                    key.arg,
                                    onBackEnabledChange = { enabled ->
                                        if (navigator.current() == key) scriptRunBackEnabled = enabled
                                    },
                                )
                            }
                            entry<Route.Home>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                            entry<Route.SuperUser>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                            entry<Route.Module>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                            entry<Route.Settings>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                        }
                    }

                    val currentNavDisplay by rememberUpdatedState(navDisplay)
                    val stableNavDisplay = remember { movableContentOf<Boolean> { currentNavDisplay(it) } }
                    AppBackground(contentModifier = appearanceTransition) { hasWallpaper ->
                        when (uiMode) {
                            UiMode.Material -> androidx.compose.material3.Scaffold(
                                containerColor = appPageColor()
                            ) {
                                stableNavDisplay(hasWallpaper)
                            }

                            UiMode.Miuix -> {
                                val pageBackdrop = rememberBlurBackdrop(uiStyle == UiStyle.Miuix && uiState.enableBlur && !hasWallpaper)
                                Scaffold(containerColor = appPageColor()) {
                                    CompositionLocalProvider(LocalPageBackdrop provides pageBackdrop) {
                                        GlassModalFocusHost(activeDestination = navigator.current()) {
                                            GlassMenuHost {
                                                Box(Modifier.then(if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier)) {
                                                    stableNavDisplay(hasWallpaper)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    SideEffect { contentReady = true }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intentChannel.trySend(intent)
    }
}

val LocalMainPagerState = staticCompositionLocalOf<MainPagerState> { error("LocalMainPagerState not provided") }

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun MainScreen(
    initialPage: Int = 0,
    moduleViewModel: ModuleViewModel,
    homeViewModel: HomeViewModel,
    pagerInterceptionMode: Int = PagerInterceptionMode.CrossAxis.ordinal,
    onPageChanged: (Int) -> Unit = {},
) {
    val navController = LocalNavigator.current
    val uiStyle = LocalUiStyle.current
    val enableBlur = LocalEnableBlur.current
    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val landscape = isLandscapeWindow()
    val appearance = AppearancePreferences.get(LocalContext.current)
    val landscapePosition = appearance.landscapeNavPosition
    val animateInterface = interfaceAnimationsEnabled()
    val useNavigationRail = useNavigationRail(enableFloatingBottomBar)
    val uiMode = LocalUiMode.current
    val isFullFeatured = Natives.isFullFeatured()
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val serviceMode by homeViewModel.serviceMode.collectAsStateWithLifecycle()
    val bridgeMode = serviceMode == HomeServiceMode.Bridge
    val manageSu = isFullFeatured && !bridgeMode
    val isPreview = !isFullFeatured && homeState.isRootPreview
    val glassRailState = if (useNavigationRail && !landscape && uiStyle == UiStyle.Miuix) {
        rememberMiuixNavigationRailState()
    } else {
        null
    }
    val materialRailState = if (useNavigationRail && !landscape && uiMode == UiMode.Material) {
        rememberMaterialNavigationRailState()
    } else {
        null
    }
    val railAnimating: (() -> Boolean)? = remember(glassRailState, materialRailState) {
        when {
            glassRailState != null -> ({ glassRailState.progress != if (glassRailState.expanded) 1f else 0f })
            materialRailState != null -> ({ materialRailState.isAnimating })
            else -> null
        }
    }
    val destinations = mainPagerDestinations(isFullFeatured, isPreview, bridgeMode)
    val pagerState = key(destinations) {
        rememberPagerState(initialPage = destinations.indexForSavedPage(initialPage), pageCount = { destinations.size })
    }
    val mainPagerState = rememberMainPagerState(
        pagerState = pagerState,
        destinations = destinations,
        animatePageChanges = { animateInterface },
    )
    val pagerMode = PagerInterceptionMode.entries.getOrElse(pagerInterceptionMode) {
        PagerInterceptionMode.Native
    }
    val interceptPagerGestures = pagerMode == PagerInterceptionMode.CrossAxis
    val userScrollEnabled = destinations.size > 1

    val enableNavigationBadge = LocalEnableNavigationBadge.current
    val badgeEnabled = enableNavigationBadge && manageSu
    val moduleUiState by moduleViewModel.uiState.collectAsStateWithLifecycle()

    val superUserViewModel = viewModel<SuperUserViewModel>()
    val grantedUidCount by remember(superUserViewModel) {
        superUserViewModel.uiState
            .map { state -> state.groupedApps.count { it.anyAllowSu } }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(0)

    LifecycleResumeEffect(manageSu, moduleViewModel) {
        if (manageSu) {
            val state = moduleViewModel.uiState.value
            if (!state.hasLoaded && !state.isRefreshing) {
                moduleViewModel.fetchModuleList()
            }
        }
        onPauseOrDispose {}
    }

    LaunchedEffect(manageSu, superUserViewModel) {
        if (manageSu) {
            val state = superUserViewModel.uiState.value
            if (!state.hasLoaded && !state.isRefreshing) {
                superUserViewModel.initializePreferences()
                superUserViewModel.loadAppList()
            }
        }
    }

    // Loading the app list just for a badge is too expensive; read the kernel allowlist instead.
    var superuserCount by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(isFullFeatured, grantedUidCount) {
        superuserCount = if (isFullFeatured) withContext(Dispatchers.IO) { getSuperuserCount().takeIf { it >= 0 } } else null
    }
    val managedModuleCount = moduleUiState.modules.size.takeIf { isFullFeatured && moduleUiState.hasLoaded }
    LaunchedEffect(isFullFeatured, homeState.isManager, managedModuleCount, superuserCount) {
        if (isFullFeatured) homeViewModel.updateDashboardCounts(managedModuleCount, superuserCount)
    }

    val navigationBadge = if (badgeEnabled) {
        NavigationBadgeState(
            superuserCount = superuserCount ?: 0,
            moduleEnabledCount = moduleUiState.modules.count { it.enabled },
            moduleUpdatableCount = moduleUiState.updateInfo.count { it.value.downloadUrl.isNotBlank() },
        )
    } else {
        NavigationBadgeState()
    }
    val surfaceColor = appBackgroundColor()
    val hasWallpaper = hasAppWallpaper()
    val landscapeFloating = landscape && landscapePosition != LandscapeNavPosition.Side && enableFloatingBottomBar
    val captureFloatingPage = enableFloatingBottomBar && enableBlur && !hasWallpaper && (!useNavigationRail || landscapeFloating)
    val floatingMiuixBackdrop = if ((uiStyle == UiStyle.Miuix || landscapeFloating) && captureFloatingPage && isRuntimeShaderSupported()) {
        rememberLayerBackdrop(backgroundColor = surfaceColor)
    } else null
    val floatingCouiBackdrop = if (uiStyle == UiStyle.Coui && captureFloatingPage && isCouiShaderSupported()) {
        rememberCouiLayerBackdrop {
            // The scaffold's parent color isn't included in a recorded layer.
            drawRect(surfaceColor)
            drawContent()
        }
    } else null
    val couiBackdrop = LocalCouiWallpaperBackdrop.current ?: floatingCouiBackdrop

    val settledPage = mainPagerState.pagerState.settledPage
    LaunchedEffect(destinations, settledPage) {
        onPageChanged(destinations[settledPage].ordinal)
    }

    val currentPage = mainPagerState.pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }

    MainScreenBackHandler(mainPagerState, navController)

    CompositionLocalProvider(
        LocalMainPagerState provides mainPagerState
    ) {
        val contentReady = rememberContentReady()
        val pagerFlingBehavior = flingBehavior(
            state = mainPagerState.pagerState,
            snapAnimationSpec = PagerNavigationSpringSpec,
        )
        val pagerContent = @Composable { bottomInnerPadding: Dp ->
            val capture = when {
                floatingMiuixBackdrop != null -> Modifier.layerBackdrop(floatingMiuixBackdrop)
                floatingCouiBackdrop != null -> Modifier.couiLayerBackdrop(floatingCouiBackdrop)
                else -> Modifier
            }
            Box(Modifier.fillMaxSize().then(capture)) {
                HorizontalPager(
                    modifier = Modifier
                        .then(if (uiMode == UiMode.Miuix) Modifier.focusRestorer() else Modifier)
                        .pagerGestureOverride(
                            pagerState = mainPagerState.pagerState,
                            flingBehavior = pagerFlingBehavior,
                            mode = pagerMode,
                            enabled = userScrollEnabled,
                        ),
                    state = mainPagerState.pagerState,
                    beyondViewportPageCount = if (contentReady) destinations.lastIndex else 0,
                    overscrollEffect = null,
                    userScrollEnabled = userScrollEnabled && !interceptPagerGestures,
                    pageNestedScrollConnection = if (interceptPagerGestures) {
                        PagerGestureNestedScrollConnection
                    } else {
                        pageNestedScrollConnection(
                            state = mainPagerState.pagerState,
                            orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                        )
                    },
                    flingBehavior = pagerFlingBehavior,
                ) { page ->
                    val isCurrentPage = page == settledPage
                    MainPagerPage(page, uiMode, railAnimating) {
                        when (destinations[page]) {
                            BottomBarDestination.Home -> if (contentReady || isCurrentPage) {
                                val moduleIndex = destinations.indexOf(BottomBarDestination.Module)
                                val superUserIndex = destinations.indexOf(BottomBarDestination.SuperUser)
                                HomePager(
                                    navController, bottomInnerPadding, isCurrentPage, homeViewModel,
                                    onOpenModules = if (moduleIndex < 0) null else {
                                        { mainPagerState.animateToPage(moduleIndex) }
                                    },
                                    onOpenSuperUsers = if (superUserIndex < 0) null else {
                                        { mainPagerState.animateToPage(superUserIndex) }
                                    },
                                )
                            }
                            BottomBarDestination.SuperUser -> if (contentReady || isCurrentPage) {
                                SuperUserPager(
                                    navController, bottomInnerPadding, isCurrentPage,
                                    appListOnly = !isFullFeatured,
                                )
                            }
                            BottomBarDestination.Module -> if (contentReady || isCurrentPage) {
                                ModulePager(
                                    bottomInnerPadding, isCurrentPage, moduleViewModel,
                                    preview = !isFullFeatured,
                                )
                            }
                            BottomBarDestination.Files -> if (contentReady || isCurrentPage) {
                                FileWorkspaceScreen(Route.FileWorkspace(), bottomInnerPadding, isCurrentPage, asTab = true)
                            }
                            BottomBarDestination.Setting -> if (contentReady || isCurrentPage) SettingPager(navController, bottomInnerPadding, isCurrentPage)
                        }
                    }
                }
                if (uiStyle == UiStyle.Coui && enableFloatingBottomBar && !useNavigationRail && !landscape) {
                    FloatingNavigationBarScrim(Modifier.align(Alignment.BottomCenter))
                }
            }
        }

        val currentPagerContent by rememberUpdatedState(pagerContent)
        val stablePager = remember { movableContentOf<Dp> { currentPagerContent(it) } }
        if (landscape) {
            val safeInsets = miuixSafeInsets()
            val bottomPadding = safeInsets.asPaddingValues().calculateBottomPadding()
            val nav = @Composable {
                LandscapeNavigation(navigationBadge, safeInsets, landscapePosition, landscapeFloating, floatingMiuixBackdrop) {
                    appearance.updateLandscapeNavPosition(landscapePosition.next())
                }
            }
            if (landscapePosition != LandscapeNavPosition.Side) {
                val top = landscapePosition == LandscapeNavPosition.Top
                Column(Modifier.fillMaxSize()) {
                    if (top) nav()
                    val reservedEdge = if (top) WindowInsetsSides.Top else WindowInsetsSides.Bottom
                    Box(Modifier.weight(1f).consumeWindowInsets(safeInsets.only(reservedEdge))) {
                        stablePager(if (top) bottomPadding else 0.dp)
                    }
                    if (!top) nav()
                }
            } else {
                Row(Modifier.fillMaxSize()) {
                    nav()
                    Box(Modifier.weight(1f).consumeWindowInsets(safeInsets.only(WindowInsetsSides.Start))) {
                        stablePager(bottomPadding)
                    }
                }
            }
        } else if (useNavigationRail) {
            val startInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Start)
            val navBarBottomPadding = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

            when (uiMode) {
                UiMode.Material -> androidx.compose.material3.Scaffold(
                    containerColor = appPageColor()
                ) {
                    Row {
                        if (materialRailState != null) {
                            NavigationRailMaterial(navigationBadge, materialRailState)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .consumeWindowInsets(startInsets)
                        ) {
                            stablePager(navBarBottomPadding)
                        }
                    }
                }

                UiMode.Miuix -> Scaffold(containerColor = appPageColor(), popupHost = {}) { _ ->
                    if (uiStyle == UiStyle.Coui) {
                        Row {
                            NavigationRailCoui(navigationBadge)
                            Box(Modifier.weight(1f).consumeWindowInsets(startInsets)) { stablePager(navBarBottomPadding) }
                        }
                    } else if (glassRailState != null) {
                        NavigationRailMiuix(navigationBadge, glassRailState) { stablePager(navBarBottomPadding) }
                    } else {
                        stablePager(navBarBottomPadding)
                    }
                }
            }
        } else {
            val bottomBar = @Composable {
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BottomBar(
                        floatingMiuixBackdrop = floatingMiuixBackdrop,
                        couiBackdrop = couiBackdrop,
                        navigationBadge = navigationBadge,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            when (uiMode) {
                UiMode.Material -> androidx.compose.material3.Scaffold(
                    bottomBar = bottomBar,
                    containerColor = appPageColor()
                ) { innerPadding ->
                    stablePager(innerPadding.calculateBottomPadding())
                }

                UiMode.Miuix -> Scaffold(bottomBar = bottomBar, containerColor = appPageColor(), popupHost = {}) { innerPadding ->
                    stablePager(innerPadding.calculateBottomPadding())
                }
            }
        }
    }
}

@Composable
private fun MainPagerPage(
    page: Int,
    uiMode: UiMode,
    railAnimating: (() -> Boolean)?,
    content: @Composable () -> Unit,
) {
    if (railAnimating == null) {
        content()
        return
    }

    val pagerState = LocalMainPagerState.current.pagerState
    val freeze = remember(pagerState, page, railAnimating) {
        derivedStateOf {
            kotlin.math.abs(page - pagerState.currentPage - pagerState.currentPageOffsetFraction) >= 1f && railAnimating()
        }
    }
    // Update preloaded pages at rest, before the next swipe can expose their old layout.
    val shouldFreeze = remember(freeze) { { freeze.value } }
    when (uiMode) {
        UiMode.Miuix -> WithMiuixPageRailInsets(shouldFreeze, content)
        UiMode.Material -> Box(remember(shouldFreeze) { Modifier.keepPageWidthWhileFrozen(shouldFreeze) }) { content() }
    }
}

private fun Modifier.keepPageWidthWhileFrozen(freeze: () -> Boolean): Modifier {
    var lastWidth: Constraints? = null
    return clipToBounds().layout { measurable, constraints ->
        val held = lastWidth
        val used = if (freeze() && held != null) {
            constraints.copy(minWidth = held.minWidth, maxWidth = held.maxWidth)
        } else {
            constraints.also { lastWidth = it }
        }
        val placeable = measurable.measure(used)
        layout(constraints.constrainWidth(placeable.width), placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }
}


@Composable
private fun MainScreenBackHandler(
    mainState: MainPagerState,
    navController: Navigator,
) {
    val isPagerBackHandlerEnabled by remember {
        derivedStateOf {
            navController.current() is Route.Main && navController.backStackSize() == 1 && mainState.selectedPage != 0
        }
    }

    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)

    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = isPagerBackHandlerEnabled,
        onBackCompleted = {
            mainState.animateToPage(0)
        }
    )
}
