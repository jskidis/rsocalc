package com.skidis.rsocalc.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skidis.rsocalc.service.OfferAccessibilityService
import com.skidis.rsocalc.service.OfferLogRepository

@Composable
fun LoggingScreen(
    repository: OfferLogRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var csvCompleteEnabled by remember {
        mutableStateOf(OfferAccessibilityService.isCsvCompleteLoggingEnabled(context))
    }
    var jsonlCompleteEnabled by remember {
        mutableStateOf(OfferAccessibilityService.isJsonlCompleteLoggingEnabled(context))
    }
    var jsonlIncompleteEnabled by remember {
        mutableStateOf(OfferAccessibilityService.isJsonlIncompleteLoggingEnabled(context))
    }
    var jsonlNonOfferEnabled by remember {
        mutableStateOf(OfferAccessibilityService.isJsonlNonOfferLoggingEnabled(context))
    }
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
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LoggingCheckboxRow(
                    label = "Capture complete offers (CSV)",
                    checked = csvCompleteEnabled,
                    onCheckedChange = { checked ->
                        csvCompleteEnabled = checked
                        OfferAccessibilityService.setCsvCompleteLoggingEnabled(context, checked)
                    }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = "Raw JSONL Debug Logging",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp)
                )

                LoggingCheckboxRow(
                    label = "Complete Offers",
                    checked = jsonlCompleteEnabled,
                    onCheckedChange = { checked ->
                        jsonlCompleteEnabled = checked
                        OfferAccessibilityService.setJsonlCompleteLoggingEnabled(context, checked)
                    }
                )

                LoggingCheckboxRow(
                    label = "Incomplete Offers",
                    checked = jsonlIncompleteEnabled,
                    onCheckedChange = { checked ->
                        jsonlIncompleteEnabled = checked
                        OfferAccessibilityService.setJsonlIncompleteLoggingEnabled(context, checked)
                    }
                )

                LoggingCheckboxRow(
                    label = "Non Offers",
                    checked = jsonlNonOfferEnabled,
                    onCheckedChange = { checked ->
                        jsonlNonOfferEnabled = checked
                        OfferAccessibilityService.setJsonlNonOfferLoggingEnabled(context, checked)
                    }
                )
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

@Composable
private fun LoggingCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Text(label)
    }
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