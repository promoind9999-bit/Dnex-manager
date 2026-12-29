package com.dnex.manager

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.dnex.manager.data.local.DeviceProfileDetector
import com.dnex.manager.data.local.StoragePermissionHelper
import com.dnex.manager.ui.i18n.LocalAppStrings
import com.dnex.manager.ui.i18n.stringsFor
import com.dnex.manager.ui.navigation.DnexApp
import com.dnex.manager.ui.state.MainViewModel
import com.dnex.manager.ui.theme.DnexTheme

/**
 * Extends FragmentActivity so BiometricPrompt works seamlessly on supported phones/tablets.
 */
class MainActivity : FragmentActivity() {

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            appContext = applicationContext,
            container = (application as DnexApplication).container
        )
    }

    private val allFilesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        mainViewModel.refreshPermissionState(promptIfMissing = false)
    }

    private val legacyPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        mainViewModel.refreshPermissionState(promptIfMissing = false)
    }

    private val safTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {
                }
            }
            mainViewModel.saveSafTreeUri(uri.toString())
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Notifications are optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val preset by mainViewModel.themePreset.collectAsState()
            val language by mainViewModel.appLanguage.collectAsState()
            val config = LocalConfiguration.current
            val profile = DeviceProfileDetector.detect(this, config.screenWidthDp)

            CompositionLocalProvider(LocalAppStrings provides stringsFor(language)) {
                DnexTheme(preset = preset) {
                    DnexApp(
                        mainViewModel = mainViewModel,
                        deviceProfile = profile,
                        onRequestAllFilesAccess = ::requestStorageAccess,
                        onLaunchSafPicker = { safTreeLauncher.launch(null) }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mainViewModel.refreshPermissionState(promptIfMissing = false)
        mainViewModel.refreshShizukuStatus()
    }

    override fun onStop() {
        super.onStop()
        // Auto-lock encrypted vault whenever the app leaves the foreground
        if (!isChangingConfigurations) {
            mainViewModel.autoLockVaultOnBackground()
        }
    }

    private fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            allFilesLauncher.launch(StoragePermissionHelper.createAllFilesAccessIntent(this))
        } else {
            legacyPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }
}
