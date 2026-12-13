package me.weishu.kernelsu.ui.component.bottombar

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.LocalMainPagerState
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.screen.appearance.wallpaperBarColor
import me.weishu.kernelsu.ui.theme.LocalEnableFloatingBottomBar
import io.github.suqi8.coui.kmp.basic.NavigationBar as CouiNavigationBar
import io.github.suqi8.coui.kmp.basic.NavigationBarItem as CouiNavigationBarItem
import io.github.suqi8.coui.kmp.basic.NavigationRail as CouiNavigationRail
import io.github.suqi8.coui.kmp.basic.NavigationRailItem as CouiNavigationRailItem
import me.weishu.kernelsu.ui.util.shouldShowSplitPane
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.utils.springAnimateToPage

class MainPagerState(
    val pagerState: PagerState,
    val destinations: List<BottomBarDestination>,
    private val coroutineScope: CoroutineScope,
    private val animatePageChanges: () -> Boolean,
) {
    var selectedPage by mutableIntStateOf(pagerState.currentPage)
        private set

    var isNavigating by mutableStateOf(false)
        private set

    private var navJob: Job? = null

    fun animateToPage(targetIndex: Int) {
        if (targetIndex == selectedPage) return

        navJob?.cancel()

        selectedPage = targetIndex
        isNavigating = true

        navJob = coroutineScope.launch {
            val myJob = coroutineContext.job
            try {
                if (animatePageChanges()) {
                    pagerState.springAnimateToPage(targetIndex)
                } else {
                    pagerState.scrollToPage(targetIndex)
                }
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != targetIndex) {
                        selectedPage = pagerState.currentPage
                    }
                }
            }
        }
    }

    fun syncPage() {
        if (!isNavigating && selectedPage != pagerState.currentPage) {
            selectedPage = pagerState.currentPage
        }
    }
}

@Composable
fun rememberMainPagerState(
    pagerState: PagerState,
    destinations: List<BottomBarDestination>,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
    animatePageChanges: () -> Boolean = { true },
): MainPagerState {
    val latest = androidx.compose.runtime.rememberUpdatedState(animatePageChanges)
    return remember(pagerState, destinations, coroutineScope) {
        MainPagerState(pagerState, destinations, coroutineScope) { latest.value() }
    }
}

internal fun mainPagerDestinations(fullFeatured: Boolean, preview: Boolean = false): List<BottomBarDestination> =
    if (fullFeatured || preview) BottomBarDestination.entries
    else listOf(BottomBarDestination.Home, BottomBarDestination.Setting)

internal fun List<BottomBarDestination>.indexForSavedPage(page: Int): Int =
    indexOfFirst { it.ordinal == page }.coerceAtLeast(0)

@Immutable
data class NavigationBadgeState(
    val superuserCount: Int = 0,
    val moduleEnabledCount: Int = 0,
    val moduleUpdatableCount: Int = 0,
)

internal enum class BadgeTone { Alert, Accent }

@Immutable
internal data class NavBadge(val count: Int, val tone: BadgeTone)

internal fun badgeFor(index: Int, state: NavigationBadgeState): NavBadge? = when (index) {
    BottomBarDestination.SuperUser.ordinal ->
        state.superuserCount.takeIf { it > 0 }?.let { NavBadge(it, BadgeTone.Accent) }

    BottomBarDestination.Module.ordinal -> when {
        state.moduleUpdatableCount > 0 -> NavBadge(state.moduleUpdatableCount, BadgeTone.Alert)
        state.moduleEnabledCount > 0 -> NavBadge(state.moduleEnabledCount, BadgeTone.Accent)
        else -> null
    }

    else -> null
}

@Composable
fun useNavigationRail(enableFloatingBottomBar: Boolean): Boolean {
    return shouldShowSplitPane() && !(LocalUiStyle.current != UiStyle.Material && enableFloatingBottomBar)
}

@Composable
fun BottomBar(
    blurBackdrop: LayerBackdrop?,
    backdrop: Backdrop,
    navigationBadge: NavigationBadgeState,
    modifier: Modifier = Modifier,
) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> {
            val pager = LocalMainPagerState.current
            val floating = LocalEnableFloatingBottomBar.current
            val frame = if (floating) modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp)
                .widthIn(max = 440.dp).clip(RoundedCornerShape(28.dp)) else modifier
            Box(frame) {
                CouiNavigationBar(
                    color = wallpaperBarColor(appBackgroundColor(), bottom = true),
                    showDivider = !floating,
                    defaultWindowInsetsPadding = !floating,
                ) {
                    pager.destinations.forEachIndexed { index, item ->
                        CouiNavigationBarItem(pager.selectedPage == index, { pager.animateToPage(index) }, item.icon,
                            appearanceLabel(item.label), badge = badgeFor(item.ordinal, navigationBadge)?.count)
                    }
                }
            }
        }
        UiStyle.Miuix -> BottomBarMiuix(blurBackdrop, backdrop, navigationBadge, modifier)
        UiStyle.Material -> BottomBarMaterial(navigationBadge, modifier)
    }
}

@Composable
internal fun NavigationRailCoui(navigationBadge: NavigationBadgeState) {
    val pager = LocalMainPagerState.current
    CouiNavigationRail {
        pager.destinations.forEachIndexed { index, item ->
            CouiNavigationRailItem(pager.selectedPage == index, { pager.animateToPage(index) }, item.icon,
                appearanceLabel(item.label), badge = badgeFor(item.ordinal, navigationBadge)?.count)
        }
    }
}
