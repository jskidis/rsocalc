package com.skidis.rsocalc.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.skidis.rsocalc.domain.OfferRecord
import com.skidis.rsocalc.domain.ParseResult
import com.skidis.rsocalc.parser.LyftOfferParser

class OfferAccessibilityService : AccessibilityService() {

    private lateinit var repository: OfferLogRepository
    private val recentFingerprints = LinkedHashMap<String, Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = OfferLogRepository(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            if (event == null) return
            val pkg = event.packageName?.toString() ?: return
            if (pkg !in TARGET_PACKAGES) return

            if (!isLoggingEnabled(applicationContext)) return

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
                    repository.appendOffer(offer)
//                    if (isRawDebugEnabled(applicationContext)) {
//                        logRawIfChanged("Success", nodes)
//                    }
                }
                is ParseResult.Incomplete -> {
                    if (isRawDebugEnabled(applicationContext)) {
                        logRawIfChanged(result.reason, result.rawNodes)
                    }
                }
                ParseResult.NotAnOffer -> {
                    if (isRawDebugEnabled(applicationContext)) {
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
        private const val KEY_LOGGING_ENABLED = "logging_enabled"
        private const val KEY_RAW_DEBUG_ENABLED = "raw_debug_enabled"

        fun isLoggingEnabled(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_LOGGING_ENABLED, true)
        }

        fun setLoggingEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_LOGGING_ENABLED, enabled)
                .apply()
        }

        fun isRawDebugEnabled(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_RAW_DEBUG_ENABLED, false)
        }

        fun setRawDebugEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_RAW_DEBUG_ENABLED, enabled)
                .apply()
        }
    }
}
