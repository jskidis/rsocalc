package com.skidis.rsocalc

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.skidis.rsocalc.service.OfferAccessibilityService
import com.skidis.rsocalc.service.OfferLogRepository
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class AppScreen {
    Main,
    Logging,
    Costs,
    Locations
}

private val PROFILE_OPTIONS = listOf(
    "Auto",
    "Evening Commute",
    "Mid Evening",
    "Late Night",
    "After Hours"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RsoCalcApp()
                }
            }
        }
    }
}

@Composable
private fun RsoCalcApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repository = remember { OfferLogRepository(context) }

    var currentScreen by remember { mutableStateOf(AppScreen.Main) }
    var serviceEnabled by remember { mutableStateOf(isOfferServiceEnabled(context)) }
    var lastOfferSummary by remember { mutableStateOf(repository.getLastOfferSummary()) }

    // Placeholder states for upcoming cards (#6, #7, #9/#10)
    var overlayEnabled by remember { mutableStateOf(true) }
    var audioEnabled by remember { mutableStateOf(false) }
    var selectedProfile by remember { mutableStateOf(PROFILE_OPTIONS.first()) }

    fun refreshMainState() {
        serviceEnabled = isOfferServiceEnabled(context)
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
            onOverlayEnabledChange = { overlayEnabled = it },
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
        AppScreen.Costs -> PlaceholderConfigScreen(
            title = "Costs",
            onBack = { currentScreen = AppScreen.Main }
        )
        AppScreen.Locations -> PlaceholderConfigScreen(
            title = "Locations",
            onBack = { currentScreen = AppScreen.Main }
        )
    }
}

@Composable
private fun MainScreen(
    serviceEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    overlayEnabled: Boolean,
    onOverlayEnabledChange: (Boolean) -> Unit,
    audioEnabled: Boolean,
    onAudioEnabledChange: (Boolean) -> Unit,
    selectedProfile: String,
    onProfileSelected: (String) -> Unit,
    lastOfferSummary: OfferLogRepository.LastOfferSummary?,
    onNavigate: (AppScreen) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "RSO Calc",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // 1. Status bar / pill: Accessibility active/inactive (tap -> Accessibility Settings)
        AccessibilityStatusPill(
            serviceEnabled = serviceEnabled,
            onClick = onOpenAccessibilitySettings
        )

        // 2. Primary controls: Big Overlay switch + Audio switch (placeholder)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PrimaryToggleCard(
                label = "Overlay",
                checked = overlayEnabled,
                onCheckedChange = onOverlayEnabledChange,
                modifier = Modifier.weight(1f)
            )
            PrimaryToggleCard(
                label = "Audio",
                checked = audioEnabled,
                onCheckedChange = onAudioEnabledChange,
                modifier = Modifier.weight(1f)
            )
        }

        // 3. Active profile: Auto / Manual time-of-day selector (placeholder)
        ActiveProfileSelectorCard(
            selectedProfile = selectedProfile,
            onProfileSelected = onProfileSelected
        )

        // 4. Setup & Diagnostics (compact rows)
        Text(
            text = "Setup & Diagnostics",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    title = "Costs",
                    onClick = { onNavigate(AppScreen.Costs) }
                )
                HorizontalDivider()
                SettingsRow(
                    title = "Locations",
                    onClick = { onNavigate(AppScreen.Locations) }
                )
                HorizontalDivider()
                SettingsRow(
                    title = "Logging",
                    onClick = { onNavigate(AppScreen.Logging) }
                )
            }
        }

        // 5. Live sanity check: Compact single-line heartbeat row
        LastOfferHeartbeatRow(summary = lastOfferSummary)

        Text(
            text = "Build: ${BuildConfig.BUILD_TIME}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 4.dp)
        )
    }
}

@Composable
private fun LastOfferHeartbeatRow(summary: OfferLogRepository.LastOfferSummary?) {
    val label = if (summary == null) {
        "Last offer: None today"
    } else {
        val instant = parseCapturedInstant(summary.capturedAtLocal)
        val timeAndAge = if (instant != null) {
            val localTime = instant.atZone(ZoneId.systemDefault()).toLocalTime()
            val formattedTime = localTime.format(DateTimeFormatter.ofPattern("h:mm a"))
            val minsAgo = Duration.between(instant, Instant.now()).toMinutes().coerceAtLeast(0)
            val ageText = when {
                minsAgo < 1 -> "just now"
                minsAgo < 60 -> "${minsAgo}m ago"
                else -> "${minsAgo / 60}h ago"
            }
            "$formattedTime • $ageText"
        } else {
            "recorded"
        }
        "Last offer: $timeAndAge ($${"%.2f".format(summary.upfrontFare)})  •  ${summary.todayCount} today"
    }

    Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
    )
}

private fun parseCapturedInstant(raw: String): Instant? {
    return runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
        ?: runCatching { Instant.parse(raw) }.getOrNull()
}

@Composable
private fun AccessibilityStatusPill(
    serviceEnabled: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (serviceEnabled) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.error
    }
    val contentColor = if (serviceEnabled) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onError
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (serviceEnabled) "Accessibility Service: ACTIVE" else "Accessibility Service: OFF - Tap to Enable",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = "Settings →",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun PrimaryToggleCard(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable { onCheckedChange(!checked) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
            Text(
                text = if (checked) "ON (placeholder)" else "OFF (placeholder)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ActiveProfileSelectorCard(
    selectedProfile: String,
    onProfileSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Active Profile",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$selectedProfile (placeholder)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "Change ▾",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                PROFILE_OPTIONS.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onProfileSelected(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlaceholderConfigScreen(
    title: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(onClick = onBack) {
                Text("← Back")
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun LoggingScreen(
    repository: OfferLogRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var loggingEnabled by remember { mutableStateOf(OfferAccessibilityService.isLoggingEnabled(context)) }
    var rawDebugEnabled by remember { mutableStateOf(OfferAccessibilityService.isRawDebugEnabled(context)) }
    var offerCount by remember { mutableIntStateOf(repository.getTodayOfferCount()) }
    var recentRows by remember { mutableStateOf(repository.getRecentOffers()) }

    fun refreshState() {
        offerCount = repository.getTodayOfferCount()
        recentRows = repository.getRecentOffers()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(onClick = onBack) {
                Text("← Back")
            }
            Text(
                text = "Logging",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = loggingEnabled,
                        onCheckedChange = { checked ->
                            loggingEnabled = checked
                            OfferAccessibilityService.setLoggingEnabled(context, checked)
                        }
                    )
                    Text("Log incoming ride request data")
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = rawDebugEnabled,
                        onCheckedChange = { checked ->
                            rawDebugEnabled = checked
                            OfferAccessibilityService.setRawDebugEnabled(context, checked)
                        }
                    )
                    Text("Save raw unparsed Lyft screen dumps (debug)")
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { shareTodayCsv(context, repository) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Export CSV ($offerCount)")
            }
            OutlinedButton(
                onClick = { refreshState() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Refresh")
            }
        }

        Text(
            text = "Today's Captured Offers ($offerCount)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        if (recentRows.isEmpty()) {
            Text(
                text = "No offers logged yet today.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(recentRows) { row ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = row,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun isOfferServiceEnabled(context: Context): Boolean {
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
    val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_GENERIC)
    val expectedPrefix = "${context.packageName}/"
    return enabledServices.any { it.id.startsWith(expectedPrefix) }
}

private fun shareTodayCsv(context: Context, repository: OfferLogRepository) {
    val csvFile = repository.getTodayCsvFile()
    if (csvFile == null) {
        Toast.makeText(context, "No CSV log file recorded today yet.", Toast.LENGTH_SHORT).show()
    } else {

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            csvFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Lyft Offer Log CSV"))
    }
}