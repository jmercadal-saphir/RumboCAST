package com.jmercadal.rumbo

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jmercadal.rumbo.ride.RideService
import com.jmercadal.rumbo.ride.RideSession
import com.jmercadal.rumbo.ui.RumboRoot
import com.jmercadal.rumbo.ui.RumboTheme
import com.jmercadal.rumbo.ui.Tab
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var hasLocation by mutableStateOf(false)
    private var tab by mutableStateOf(Tab.MAP)
    private val snackbar = SnackbarHostState()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            refreshPermission()
            if (hasLocation) RideService.start(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // El tema es siempre oscuro: iconos de las barras del sistema siempre claros, aunque el móvil esté en modo claro.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        refreshPermission()

        setContent {
            RumboTheme {
                RumboRoot(
                    tab = tab,
                    onTab = { tab = it },
                    hasLocationPermission = hasLocation,
                    onRequestPermission = ::askPermissions,
                    snackbar = snackbar,
                )
            }
        }

        if (!hasLocation && !RideSession.prefs.askedLocationOnce) askPermissions()
        if (savedInstanceState == null) handleIntent(intent)

        // Pantalla siempre encendida mientras sigues un track.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                RideSession.activeTrack.collect { active ->
                    if (active != null) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        refreshPermission()
        if (hasLocation) RideService.start(this)
    }

    override fun onStop() {
        super.onStop()
        // Si no navegas ni grabas, no hace falta el GPS con la app cerrada.
        if (!isChangingConfigurations && !RideSession.needsLocationInBackground) RideService.stop(this)
    }

    private fun refreshPermission() {
        hasLocation = RideService.hasLocationPermission(this)
    }

    private fun askPermissions() {
        val prefs = RideSession.prefs
        val canAskAgain = !prefs.askedLocationOnce ||
            shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
        if (!canAskAgain) {
            // Android ya no deja volver a preguntar: abrir los ajustes de la app.
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
            return
        }
        prefs.askedLocationOnce = true
        val permissions = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }

    /** Un GPX abierto desde otra app (gestor de archivos, WhatsApp, correo...). */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        lifecycleScope.launch {
            runCatching { RideSession.importAndFollow(contentResolver, uri) }
                .onSuccess {
                    tab = Tab.MAP
                    snackbar.showSnackbar("Siguiendo: ${it.name}")
                }
                .onFailure { snackbar.showSnackbar("No se pudo abrir el GPX: ${it.message}") }
        }
    }
}
