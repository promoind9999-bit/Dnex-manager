package com.dnex.manager.data.local

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration

enum class DeviceFormFactor {
    PHONE,
    TABLET,
    TV
}

data class DeviceProfile(
    val formFactor: DeviceFormFactor,
    val isTv: Boolean,
    val isWide: Boolean
) {
    val useSideRail: Boolean get() = formFactor == DeviceFormFactor.TABLET || formFactor == DeviceFormFactor.TV
    val supportsDefaultDualPane: Boolean get() = formFactor == DeviceFormFactor.TABLET && isWide
}

object DeviceProfileDetector {

    fun detect(context: Context, screenWidthDp: Int): DeviceProfile {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTvMode = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            (context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION

        val isWide = screenWidthDp >= 600
        val formFactor = when {
            isTvMode -> DeviceFormFactor.TV
            isWide -> DeviceFormFactor.TABLET
            else -> DeviceFormFactor.PHONE
        }
        return DeviceProfile(
            formFactor = formFactor,
            isTv = isTvMode,
            isWide = isWide
        )
    }
}
