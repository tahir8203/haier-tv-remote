package com.remote.haiertv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import com.remote.haiertv.data.ThemeMode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.remote.haiertv.ui.MainViewModel
import com.remote.haiertv.ui.screens.AppsScreen
import com.remote.haiertv.ui.screens.CustomCodesScreen
import com.remote.haiertv.ui.screens.HomeScreen
import com.remote.haiertv.ui.screens.IrSetupScreen
import com.remote.haiertv.ui.screens.ProjectorRemoteScreen
import com.remote.haiertv.ui.screens.ProjectorSetupScreen
import com.remote.haiertv.ui.screens.RemoteScreen
import com.remote.haiertv.ui.screens.SettingsScreen
import com.remote.haiertv.ui.screens.TouchpadScreen
import com.remote.haiertv.ui.screens.WifiSetupScreen
import com.remote.haiertv.ui.theme.HaierRemoteTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App(this) }
    }
}

object Routes {
    const val HOME = "home"; const val REMOTE = "remote"; const val TOUCHPAD = "touchpad"
    const val APPS = "apps"; const val SETTINGS = "settings"; const val IR_SETUP = "ir_setup"
    const val PROJECTOR = "projector"; const val PROJECTOR_SETUP = "projector_setup"
    const val CUSTOM = "custom_codes"; const val WIFI = "wifi_setup?host={host}&adb={adb}"
    fun wifi(host: String = "", adb: Boolean = false) = "wifi_setup?host=$host&adb=$adb"
}

@Composable
private fun App(activity: ComponentActivity) {
    val vm: MainViewModel = hiltViewModel()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val dark = when (theme) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> isSystemInDarkTheme() }
    DisposableEffect(dark) {
        val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose {}
    }
    HaierRemoteTheme(theme) {
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(Unit) { vm.messages.collect { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(it) } }
        val nav = rememberNavController()
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
                NavHost(nav, startDestination = Routes.HOME) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            onOpenRemote = { nav.navigate(Routes.REMOTE) },
                            onAddWifi = { adb -> nav.navigate(Routes.wifi(adb = adb)) },
                            onAddIr = { nav.navigate(Routes.IR_SETUP) },
                            onSettings = { nav.navigate(Routes.SETTINGS) },
                            onOpenProjector = { nav.navigate(Routes.PROJECTOR) },
                            onAddProjector = { nav.navigate(Routes.PROJECTOR_SETUP) },
                        )
                    }
                    composable(Routes.PROJECTOR) {
                        ProjectorRemoteScreen(onBack = { nav.popBackStack() }, onSettings = { nav.navigate(Routes.SETTINGS) })
                    }
                    composable(Routes.PROJECTOR_SETUP) {
                        ProjectorSetupScreen(
                            onBack = { nav.popBackStack() },
                            onDone = { nav.navigate(Routes.PROJECTOR) { popUpTo(Routes.HOME) } },
                        )
                    }
                    composable(Routes.REMOTE) {
                        RemoteScreen(
                            onBack = { nav.popBackStack() },
                            onTouchpad = { nav.navigate(Routes.TOUCHPAD) },
                            onApps = { nav.navigate(Routes.APPS) },
                            onSettings = { nav.navigate(Routes.SETTINGS) },
                            onPair = { host -> nav.navigate(Routes.wifi(host = host)) },
                        )
                    }
                    composable(Routes.TOUCHPAD) { TouchpadScreen(onBack = { nav.popBackStack() }) }
                    composable(Routes.APPS) { AppsScreen(onBack = { nav.popBackStack() }) }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            onBack = { nav.popBackStack() },
                            onIrSetup = { nav.navigate(Routes.IR_SETUP) },
                            onCustomCodes = { nav.navigate(Routes.CUSTOM) },
                        )
                    }
                    composable(Routes.IR_SETUP) {
                        IrSetupScreen(
                            onBack = { nav.popBackStack() },
                            onDone = { nav.navigate(Routes.REMOTE) { popUpTo(Routes.HOME) } },
                            onUseWifi = { nav.navigate(Routes.wifi()) { popUpTo(Routes.HOME) } },
                            onCustomCodes = { nav.navigate(Routes.CUSTOM) },
                        )
                    }
                    composable(Routes.CUSTOM) { CustomCodesScreen(onBack = { nav.popBackStack() }) }
                    composable(
                        Routes.WIFI,
                        arguments = listOf(
                            navArgument("host") { type = NavType.StringType; defaultValue = "" },
                            navArgument("adb") { type = NavType.BoolType; defaultValue = false },
                        )
                    ) { entry ->
                        WifiSetupScreen(
                            initialHost = entry.arguments?.getString("host").orEmpty(),
                            adbMode = entry.arguments?.getBoolean("adb") ?: false,
                            onBack = { nav.popBackStack() },
                            onDone = { nav.navigate(Routes.REMOTE) { popUpTo(Routes.HOME) } },
                        )
                    }
                }
            }
        }
    }
}
