package com.yunx.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yunx.app.ui.navigation.MainTab

@Composable
fun LiquidGlassBottomBar(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = MainTab.values().toList()
    val isDark = isSystemInDarkTheme()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val fillTop = if (isDark) Color(0x2EFFFFFF) else Color(0x8CFFFFFF)
    val fillBottom = if (isDark) Color(0x14FFFFFF) else Color(0x4DFFFFFF)
    val glassBorder = if (isDark) Color(0x3DFFFFFF) else Color(0xCCFFFFFF)
    val pillTop = if (isDark) Color(0x33FFFFFF) else Color(0xE6FFFFFF)
    val pillBottom = if (isDark) Color(0x1AFFFFFF) else Color(0x99FFFFFF)
    val pillBorder = if (isDark) Color(0x2BFFFFFF) else Color(0xFFFFFFFF)
    val sheen = if (isDark) Color(0x66FFFFFF) else Color(0xFFFFFFFF)

    val shape = RoundedCornerShape(32.dp)
    val pillShape = RoundedCornerShape(26.dp)
    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val cellWidth = maxWidth / tabs.size
        val targetX = cellWidth * (if (rtl) tabs.size - 1 - selectedIndex else selectedIndex)
        val pillX by animateDpAsState(
            targetValue = targetX,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = 420f,
                visibilityThreshold = 0.5.dp
            ),
            label = "liquidGlassPill"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(elevation = 16.dp, shape = shape, clip = false)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(fillTop, fillBottom)))
                .border(1.dp, glassBorder, shape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, sheen, Color.Transparent)
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .padding(6.dp)
                    .width(cellWidth - 12.dp)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = pillX.toPx() }
                    .clip(pillShape)
                    .background(Brush.verticalGradient(listOf(pillTop, pillBottom)))
                    .border(1.dp, pillBorder, pillShape)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab == currentTab
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.06f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = 520f
                        ),
                        label = "liquidGlassTabScale"
                    )
                    val tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(role = Role.Tab, onClick = { onTabSelected(tab) })
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = stringResource(tab.titleRes),
                            modifier = Modifier.size(22.dp),
                            tint = tint
                        )
                        Spacer(modifier = Modifier.height(1.dp))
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
        // ci trigger
    }
}
