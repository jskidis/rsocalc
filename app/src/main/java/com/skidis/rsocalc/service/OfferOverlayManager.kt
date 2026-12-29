package com.skidis.rsocalc.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
    val stopCount: Int,
    val isScheduled: Boolean,
    val pickupMinutes: Int,
    val tripMinutes: Int
) {
    companion object {
        fun from(offer: OfferRecord, estimate: NetOfferEstimate): OverlayData {
            val ratingText = when (val r = offer.passengerRating) {
                is PassengerRating.Rated -> "%.1f".format(r.score)
                PassengerRating.New -> "NEW"
                PassengerRating.Unknown -> "—"
            }
            return OverlayData(
                netHourlyRounded = estimate.netHourlyRate.roundToInt(),
                netHourlyColor = colorForNetHourly(estimate.netHourlyRate),
                upfrontFareRounded = offer.upfrontFare.roundToInt(),
                ratingText = ratingText,
                stopCount = offer.stopCount,
                isScheduled = offer.isScheduled,
                pickupMinutes = offer.pickupMinutes,
                tripMinutes = offer.tripMinutes
            )
        }

        private fun colorForNetHourly(rate: Double): Int = when {
            rate >= 34.5 -> Color.parseColor("#2E7D32") // Dark Green
            rate >= 27.5 -> Color.parseColor("#66BB6A") // Green
            rate >= 22.5 -> Color.parseColor("#FBC02D") // Yellow
            rate >= 17.5 -> Color.parseColor("#F28510") // Orange
            else -> Color.parseColor("#EF5350")         // Red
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
        val tvNetHourly = view.findViewById<TextView>(R.id.tv_net_hourly)
        tvNetHourly.text = "$${data.netHourlyRounded}"
        tvNetHourly.setTextColor(data.netHourlyColor)

        view.findViewById<TextView>(R.id.tv_upfront_fare).text = "$${data.upfrontFareRounded}"
        view.findViewById<TextView>(R.id.tv_rating).text = data.ratingText
        view.findViewById<TextView>(R.id.tv_pu_do_min).text = "${data.pickupMinutes} / ${data.tripMinutes}m"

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