package com.uconnect.app.core.navigation

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import com.uconnect.app.R
import com.uconnect.app.core.theme.UConnectElevation

private data class BottomNavTab(
    val route: String,
    val label: String,
    val iconRes: Int,
    val index: Int
)

private val bottomNavTabs = listOf(
    BottomNavTab(route = "home", label = "Beranda", iconRes = R.drawable.ic_home, index = 0),
    BottomNavTab(route = "activity", label = "Aktivitas", iconRes = R.drawable.ic_calendar_month, index = 1),
    BottomNavTab(route = "discussion", label = "Diskusi", iconRes = R.drawable.ic_forum, index = 2),
    BottomNavTab(route = "profile", label = "Profil", iconRes = R.drawable.ic_person, index = 3)
)

@Composable
fun UConnectBottomNavigationBar(
    selectedIndex: Int,
    onTabIndexSelected: (Int) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = UConnectElevation.level2
    ) {
        bottomNavTabs.forEach { tab ->
            NavigationBarItem(
                selected = selectedIndex == tab.index,
                onClick = { onTabIndexSelected(tab.index) },
                icon = {
                    Icon(
                        painter = painterResource(id = tab.iconRes),
                        contentDescription = tab.label
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            )
        }
    }
}

@Composable
fun UConnectBottomNavigationBar(
    selectedRoute: String,
    onRouteSelected: (String) -> Unit
) {
    val selectedIndex = bottomNavTabs.firstOrNull { it.route == selectedRoute }?.index ?: 0
    UConnectBottomNavigationBar(
        selectedIndex = selectedIndex,
        onTabIndexSelected = { idx ->
            onRouteSelected(bottomNavTabs[idx].route)
        }
    )
}
