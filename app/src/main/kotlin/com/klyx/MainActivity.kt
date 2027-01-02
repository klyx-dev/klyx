package com.klyx

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.klyx.core.App
import com.klyx.core.io.FilePickers
import com.klyx.core.io.FileRef
import com.klyx.core.log
import com.klyx.core.settings.SettingsStore
import com.klyx.core.settings.ThemeMode
import com.klyx.core.warn
import com.klyx.ui.theme.KlyxTheme
import com.klyx.v2.MainScreen
import com.klyx.v2.workspace.SessionManager
import com.klyx.v2.workspace.Workspace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File

@SuppressLint("UseKtx")
class MainActivity : ComponentActivity() {

    internal var storagePermissionGranted by mutableStateOf(false)
        private set

    private val storagePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val readGranted = permissions[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        val writeGranted = permissions[Manifest.permission.WRITE_EXTERNAL_STORAGE] == true

        if (readGranted && writeGranted) {
            storagePermissionGranted = true
            handleIntent(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        log("MainActivity.onCreate")

        App.global.declare(this)
        FilePickers.init(this)

        setContent {
            val settingsStore: SettingsStore = koinInject()
            val settings by settingsStore.settings.collectAsState()
            val isSystemDark = isSystemInDarkTheme()
            val darkMode by remember {
                derivedStateOf {
                    when (settings.appearance.themeMode) {
                        ThemeMode.Dark -> true
                        ThemeMode.Light -> false
                        ThemeMode.System -> isSystemDark
                    }
                }
            }

            LaunchedEffect(darkMode) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        darkScrim = 0,
                        lightScrim = 0,
                        detectDarkMode = { darkMode }
                    ),
                    navigationBarStyle = SystemBarStyle.auto(
                        darkScrim = 0,
                        lightScrim = 0,
                        detectDarkMode = { darkMode }
                    )
                )
            }

            KlyxTheme(
                darkTheme = darkMode,
                dynamicColor = settings.appearance.dynamicColor
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides MaterialTheme.colorScheme.onSurface
                    ) {
                        MainScreen()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        App.global.declare(this)
        storagePermissionGranted = hasStorageAccess()
        handleIntent(intent)
    }

    fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        } else {
            storagePermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    private fun hasLegacyStoragePermissions(): Boolean {
        val read = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        val write = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        return read && write
    }

    private fun hasStorageAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            hasLegacyStoragePermissions()
        }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        val uri = intent.data

        if (uri?.scheme == "klyx") {
            if (intent.action == Intent.ACTION_VIEW && !storagePermissionGranted && !hasStorageAccess()) return
            setIntent(Intent())
            if (intent.action == Intent.ACTION_VIEW) handleDeepLink(uri.toString()) { File(it).createNewFile() }
            return
        }

        if (intent.action == Intent.ACTION_VIEW || intent.action == Intent.ACTION_EDIT) {
            if (uri != null) {
                persistUriPermissionIfAvailable(intent, uri)
                val file = FileRef(uri)
                val app = App.global
                app.backgroundScope.launch {
                    try {
                        app.get<SessionManager>().restoreIfNeeded()
                        app.get<Workspace>().openFile(
                            file = file,
                            select = true,
                            preview = false,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        warn("Could not open intent URI $uri", e)
                    }
                }
            }
            setIntent(Intent())
        }
    }

    private fun persistUriPermissionIfAvailable(intent: Intent, uri: Uri) {
        if (uri.scheme != "content") return
        if ((intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) == 0) return
        val accessFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        try {
            contentResolver.takePersistableUriPermission(uri, accessFlags)
        } catch (e: Exception) {
            warn("Could not retain access to opened URI $uri", e)
        }
    }
}
