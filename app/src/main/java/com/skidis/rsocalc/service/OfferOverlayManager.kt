package com.skidis.rsocalc.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import com.skidis.rsocalc.R
import com.skidis.rsocalc.domain.NetOfferEstimate
import com.skidis.rsocalc.domain.OfferRecord
import com.skidis.rsocalc.domain.PassengerRating
import kotlin.math.roundToInt

data class OverlayData(
    val netHourlyRounded: Int,
    val netHourlyColor: Int,
    val upfrontFareRounded: Int,
    val ratingText: String,
    val ratingColor: Int,
    val ratingTextColor: Int,
    val stopCount: Int,
    val isScheduled: Boolean,
    val pickupMinutes: Int,
    val totalMinutes: Int,
    val dropoffText: String,
    val pickupText: String,
    val dropoffStatusText: String,
    val dropoffStatusColor: Int,
    val riderStatusText: String,
    val riderStatusColor: Int
) {
    companion object {
        private const val COLOR_DARK_GREEN = 0xFF2E7D32.toInt()
        private const val COLOR_GREEN = 0xFF66BB6A.toInt()
        private const val COLOR_YELLOW = 0xFFFBC02D.toInt()
        private const val COLOR_ORANGE = 0xFFFB8C00.toInt()
        private const val COLOR_RED = 0xFFEF5350.toInt()

        private const val COLOR_TEXT_DARK = 0xFF111111.toInt()
        private const val COLOR_TEXT_LIGHT = 0xFFFFFFFF.toInt()
        private const val COLOR_TEXT_MUTED = 0xFFD0D0D0.toInt()

        fun from(offer: OfferRecord, estimate: NetOfferEstimate): OverlayData {
            val ratingText = when (val r = offer.passengerRating) {
                is PassengerRating.Rated -> "%.1f".format(r.score)
                PassengerRating.New -> "NEW"
                PassengerRating.Unknown -> "?"
            }
            val (ratingColor, ratingTextColor) = colorsForRating(offer.passengerRating)
            val dropoffStatus = offer.dropoffAreaStatus.trim()
            val riderStatus = offer.riderStatus.trim().ifEmpty {
                if (!offer.isRiderVerified) "Not verified" else ""
            }
            return OverlayData(
                netHourlyRounded = estimate.netHourlyRate.roundToInt(),
                netHourlyColor = colorForNetHourly(estimate.netHourlyRate),
                upfrontFareRounded = offer.upfrontFare.roundToInt(),
                ratingText = ratingText,
                ratingColor = ratingColor,
                ratingTextColor = ratingTextColor,
                stopCount = offer.stopCount,
                isScheduled = offer.isScheduled,
                pickupMinutes = offer.pickupMinutes,
                totalMinutes = offer.totalMinutes,
                dropoffText = offer.dropoffAddress,
                pickupText = offer.pickupAddress,
                dropoffStatusText = dropoffStatus,
                dropoffStatusColor = colorForDropoffStatus(dropoffStatus),
                riderStatusText = riderStatus,
                riderStatusColor = colorForRiderStatus(riderStatus)
            )
        }

        private fun colorForNetHourly(rate: Double): Int = when {
            rate >= 34.5 -> COLOR_DARK_GREEN
            rate >= 27.5 -> COLOR_GREEN
            rate >= 22.5 -> COLOR_YELLOW
            rate >= 17.5 -> COLOR_ORANGE // Material Orange 600
            else -> COLOR_RED
        }

        private fun colorForDropoffStatus(status: String): Int = when {
            status.contains("bonus", ignoreCase = true) -> COLOR_GREEN
            status.contains("busy", ignoreCase = true) -> COLOR_YELLOW
            else -> COLOR_TEXT_MUTED
        }

        private fun colorForRiderStatus(status: String): Int = when {
            status.contains("5 star", ignoreCase = true) -> COLOR_GREEN
            status.contains("usually ready", ignoreCase = true) -> COLOR_GREEN
            status.contains("4 star", ignoreCase = true) -> COLOR_YELLOW
            status.equals("Not verified", ignoreCase = true) -> COLOR_YELLOW
            else -> COLOR_TEXT_MUTED
        }

        private fun colorsForRating(rating: PassengerRating): Pair<Int, Int> = when (rating) {
            PassengerRating.New, PassengerRating.Unknown -> COLOR_YELLOW to COLOR_TEXT_DARK
            is PassengerRating.Rated -> when {
                rating.score >= 4.95 -> COLOR_DARK_GREEN to COLOR_TEXT_LIGHT
                rating.score >= 4.85 -> COLOR_GREEN to COLOR_TEXT_DARK
                rating.score >= 4.75 -> COLOR_YELLOW to COLOR_TEXT_DARK
                rating.score >= 4.65 -> COLOR_ORANGE to COLOR_TEXT_DARK
                else -> COLOR_RED to COLOR_TEXT_LIGHT
            }
        }
    }
}

class OfferOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoDismissRunnable = Runnable { hideInternal() }

    private var overlayView: View? = null

    fun show(data: OverlayData) {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post { showInternal(data) }
    }

    /**
     * Rebinds an already-visible overlay in place (e.g., when async area lookup completes)
     * without re-opening a dismissed overlay or resetting the auto-dismiss timer.
     */
    fun update(data: OverlayData) {
        mainHandler.post {
            val view = overlayView ?: return@post
            bind(view, data)
        }
    }

    fun dismiss() {
        mainHandler.post { hideInternal() }
    }

    private fun showInternal(data: OverlayData) {
        val view = overlayView ?: inflateAndAttach() ?: return
        bind(view, data)
        mainHandler.removeCallbacks(autoDismissRunnable)
        mainHandler.postDelayed(autoDismissRunnable, AUTO_DISMISS_MS)
    }

    private fun inflateAndAttach(): View? {
        val view = LayoutInflater.from(context).inflate(R.layout.overlay_offer, null)
        view.findViewById<ImageButton>(R.id.btn_close).setOnClickListener {
            hideInternal()
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dpToPx(36)
        }

        return try {
            windowManager.addView(view, params)
            overlayView = view
            view
        } catch (_: Throwable) {
            null
        }
    }

    private fun bind(view: View, data: OverlayData) {
        val mutedColor = Color.parseColor("#B0FFFFFF")

        val tvNetHourly = view.findViewById<TextView>(R.id.tv_net_hourly)
        tvNetHourly.setTextColor(data.netHourlyColor)
        tvNetHourly.text = buildLabeledValue(
            prefix = "Net: ",
            value = "$${data.netHourlyRounded}",
            suffix = "/hr",
            labelColor = mutedColor
        )

        val tvUpfrontFare = view.findViewById<TextView>(R.id.tv_upfront_fare)
        tvUpfrontFare.text = buildLabeledValue(
            prefix = "Fare: ",
            value = "$${data.upfrontFareRounded}",
            labelColor = mutedColor
        )

        view.findViewById<ImageView>(R.id.iv_star).setColorFilter(data.ratingColor)
        val tvRating = view.findViewById<TextView>(R.id.tv_rating)
        tvRating.text = data.ratingText
        tvRating.setTextColor(data.ratingTextColor)

        val tvPuTot = view.findViewById<TextView>(R.id.tv_pu_do_min)
        tvPuTot.text = buildLabeledValue(
            prefix = "PU/Tot: ",
            value = "${data.pickupMinutes} / ${data.totalMinutes}",
            suffix = " min",
            labelColor = mutedColor
        )

        val tvDropoff = view.findViewById<TextView>(R.id.tv_dropoff_detail)
        tvDropoff.text = buildLabeledValue(
            prefix = "DO: ",
            value = data.dropoffText,
            labelColor = mutedColor,
            labelScale = 0.8f
        )

        val tvPickup = view.findViewById<TextView>(R.id.tv_pickup_detail)
        tvPickup.text = buildLabeledValue(
            prefix = "PU: ",
            value = data.pickupText,
            labelColor = mutedColor,
            labelScale = 0.8f
        )

        val hasDropoffStatus = data.dropoffStatusText.isNotEmpty()
        val hasRiderStatus = data.riderStatusText.isNotEmpty()
        val statusDivider = view.findViewById<View>(R.id.status_divider)
        val rowStatus = view.findViewById<View>(R.id.row_status)

        if (!hasDropoffStatus && !hasRiderStatus) {
            statusDivider.visibility = View.GONE
            rowStatus.visibility = View.GONE
        } else {
            statusDivider.visibility = View.VISIBLE
            rowStatus.visibility = View.VISIBLE

            val tvDropoffStatus = view.findViewById<TextView>(R.id.tv_dropoff_status)
            if (hasDropoffStatus) {
                tvDropoffStatus.text = data.dropoffStatusText
                tvDropoffStatus.setTextColor(data.dropoffStatusColor)
                tvDropoffStatus.visibility = View.VISIBLE
            } else {
                tvDropoffStatus.visibility = View.INVISIBLE
            }

            val tvRiderStatus = view.findViewById<TextView>(R.id.tv_rider_status)
            if (hasRiderStatus) {
                tvRiderStatus.text = data.riderStatusText
                tvRiderStatus.setTextColor(data.riderStatusColor)
                tvRiderStatus.visibility = View.VISIBLE
            } else {
                tvRiderStatus.visibility = View.INVISIBLE
            }
        }

        val ivStopScheduled = view.findViewById<ImageView>(R.id.iv_stop_scheduled)
        val tvStopCount = view.findViewById<TextView>(R.id.tv_stop_count)

        when {
            data.stopCount > 0 && data.isScheduled -> {
                ivStopScheduled.setImageResource(R.drawable.ic_skull)
                ivStopScheduled.visibility = View.VISIBLE
                tvStopCount.visibility = View.GONE
            }
            data.stopCount > 0 -> {
                ivStopScheduled.setImageResource(R.drawable.ic_stop_sign)
                ivStopScheduled.visibility = View.VISIBLE
                tvStopCount.text = data.stopCount.toString()
                tvStopCount.visibility = View.VISIBLE
            }
            data.isScheduled -> {
                ivStopScheduled.setImageResource(R.drawable.ic_calendar)
                ivStopScheduled.visibility = View.VISIBLE
                tvStopCount.visibility = View.GONE
            }
            else -> {
                ivStopScheduled.visibility = View.GONE
                tvStopCount.visibility = View.GONE
            }
        }
    }

    private fun buildLabeledValue(
        prefix: String = "",
        value: String,
        suffix: String = "",
        labelColor: Int,
        labelScale: Float = 0.55f
    ): CharSequence {
        val sb = SpannableStringBuilder()
        if (prefix.isNotEmpty()) {
            val start = sb.length
            sb.append(prefix)
            sb.setSpan(RelativeSizeSpan(labelScale), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(labelColor), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        sb.append(value)
        if (suffix.isNotEmpty()) {
            val start = sb.length
            sb.append(suffix)
            sb.setSpan(RelativeSizeSpan(labelScale), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(labelColor), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }

    private fun hideInternal() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        val view = overlayView ?: return
        overlayView = null
        try {
            windowManager.removeView(view)
        } catch (_: Throwable) {
            // View was already detached by the system.
        }
    }

    private fun dpToPx(dp: Int): Int =
        (dp * context.resources.displayMetrics.density).roundToInt()

    companion object {
        private const val AUTO_DISMISS_MS = 15_000L
    }
}