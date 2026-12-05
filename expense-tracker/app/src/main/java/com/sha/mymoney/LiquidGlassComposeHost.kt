package com.sha.mymoney

import android.content.Context
import android.view.ViewGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

private val glassTabLabels = listOf("Records", "Analysis", "Budgets", "Accounts", "Categories", "Bills")
private val glassTabGlyphs = listOf("▤", "◔", "◎", "▣", "◈", "▧")

fun createLiquidGlassComposeHost(
    context: Context,
    legacyContent: ViewGroup,
    selectedIndex: Int,
    accentColor: Int,
    darkTheme: Boolean,
    isAbout: Boolean,
    onTabSelected: (Int) -> Unit,
    onAboutClick: () -> Unit
): ComposeView = ComposeView(context).apply {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    setContent {
        LiquidGlassComposeRoot(
            legacyContent = legacyContent,
            selectedIndex = selectedIndex,
            accent = Color(accentColor),
            darkTheme = darkTheme,
            isAbout = isAbout,
            onTabSelected = onTabSelected,
            onAboutClick = onAboutClick
        )
    }
}

@Composable
private fun LiquidGlassComposeRoot(
    legacyContent: ViewGroup,
    selectedIndex: Int,
    accent: Color,
    darkTheme: Boolean,
    isAbout: Boolean,
    onTabSelected: (Int) -> Unit,
    onAboutClick: () -> Unit
) {
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { legacyContent },
            modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)
        )
        LiquidGlassComposeHeader(
            backdrop = backdrop,
            accent = accent,
            darkTheme = darkTheme,
            isAbout = isAbout,
            onClick = onAboutClick,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)
        )
        LiquidGlassComposeNavigation(
            backdrop = backdrop,
            selectedIndex = selectedIndex,
            accent = accent,
            darkTheme = darkTheme,
            onTabSelected = onTabSelected,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 18.dp)
        )
    }
}


@Composable
private fun LiquidGlassComposeHeader(
    backdrop: com.kyant.backdrop.Backdrop,
    accent: Color,
    darkTheme: Boolean,
    isAbout: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surface = if (darkTheme) Color(0xCC172338) else Color(0xCCF8FBFF)
    Row(
        modifier = modifier
            .height(54.dp)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { RoundedCornerShape(24.dp) },
                effects = {
                    vibrancy()
                    blur(16.dp.toPx())
                    lens(16.dp.toPx(), 24.dp.toPx(), chromaticAberration = true)
                },
                onDrawSurface = { drawRect(surface) }
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = "LoganTech",
            style = TextStyle(color = if (darkTheme) Color.White else Color(0xFF17263A), fontSize = 19.sp, fontWeight = FontWeight.Bold)
        )
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        BasicText(
            text = if (isAbout) "← BACK" else "ⓘ ABOUT",
            modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
            style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun LiquidGlassComposeNavigation(
    backdrop: com.kyant.backdrop.Backdrop,
    selectedIndex: Int,
    accent: Color,
    darkTheme: Boolean,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(28.dp)
    val surface = if (darkTheme) Color(0xCC172338) else Color(0xCCF8FBFF)
    Row(
        modifier = modifier
            .height(72.dp)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(17.dp.toPx())
                    lens(18.dp.toPx(), 28.dp.toPx(), chromaticAberration = true)
                },
                onDrawSurface = { drawRect(surface) }
            )
            .padding(horizontal = 5.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        glassTabLabels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val scale = animateFloatAsState(
                targetValue = if (selected) 1f else 0.94f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
                label = "liquid-tab-scale-$index"
            )
            val tint = if (selected) accent else if (darkTheme) Color(0xFFD7E2F2) else Color(0xFF53647A)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(2.dp)
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RoundedCornerShape(22.dp) },
                        effects = {
                            vibrancy()
                            blur(5.dp.toPx())
                            lens(10.dp.toPx(), 15.dp.toPx())
                        },
                        onDrawSurface = {
                            if (selected) drawRect(accent.copy(alpha = 0.17f))
                        }
                    )
                    .clickable { onTabSelected(index) },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.foundation.layout.Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    BasicText(
                        text = glassTabGlyphs[index],
                        style = TextStyle(
                            color = tint,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier
                    )
                    BasicText(
                        text = label,
                        style = TextStyle(
                            color = tint,
                            fontSize = 9.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    )
                }
            }
        }
    }
}
