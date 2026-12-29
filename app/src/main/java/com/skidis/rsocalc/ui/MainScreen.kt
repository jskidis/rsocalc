package com.skidis.rsocalc.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skidis.rsocalc.BuildConfig
import com.skidis.rsocalc.service.OfferLogRepository
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MainScreen(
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

        // 2. Primary controls: Big Overlay switch + Audio switch (Audio placeholder)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PrimaryToggleCard(
                label = "Overlay",
                checked = overlayEnabled,
                onCheckedChange = onOverlayEnabledChange,
                statusText = if (overlayEnabled) "ON" else "OFF",
                modifier = Modifier.weight(1f)
            )
            PrimaryToggleCard(
                label = "Audio",
                checked = audioEnabled,
                onCheckedChange = onAudioEnabledChange,
                statusText = if (audioEnabled) "ON (placeholder)" else "OFF (placeholder)",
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
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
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
    statusText: String = if (checked) "ON" else "OFF",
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
                text = statusText,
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
fun PlaceholderConfigScreen(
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