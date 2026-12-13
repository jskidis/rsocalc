package com.skidis.rsocalc

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.skidis.rsocalc.service.OfferAccessibilityService
import com.skidis.rsocalc.service.OfferLogRepository


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    OfferLoggerScreen()
                }
            }
        }
    }
}

@Composable
fun OfferLoggerScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repository = remember { OfferLogRepository(context) }

    var serviceEnabled by remember { mutableStateOf(isOfferServiceEnabled(context)) }
    var loggingEnabled by remember { mutableStateOf(OfferAccessibilityService.isLoggingEnabled(context)) }
    var rawDebugEnabled by remember { mutableStateOf(OfferAccessibilityService.isRawDebugEnabled(context)) }
    var offerCount by remember { mutableIntStateOf(repository.getTodayOfferCount()) }
    var recentRows by remember { mutableStateOf(repository.getRecentOffers()) }

    fun refreshState() {
        serviceEnabled = isOfferServiceEnabled(context)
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

    Scaffold(
        bottomBar = {
            Text(
                text = "Build: ${BuildConfig.BUILD_TIME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(vertical = 8.dp),
                textAlign = TextAlign.Center
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "RSO Calc — Offer Logger",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (serviceEnabled) "Accessibility Service: ACTIVE" else "Accessibility Service: OFF",
                        color = if (serviceEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Accessibility Settings")
                    }
                }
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
        return
    }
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
