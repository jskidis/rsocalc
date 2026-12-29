package com.skidis.rsocalc.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skidis.rsocalc.service.CostSettingsRepository
import com.skidis.rsocalc.service.OfferAccessibilityService
import com.skidis.rsocalc.service.OfferLogRepository

enum class AppScreen {
    Main,
    Logging,
    Costs,
    Locations
}

val PROFILE_OPTIONS = listOf(
    "Auto",
    "Evening Commute",
    "Mid Evening",
    "Late Night",
    "After Hours"
)

@Composable
fun RsoCalcApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repository = remember { OfferLogRepository(context) }

    var currentScreen by remember { mutableStateOf(AppScreen.Main) }
    var serviceEnabled by remember { mutableStateOf(isOfferServiceEnabled(context)) }
    var lastOfferSummary by remember { mutableStateOf(repository.getLastOfferSummary()) }

    var overlayEnabled by remember {
        mutableStateOf(
            OfferAccessibilityService.isOverlayEnabled(context) &&
                Settings.canDrawOverlays(context)
        )
    }

    // Placeholder states for upcoming cards (#7, #9/#10)
    var audioEnabled by remember { mutableStateOf(false) }
    var selectedProfile by remember { mutableStateOf(PROFILE_OPTIONS.first()) }

    val costRepository = remember { CostSettingsRepository(context) }

    fun refreshMainState() {
        serviceEnabled = isOfferServiceEnabled(context)
        val hasOverlayPermission = Settings.canDrawOverlays(context)
        val prefOverlayEnabled = OfferAccessibilityService.isOverlayEnabled(context)
        if (prefOverlayEnabled && !hasOverlayPermission) {
            OfferAccessibilityService.setOverlayEnabled(context, false)
            overlayEnabled = false
        } else {
            overlayEnabled = prefOverlayEnabled
        }
        lastOfferSummary = repository.getLastOfferSummary()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshMainState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(currentScreen) {
        if (currentScreen == AppScreen.Main) {
            refreshMainState()
        }
    }

    BackHandler(enabled = currentScreen != AppScreen.Main) {
        currentScreen = AppScreen.Main
    }

    when (currentScreen) {
        AppScreen.Main -> MainScreen(
            serviceEnabled = serviceEnabled,
            onOpenAccessibilitySettings = {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            overlayEnabled = overlayEnabled,
            onOverlayEnabledChange = { enable ->
                if (enable && !Settings.canDrawOverlays(context)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                } else {
                    OfferAccessibilityService.setOverlayEnabled(context, enable)
                    overlayEnabled = enable
                }
            },
            audioEnabled = audioEnabled,
            onAudioEnabledChange = { audioEnabled = it },
            selectedProfile = selectedProfile,
            onProfileSelected = { selectedProfile = it },
            lastOfferSummary = lastOfferSummary,
            onNavigate = { currentScreen = it }
        )
        AppScreen.Logging -> LoggingScreen(
            repository = repository,
            onBack = { currentScreen = AppScreen.Main }
        )
        AppScreen.Costs -> CostsScreen(
            repository = costRepository,
            onBack = { currentScreen = AppScreen.Main }
        )
        AppScreen.Locations -> PlaceholderConfigScreen(
            title = "Locations",
            onBack = { currentScreen = AppScreen.Main }
        )
    }
}

private fun isOfferServiceEnabled(context: Context): Boolean {
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
    val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_GENERIC)
    val expectedPrefix = "${context.packageName}/"
    return enabledServices.any { it.id.startsWith(expectedPrefix) }
}