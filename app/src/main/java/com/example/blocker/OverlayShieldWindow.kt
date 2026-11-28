package com.example.blocker

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.repository.VaultRepository
import com.example.security.SystemPermissionsHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Projects a real Android WindowManager TYPE_APPLICATION_OVERLAY shield window over
 * blocked banking/Yahoo Mail apps and VaultLock uninstall/tamper attempts.
 */
class OverlayShieldWindow(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val generation = AtomicLong(0L)

    @Volatile
    private var rootView: FrameLayout? = null
    private var badgeText: TextView? = null
    private var titleText: TextView? = null
    private var detailText: TextView? = null
    private var countdownText: TextView? = null
    private var packageText: TextView? = null
    private var bluetoothButton: Button? = null
    private var updateButton: Button? = null
    @Volatile
    private var isCurrentlyShowing: Boolean = false

    fun isShowing(): Boolean = isCurrentlyShowing

    fun show(
        blockedAppName: String,
        blockedPackage: String,
        isTamperShield: Boolean,
        lockEndMillis: Long,
        isCalAbleShield: Boolean = false
    ) {
        if (!Settings.canDrawOverlays(appContext) || windowManager == null) return
        val expectedGen = generation.incrementAndGet()

        mainHandler.post {
            if (generation.get() != expectedGen) return@post
            try {
                if (rootView == null) {
                    buildOverlayView()
                    val params = createLayoutParams()
                    windowManager.addView(rootView, params)
                    isCurrentlyShowing = true
                }
                bindContent(
                    blockedAppName = blockedAppName,
                    blockedPackage = blockedPackage,
                    isTamperShield = isTamperShield,
                    lockEndMillis = lockEndMillis,
                    isCalAbleShield = isCalAbleShield
                )
            } catch (_: Exception) {
                isCurrentlyShowing = false
                rootView = null
            }
        }
    }

    fun dismiss() {
        generation.incrementAndGet()
        if (!isCurrentlyShowing && rootView == null) return

        mainHandler.post {
            val view = rootView ?: run {
                isCurrentlyShowing = false
                return@post
            }
            try {
                windowManager?.removeViewImmediate(view)
            } catch (_: Exception) {
                try {
                    windowManager?.removeView(view)
                } catch (_: Exception) {
                }
            } finally {
                rootView = null
                badgeText = null
                titleText = null
                detailText = null
                countdownText = null
                packageText = null
                bluetoothButton = null
                updateButton = null
                isCurrentlyShowing = false
            }
        }
    }

    private fun createLayoutParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
        }
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            appContext.resources.displayMetrics
        ).toInt()
    }

    private fun buildOverlayView() {
        val container = object : FrameLayout(appContext) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    navigateToHome()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(Color.parseColor("#FA070D17"))
            isFocusable = true
            isFocusableInTouchMode = true
            isClickable = true
            setPadding(dp(24), dp(48), dp(24), dp(36))
            requestFocus()
        }

        val card = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#111C2E"))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(2), Color.parseColor("#EF4444"))
            }
            setPadding(dp(24), dp(28), dp(24), dp(24))
        }

        val badge = TextView(appContext).apply {
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#EF4444"))
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#26EF4444"))
                cornerRadius = dp(999).toFloat()
            }
        }

        val title = TextView(appContext).apply {
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F8FAFC"))
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(8))
        }

        val detail = TextView(appContext).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(16))
        }

        val infoBox = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0B1320"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#243654"))
            }
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }

        val countdown = TextView(appContext).apply {
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#10B981"))
            gravity = Gravity.CENTER
        }

        val pkgView = TextView(appContext).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }

        infoBox.addView(countdown)
        infoBox.addView(pkgView)

        val homeButton = Button(appContext).apply {
            text = "Return to Safe Home"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            setTextColor(Color.parseColor("#070D17"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#10B981"))
                cornerRadius = dp(16).toFloat()
            }
            setOnClickListener { navigateToHome() }
        }

        val searchButton = Button(appContext).apply {
            text = "Open Play Store Browser"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            setTextColor(Color.parseColor("#F59E0B"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#18263D"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#F59E0B"))
            }
            setOnClickListener { openExternalPlayStoreBrowser() }
        }

        val btButton = Button(appContext).apply {
            text = "Open Bluetooth Settings (Always Allowed)"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            setTextColor(Color.parseColor("#10B981"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#18263D"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#10B981"))
            }
            visibility = View.GONE
            setOnClickListener { openBluetoothSettingsForever() }
        }

        val osUpdateButton = Button(appContext).apply {
            text = "Open OS Software Update (Always Allowed)"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            setTextColor(Color.parseColor("#10B981"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#18263D"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#10B981"))
            }
            visibility = View.GONE
            setOnClickListener { openSoftwareUpdateSettingsForever() }
        }

        val spacerSmall = View(appContext).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(16)
            )
        }
        val spacerTiny = View(appContext).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(10)
            )
        }
        val spacerBt = View(appContext).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(10)
            )
        }
        val spacerUpdate = View(appContext).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(10)
            )
        }

        card.addView(badge)
        card.addView(title)
        card.addView(detail)
        card.addView(
            infoBox,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        card.addView(spacerSmall)
        card.addView(
            homeButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(52)
            )
        )
        card.addView(spacerTiny)
        card.addView(
            searchButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            )
        )
        card.addView(spacerBt)
        card.addView(
            btButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            )
        )
        card.addView(spacerUpdate)
        card.addView(
            osUpdateButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            )
        )

        val cardParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        container.addView(card, cardParams)

        rootView = container
        badgeText = badge
        titleText = title
        detailText = detail
        countdownText = countdown
        packageText = pkgView
        bluetoothButton = btButton
        updateButton = osUpdateButton
    }

    private fun bindContent(
        blockedAppName: String,
        blockedPackage: String,
        isTamperShield: Boolean,
        lockEndMillis: Long,
        isCalAbleShield: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        val remainingMs = (lockEndMillis - now).coerceAtLeast(0L)
        val daysLeft = remainingMs / (1000L * 60 * 60 * 24)
        val hoursLeft = (remainingMs / (1000L * 60 * 60)) % 24
        val unitLabel = if (isCalAbleShield) "6-Month Lock" else "2-Year Lock"
        val dateStr = if (lockEndMillis > 0L) {
            SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(lockEndMillis))
        } else {
            "$unitLabel Active"
        }

        badgeText?.text = when {
            isTamperShield -> "PHONE SETTINGS & RESET GUARD"
            isCalAbleShield -> "CALABLE & GOV SAVINGS 6-MONTH SHIELD"
            else -> "VAULTLOCK 2-YEAR SHIELD ACTIVE"
        }
        titleText?.text = blockedAppName
        detailText?.text = when {
            isTamperShield ->
                "Phone Settings, Factory Reset, App Reset / Clear Data / Force Stop, and Uninstall are locked. Only Bluetooth Settings and OS Software Update Settings stay open forever."
            isCalAbleShield ->
                "Access to CalABLE and government ABLE savings account apps and web portals is blocked under your recurring 6-month lock unit (auto-locks per 6 months)."
            else ->
                "Access to this banking app, prepaid bank, or recovery email is blocked under your active 2-year VaultLock commitment."
        }
        bluetoothButton?.visibility = if (isTamperShield) View.VISIBLE else View.GONE
        updateButton?.visibility = if (isTamperShield) View.VISIBLE else View.GONE
        countdownText?.text = if (remainingMs > 0L) {
            val cycleRate = if (isCalAbleShield) "Auto-locks per 6 months" else "Auto-locks per 2 years"
            "${daysLeft}d ${hoursLeft}h remaining • $cycleRate ($dateStr)"
        } else {
            "$unitLabel Term Complete"
        }
        packageText?.text = blockedPackage.ifBlank { "Protected App Guard" }
    }

    private fun openBluetoothSettingsForever() {
        dismiss()
        try {
            VaultRepository.getInstance(appContext).securityPrefs.grantBluetoothGraceWindow()
        } catch (_: Exception) {
        }
        try {
            appContext.startActivity(SystemPermissionsHelper.createBluetoothSettingsIntent())
        } catch (_: Exception) {
        }
    }

    private fun openSoftwareUpdateSettingsForever() {
        dismiss()
        try {
            VaultRepository.getInstance(appContext).securityPrefs.grantSoftwareUpdateGraceWindow()
        } catch (_: Exception) {
        }
        try {
            appContext.startActivity(SystemPermissionsHelper.createSystemUpdateSettingsIntent(appContext))
        } catch (_: Exception) {
        }
    }

    private fun navigateToHome() {
        dismiss()
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            appContext.startActivity(homeIntent)
        } catch (_: Exception) {
        }
    }

    private fun openExternalPlayStoreBrowser() {
        dismiss()
        val preferred = try {
            VaultRepository.getInstance(appContext).securityPrefs.getConfig().preferredBrowserPackage
        } catch (_: Exception) {
            ""
        }
        SystemPermissionsHelper.launchThirdPartyBrowser(
            context = appContext,
            targetUrl = "https://www.google.com",
            preferredPackage = preferred
        )
    }
}
