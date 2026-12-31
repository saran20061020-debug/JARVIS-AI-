package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalJarvisPalette

enum class JarvisTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    HOME("Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    CHAT("History", Icons.Rounded.History, Icons.Outlined.History, "nav_chat"),
    TASKS("Alert", Icons.Rounded.Notifications, Icons.Outlined.NotificationsNone, "nav_tasks"),
    SETTINGS("Assistant", Icons.Rounded.SmartToy, Icons.Outlined.SmartToy, "nav_settings"),
}

@Composable
fun JarvisBottomBar(
    currentTab: JarvisTab,
    isListening: Boolean,
    onSelectTab: (JarvisTab) -> Unit,
    onVoiceTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalJarvisPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.dockBg.copy(alpha = 0.96f))
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = palette.divider.copy(alpha = 0.9f), thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                DockItem(
                    tab = JarvisTab.HOME,
                    selected = currentTab == JarvisTab.HOME,
                    onClick = { onSelectTab(JarvisTab.HOME) },
                    modifier = Modifier.weight(1f),
                )
                DockItem(
                    tab = JarvisTab.CHAT,
                    selected = currentTab == JarvisTab.CHAT,
                    onClick = { onSelectTab(JarvisTab.CHAT) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.size(64.dp))
                DockItem(
                    tab = JarvisTab.TASKS,
                    selected = currentTab == JarvisTab.TASKS,
                    onClick = { onSelectTab(JarvisTab.TASKS) },
                    modifier = Modifier.weight(1f),
                )
                DockItem(
                    tab = JarvisTab.SETTINGS,
                    selected = currentTab == JarvisTab.SETTINGS,
                    onClick = { onSelectTab(JarvisTab.SETTINGS) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Centered glowing blue-violet circular voice button matching right mockup
        Box(
            modifier = Modifier
                .offset(y = (-6).dp)
                .size(56.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = CircleShape,
                    ambientColor = palette.micGradStart,
                    spotColor = palette.micGradEnd,
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = if (isListening) {
                            listOf(palette.primary, palette.tertiary)
                        } else {
                            listOf(palette.micGradStart, palette.micGradEnd)
                        },
                    ),
                )
                .border(1.5.dp, palette.primary.copy(alpha = 0.65f), CircleShape)
                .testTag("bottom_voice_button")
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.cd_voice_mic),
                    onClick = onVoiceTap,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                contentDescription = stringResource(R.string.cd_voice_mic),
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun DockItem(
    tab: JarvisTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalJarvisPalette.current
    val tint = if (selected) palette.primary else palette.inkMuted.copy(alpha = 0.72f)
    Column(
        modifier = modifier
            .height(56.dp)
            .testTag(tab.tag)
            .clickable(role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.2.sp),
            color = tint,
            maxLines = 1,
        )
    }
}
