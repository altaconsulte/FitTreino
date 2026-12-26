package com.example.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.BottomTab

@Composable
fun FitBottomBar(
    currentTab: BottomTab,
    onTabSelected: (BottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier,
        windowInsets = WindowInsets.navigationBars,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp
    ) {
        NavigationBarItem(
            selected = currentTab == BottomTab.EXERCICIOS,
            onClick = { onTabSelected(BottomTab.EXERCICIOS) },
            icon = {
                Icon(
                    imageVector = if (currentTab == BottomTab.EXERCICIOS) Icons.Filled.FitnessCenter else Icons.Outlined.FitnessCenter,
                    contentDescription = "Exercícios"
                )
            },
            label = {
                Text(
                    text = "Exercícios",
                    fontWeight = if (currentTab == BottomTab.EXERCICIOS) FontWeight.Bold else FontWeight.Normal
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.testTag("tab_exercicios")
        )

        NavigationBarItem(
            selected = currentTab == BottomTab.TREINOS,
            onClick = { onTabSelected(BottomTab.TREINOS) },
            icon = {
                Icon(
                    imageVector = if (currentTab == BottomTab.TREINOS) Icons.Filled.PlayCircle else Icons.Outlined.PlayCircleOutline,
                    contentDescription = "Treinos"
                )
            },
            label = {
                Text(
                    text = "Treinos",
                    fontWeight = if (currentTab == BottomTab.TREINOS) FontWeight.Bold else FontWeight.Normal
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.testTag("tab_treinos")
        )

        NavigationBarItem(
            selected = currentTab == BottomTab.COMPARTILHAR,
            onClick = { onTabSelected(BottomTab.COMPARTILHAR) },
            icon = {
                Icon(
                    imageVector = if (currentTab == BottomTab.COMPARTILHAR) Icons.Filled.Share else Icons.Outlined.Share,
                    contentDescription = "Compartilhar"
                )
            },
            label = {
                Text(
                    text = "Compartilhar",
                    fontWeight = if (currentTab == BottomTab.COMPARTILHAR) FontWeight.Bold else FontWeight.Normal
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.testTag("tab_compartilhar")
        )
    }
}
