package com.teckflame.netmeter.core.designsystem.icon

import androidx.annotation.DrawableRes
import com.teckflame.netmeter.core.designsystem.R

/**
 * Icons used by the V0.1 screens. Material Symbols Outlined (Apache-2.0), copied as vector drawables.
 * Use with `painterResource`. Attribution: core/designsystem/THIRD_PARTY_NOTICES.md.
 *
 * Icons identify a product area. They never express a status (Design Principles).
 */
object NetMeterIcons {
    // Navigation and app bar
    @DrawableRes val ArrowBack: Int = R.drawable.core_designsystem_ic_arrow_back

    @DrawableRes val Settings: Int = R.drawable.core_designsystem_ic_settings

    // Dashboard (UI-SCR-001)
    @DrawableRes val Lock: Int = R.drawable.core_designsystem_ic_lock

    @DrawableRes val Schedule: Int = R.drawable.core_designsystem_ic_schedule

    @DrawableRes val Network: Int = R.drawable.core_designsystem_ic_wifi

    @DrawableRes val Traffic: Int = R.drawable.core_designsystem_ic_swap_vert

    @DrawableRes val AppSecurity: Int = R.drawable.core_designsystem_ic_apps

    @DrawableRes val NetworkSecurity: Int = R.drawable.core_designsystem_ic_router

    @DrawableRes val PrivacyMonitor: Int = R.drawable.core_designsystem_ic_privacy_tip

    @DrawableRes val SecurityAlerts: Int = R.drawable.core_designsystem_ic_notifications

    // About & Privacy license list (UI-SCR-003)
    @DrawableRes val ExpandMore: Int = R.drawable.core_designsystem_ic_expand_more

    @DrawableRes val ExpandLess: Int = R.drawable.core_designsystem_ic_expand_less

    // Traffic (UI-SCR-020, UI-SCR-021)
    @DrawableRes val Refresh: Int = R.drawable.core_designsystem_ic_refresh

    /** Generic app icon for App usage rows NetMeter cannot name (same drawable as the App Security card). */
    @DrawableRes val App: Int = R.drawable.core_designsystem_ic_apps

    // Usage history (UI-SCR-022): previous and next period. Mirrored in right-to-left layouts.
    @DrawableRes val ChevronLeft: Int = R.drawable.core_designsystem_ic_chevron_left

    @DrawableRes val ChevronRight: Int = R.drawable.core_designsystem_ic_chevron_right
}
