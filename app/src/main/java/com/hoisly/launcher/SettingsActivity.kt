package com.hoisly.launcher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.ui.glass.glassStyle
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.settings.AppLanguage
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.island.IslandAccess
import com.hoisly.launcher.ui.icon.IconLoader
import com.hoisly.launcher.ui.icon.LocalIconLoader
import com.hoisly.launcher.ui.onboarding.OnboardingFlow
import com.hoisly.launcher.ui.onboarding.OnboardingMode
import com.hoisly.launcher.ui.settings.SettingsActions
import com.hoisly.launcher.ui.settings.SettingsApp
import com.hoisly.launcher.ui.settings.SettingsRoute
import com.hoisly.launcher.ui.settings.SettingsViewModel
import com.hoisly.launcher.ui.theme.AccentColors
import com.hoisly.launcher.ui.theme.LocalAccent
import com.hoisly.launcher.ui.theme.Tokens
import kotlin.math.roundToInt

/**
 * Launcher settings. This is the activity behind the "Hoisly Launcher" icon in the app grid,
 * the same way iOS27L exposes its settings as a regular app.
 */
class SettingsActivity : ComponentActivity(), SettingsActions {

    private val vm: SettingsViewModel by viewModels()
    private val roleManager: RoleManager by lazy { getSystemService(RoleManager::class.java) }

    override var isDefaultHome: Boolean by mutableStateOf(false)
        private set
    override var hasWallpaperAccess: Boolean by mutableStateOf(false)
        private set
    override var isHomeRoleAvailable: Boolean by mutableStateOf(true)
        private set
    override val versionName: String by lazy {
        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
    }

    private val requestHomeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshSystemState()
        // Some OEM builds (MIUI included) ignore the role request: fall back to the system picker.
        if (!isDefaultHome) runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
    }

    private val requestWallpaperMedia = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refreshSystemState()
        if (granted && (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R || WallpaperBlur.canReadWallpaperFile(this))) vm.refreshGlass() else openAllFilesAccess()
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val iconSizePx = (Tokens.IconSize.value * resources.displayMetrics.density).roundToInt()
        val iconLoader = IconLoader(this, iconSizePx, vm.settings)
        val initialRoute = when (intent.getStringExtra(EXTRA_ROUTE)) {
            ROUTE_WEATHER -> SettingsRoute.Weather
            ROUTE_KEYBOARD -> SettingsRoute.Keyboard
            ROUTE_PRESETS -> SettingsRoute.HomeSetups
            ROUTE_SMITH -> SettingsRoute.SmithWidgets
            else -> null
        }

        setContent { com.hoisly.launcher.ui.theme.HoislyFontScope {
            val settings by vm.settings.state.collectAsStateWithLifecycle()
            val glass by vm.glass.collectAsStateWithLifecycle()
            val wallpaperVersion = com.hoisly.launcher.ui.glass.rememberWallpaperVersion()
            androidx.compose.runtime.LaunchedEffect(wallpaperVersion) { vm.refreshGlassFor(wallpaperVersion) }
            CompositionLocalProvider(
                LocalSettingsState provides settings,
                LocalGlassSource provides null, // settings never sample the wallpaper
                LocalIconLoader provides iconLoader,
                LocalGlassStyle provides settings.glassStyle(),
                LocalAccent provides AccentColors.resolve(settings.dynamicColor, iconLoader.wallpaperColor),
            ) {
                // First launch: the setup, unless opened on a given screen (e.g. from a widget).
                com.hoisly.launcher.ui.performance.PerformanceShockwaveHost {
                    Crossfade(settings.onboardingDone || initialRoute != null, label = "onboarding") { setUp ->
                        if (setUp) {
                            SettingsApp(vm, actions = this, initialRoute = initialRoute)
                        } else {
                            OnboardingFlow(vm, actions = this, OnboardingMode.Full, onFinish = ::completeOnboarding)
                        }
                    }
                }
            }
         }}
    }

    override fun onResume() {
        super.onResume()
        val hadAccess = hasWallpaperAccess
        refreshSystemState()
        if (!hadAccess && hasWallpaperAccess) vm.refreshGlass()
    }

    private fun refreshSystemState() {
        isDefaultHome = roleManager.isRoleHeld(RoleManager.ROLE_HOME)
        isHomeRoleAvailable = roleManager.isRoleAvailable(RoleManager.ROLE_HOME)
        hasWallpaperAccess = WallpaperBlur.hasAccess()
        IslandAccess.refresh(this)
    }

    override fun requestDefaultHome() {
        if (isDefaultHome || !roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } else {
            requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        }
    }

    override fun requestWallpaperAccess() {
        // Every Android version: ask Photos first, All files access only if that is not enough.
        if (!WallpaperBlur.hasMediaPermission(this)) {
            requestWallpaperMedia.launch(WallpaperBlur.mediaPermission())
        } else {
            openAllFilesAccess()
        }
    }

    private fun openAllFilesAccess() {
        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, "package:$packageName".toUri())
        runCatching { startActivity(intent) }
            .onFailure { runCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
    }



    override fun setAppLanguage(tag: String?) {
        AppLanguage.set(this, tag)
    }

    override fun requestIslandWindowAccess(): Unit {
        // Apps can only open the list; the Island service is under "Downloaded apps" there.
        openIslandAccess(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    override fun openIslandAppInfo(): Unit {
        openIslandAccess(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
    }

    override fun requestIslandMusicAccess(): Unit {
        // Not granted yet: the special-access list, including the OEM's entry flow. Granted: the
        // listener's own page, where the allowed notification types (ongoing, alerting) live.
        val granted = IslandAccess.read(this).notifications
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, IslandAccess.component(this).flattenToString())
        if (granted && detail.resolveActivity(packageManager) != null) openIslandAccess(detail)
        else openIslandAccess(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    override fun reconnectIsland(): Unit {
        runCatching { IslandAccess.requestConnection(this) }
            .onFailure { android.widget.Toast.makeText(this, R.string.island_access_unavailable, android.widget.Toast.LENGTH_SHORT).show() }
    }

    private fun openIslandAccess(intent: Intent) {
        runCatching { startActivity(intent) }
            .onFailure { android.widget.Toast.makeText(this, R.string.island_access_unavailable, android.widget.Toast.LENGTH_SHORT).show() }
    }

    /**
     * Saves that the setup is done and shows the home screen when Hoisly is the home app. Otherwise
     * Home would open another launcher, so the settings stay open (with "Finish Setting Up").
     */
    override fun completeOnboarding() {
        // Factory look: wallpaper (Liquid glass is already the default), so the very first Home already renders the glass.
        com.hoisly.launcher.ui.glass.FactoryWallpaper.apply(this)
        vm.settings.completeOnboarding()
        if (isDefaultHome) {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    companion object {
        /** Opens settings on a given screen, e.g. from a widget. */
        const val EXTRA_ROUTE: String = "com.hoisly.launcher.extra.ROUTE"
        const val ROUTE_WEATHER: String = "weather"
        const val ROUTE_KEYBOARD: String = "keyboard"
        const val ROUTE_PRESETS: String = "presets"
        const val ROUTE_SMITH: String = "smith"
    }
}
