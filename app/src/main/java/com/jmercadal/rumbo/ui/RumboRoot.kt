package com.jmercadal.rumbo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.jmercadal.rumbo.grupo.GroupScreen
import com.jmercadal.rumbo.map.MapScreen
import com.jmercadal.rumbo.offline.OfflineScreen
import com.jmercadal.rumbo.tracks.TracksScreen

enum class Tab(val label: String, val icon: ImageVector) {
    MAP("Mapa", Icons.Filled.Map),
    TRACKS("Tracks", Icons.Filled.Route),
    GROUP("Grupo", Icons.Filled.Groups),
    OFFLINE("Offline", Icons.Filled.CloudDownload),
}

@Composable
fun RumboRoot(
    tab: Tab,
    onTab: (Tab) -> Unit,
    hasLocationPermission: Boolean,
    onRequestPermission: () -> Unit,
    snackbar: SnackbarHostState,
) {
    BackHandler(enabled = tab != Tab.MAP) { onTab(Tab.MAP) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = { onTab(t) },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            // El mapa siempre está debajo: así no se pierde la posición al cambiar de pestaña.
            MapScreen(hasLocationPermission, onRequestPermission, snackbar)
            when (tab) {
                Tab.TRACKS -> TracksScreen(snackbar, onFollow = { onTab(Tab.MAP) })
                Tab.GROUP -> GroupScreen(snackbar, onShowMap = { onTab(Tab.MAP) })
                Tab.OFFLINE -> OfflineScreen(snackbar)
                Tab.MAP -> Unit
            }
        }
    }
}
