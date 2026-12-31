package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.BottomTab
import com.example.ui.icons.AppIcons

private fun BottomTab.icon(selected: Boolean): ImageVector = when (this) {
    BottomTab.EXERCICIOS -> if (selected) AppIcons.FitnessCenterFilled else AppIcons.FitnessCenter
    BottomTab.TREINOS -> if (selected) AppIcons.ListAltFilled else AppIcons.ListAlt
    BottomTab.VISITAS -> if (selected) AppIcons.EventAvailableFilled else AppIcons.EventAvailable
    BottomTab.COMPARTILHAR -> if (selected) Icons.Filled.Share else Icons.Outlined.Share
}

private val BarHeight = 64.dp // o padrão do Material é 80

@Composable
fun FitBottomBar(
    currentTab: BottomTab,
    onTabSelected: (BottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val systemBar = NavigationBarDefaults.windowInsets.asPaddingValues().calculateBottomPadding()
    Column(modifier = modifier) {
        HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.primary)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp,
            modifier = Modifier.height(BarHeight + systemBar)
        ) {
            BottomTab.entries.forEach { tab ->
                val selected = tab == currentTab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onTabSelected(tab) },
                    icon = { Icon(imageVector = tab.icon(selected), contentDescription = null) },
                    label = {
                        // A aba atual é sublinhada a lápis
                        val pencil = MaterialTheme.colorScheme.tertiary
                        Text(
                            text = tab.title,
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = if (selected) FontWeight.Bold else null,
                            modifier = Modifier.drawBehind {
                                if (selected) drawRect(pencil, Offset(0f, size.height), Size(size.width, 2.dp.toPx()))
                            }
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                )
            }
        }
    }
}
