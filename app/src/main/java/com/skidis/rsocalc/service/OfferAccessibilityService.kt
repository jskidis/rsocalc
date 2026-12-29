package com.skidis.rsocalc.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.skidis.rsocalc.domain.CostCalculator
import com.skidis.rsocalc.domain.OfferRecord
import com.skidis.rsocalc.domain.ParseResult
import com.skidis.rsocalc.parser.LyftOfferParser

class OfferAccessibilityService : AccessibilityService() {

    private lateinit var repository: OfferLogRepository
    private lateinit var costSettingsRepository: CostSettingsRepository
    private lateinit var overlayManager: OfferOverlayManager
    private val recentFingerprints = LinkedHashMap<String, Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = OfferLogRepository(applicationContext)
        costSettingsRepository = CostSettingsRepository(applicationContext)
        overlayManager = OfferOverlayManager(applicationContext)
    }

    override fun onDestroy() {
        if (::overlayManager.isInitialized) {
            overlayManager.dismiss()
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            if (event == null) return
            val pkg = event.packageName?.toString() ?: return
            if (pkg !in TARGET_PACKAGES) return

            val logCsvComplete = isCsvCompleteLoggingEnabled(applicationContext)
            val logJsonlComplete = isJsonlCompleteLoggingEnabled(applicationContext)
            val logJsonlIncomplete = isJsonlIncompleteLoggingEnabled(applicationContext)
            val logJsonlNonOffer = isJsonlNonOfferLoggingEnabled(applicationContext)

            val nodes = collectAllLyftWindowNodes(event)
            if (nodes.isEmpty()) return

            when (val result = LyftOfferParser.parse(nodes)) {
                is ParseResult.Success -> {
                    val offer = result.offer
                    val fingerprint = buildFingerprint(offer)
                    val now = SystemClock.elapsedRealtime()
                    recentFingerprints.entries.removeIf { (_, ts) -> (now - ts) > DEDUPE_WINDOW_MS }
                    if (fingerprint in recentFingerprints) {
                        return
                    }
                    recentFingerprints[fingerprint] = now

                    val costSettings = costSettingsRepository.load()
                    val estimate = CostCalculator.estimate(offer, costSettings)

                    if (isOverlayEnabled(applicationContext)) {
                        overlayManager.show(OverlayData.from(offer, estimate))
                    }

                    if (logCsvComplete) {
                        repository.appendOffer(offer)
                        repository.appendOfferCalc(offer.id, costSettings, estimate)
                    }
                    if (logJsonlComplete) {
                        logRawIfChanged("Success", nodes)
                    }
                }
                is ParseResult.Incomplete -> {
                    if (logJsonlIncomplete) {
                        logRawIfChanged(result.reason, result.rawNodes)
                    }
                }
                ParseResult.NotAnOffer -> {
                    if (logJsonlNonOffer) {
                        logRawIfChanged("NotAnOffer", nodes)
                    }
                }
            }
        } catch (_: Throwable) {
            // Swallow unexpected UI tree / binder exceptions so the service never crash-loops mid-shift.
        }
    }

    override fun onInterrupt() = Unit

    private fun collectVisibleTextNodes(root: AccessibilityNodeInfo): List<String> {
        val result = ArrayList<String>(48)
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(root)

        while (stack.isNotEmpty() && result.size < MAX_NODES) {
            val node = stack.removeLast()
            val text = node.text?.toString()?.trim()
            if (!text.isNullOrEmpty()) {
                result.add(text)
            } else {
                val desc = node.contentDescription?.toString()?.trim()
                if (!desc.isNullOrEmpty()) {
                    result.add(desc)
                }
            }
            for (i in node.childCount - 1 downTo 0) {
                node.getChild(i)?.let { stack.addLast(it) }
            }
        }
        return result
    }

    private fun collectAllLyftWindowNodes(event: AccessibilityEvent): List<String> {
        val combined = ArrayList<String>(64)
        val seen = LinkedHashSet<String>()

        fun appendFromRoot(root: AccessibilityNodeInfo?) {
            if (root == null) return
            val pkg = root.packageName?.toString()
            if (pkg != null && pkg !in TARGET_PACKAGES) return
            for (item in collectVisibleTextNodes(root)) {
                if (seen.add(item)) {
                    combined.add(item)
                }
            }
        }

        windows?.forEach { window ->
            appendFromRoot(window.root)
        }

        if (combined.isEmpty()) {
            appendFromRoot(rootInActiveWindow)
        }
        if (combined.isEmpty()) {
            appendFromRoot(event.source)
        }

        return combined
    }

    private fun buildFingerprint(offer: OfferRecord): String {
        val stableAddress = offer.pickupAddress.takeIf { it != "Unknown Pickup" }
            ?: offer.dropoffAddress
        return listOf(
            offer.serviceTier,
            "%.2f".format(offer.upfrontFare),
            "%.2f".format(offer.bonusAmount),
            offer.passengerRating.displayValue,
            stableAddress
        ).joinToString("|")
    }

    private var lastRawDebugSignature: String? = null

    private fun logRawIfChanged(reason: String, nodes: List<String>) {
        if (nodes.isEmpty()) return
        val signature = "$reason|${nodes.joinToString("|")}"
        if (signature == lastRawDebugSignature) return
        lastRawDebugSignature = signature
        repository.appendRawDebug(reason, nodes)
    }

    companion object {
        private val TARGET_PACKAGES = setOf(
            "com.lyft.android.driver"
        )
        private const val DEDUPE_WINDOW_MS = 45_000L
        private const val MAX_NODES = 120

        private const val PREFS_NAME = "rsocalc_prefs"
        private const val KEY_CSV_COMPLETE_ENABLED = "logging_enabled"
        private const val KEY_JSONL_COMPLETE_ENABLED = "jsonl_complete_enabled"
        private const val KEY_JSONL_INCOMPLETE_ENABLED = "jsonl_incomplete_enabled"
        private const val KEY_JSONL_NON_OFFER_ENABLED = "jsonl_non_offer_enabled"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"

        fun isOverlayEnabled(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_OVERLAY_ENABLED, false)
        }

        fun setOverlayEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_OVERLAY_ENABLED, enabled)
                .apply()
        }

        fun isCsvCompleteLoggingEnabled(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_CSV_COMPLETE_ENABLED, true)
        }

        fun setCsvCompleteLoggingEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_CSV_COMPLETE_ENABLED, enabled)
                .apply()
        }

        fun isJsonlCompleteLoggingEnabled(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_JSONL_COMPLETE_ENABLED, false)
        }

        fun setJsonlCompleteLoggingEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_JSONL_COMPLETE_ENABLED, enabled)
                .apply()
        }

        fun isJsonlIncompleteLoggingEnabled(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_JSONL_INCOMPLETE_ENABLED, false)
        }

        fun setJsonlIncompleteLoggingEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_JSONL_INCOMPLETE_ENABLED, enabled)
                .apply()
        }

        fun isJsonlNonOfferLoggingEnabled(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_JSONL_NON_OFFER_ENABLED, false)
        }

        fun setJsonlNonOfferLoggingEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_JSONL_NON_OFFER_ENABLED, enabled)
                .apply()
        }
    }
}