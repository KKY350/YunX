package com.yunx.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.catalog.components.LiquidBottomTab
import com.kyant.backdrop.catalog.components.LiquidBottomTabs
import com.yunx.app.ui.navigation.MainTab

/**
 * 液态玻璃底部导航（完整版）——包装 Kyant0/AndroidLiquidGlass 的 LiquidBottomTabs：
 * 真背景采样 + vibrancy/blur/lens 折射 + 高光/阴影/内阴影 + 胶囊弹簧拖拽。
 *
 * [backdrop] 由 MainScreen 创建，主界面内容通过 layerBackdrop(backdrop) 采样。
 */
@Composable
fun LiquidGlassBottomBar(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    backdrop: Backdrop
) {
    val tabs = MainTab.values()
    val selectedAccent = Color(0xFF0088FF)

    // 必须保持 lambda 实例稳定：LiquidBottomTabs 内部用它做 remember/LaunchedEffect 的 key。
    // 若每次重组都传新 lambda，内部选中态会被重建，点击后胶囊动画可能收不到状态变化。
    val currentTabState = rememberUpdatedState(currentTab)
    val selectedTabIndex = remember { { currentTabState.value.ordinal } }

    LiquidBottomTabs(
        selectedTabIndex = selectedTabIndex,
        onTabSelected = { onTabSelected(tabs[it]) },
        backdrop = backdrop,
        tabsCount = tabs.size,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
    ) {
        tabs.forEach { tab ->
            LiquidBottomTab(
                onClick = { onTabSelected(tab) }
            ) {
                val selected = currentTab == tab
                val tint = if (selected) selectedAccent
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.titleRes),
                    modifier = Modifier.size(22.dp),
                    tint = tint
                )
                Text(
                    text = stringResource(tab.titleRes),
                    color = tint,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 采样宿主：把主界面内容写进 [backdrop]，玻璃才能折射到下面的东西。
 */
@Composable
fun LiquidGlassContentHost(
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .layerBackdrop(backdrop)
    ) {
        content()
    }
}
