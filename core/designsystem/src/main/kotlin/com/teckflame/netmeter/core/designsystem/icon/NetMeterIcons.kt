package com.teckflame.netmeter.core.designsystem.icon

import androidx.annotation.DrawableRes
import com.teckflame.netmeter.core.designsystem.R

/**
 * Icons used by the V0.1 screens. Material Symbols Outlined (Apache-2.0), copied as vector drawables.
 * Use with `painterResource`. Attribution: core/designsystem/THIRD_PARTY_NOTICES.md.
 *
 * Icons identify a product area. They never express a status (Design Principles). No shield, padlock, eye, or bell
 * for a product area (RISK-011; V0.96 UI Polish Review UX-03, UX-22).
 */
object NetMeterIcons {
    // Navigation and app bar
    @DrawableRes val ArrowBack: Int = R.drawable.core_designsystem_ic_arrow_back

    @DrawableRes val Settings: Int = R.drawable.core_designsystem_ic_settings

    // Dashboard (UI-SCR-001)
    @DrawableRes val Schedule: Int = R.drawable.core_designsystem_ic_schedule

    @DrawableRes val Network: Int = R.drawable.core_designsystem_ic_wifi

    @DrawableRes val Traffic: Int = R.drawable.core_designsystem_ic_swap_vert

    @DrawableRes val AppSecurity: Int = R.drawable.core_designsystem_ic_apps

    @DrawableRes val NetworkSecurity: Int = R.drawable.core_designsystem_ic_router

    /** V0.96 (UX-03, D-3): `tune`, "settings apps are allowed"; was `privacy_tip`, a shield. */
    @DrawableRes val PrivacyMonitor: Int = R.drawable.core_designsystem_ic_tune

    /** V0.96 (UX-22, D-3): `list_alt`, a list of findings; was `notifications`, a bell (NetLucid sends none). */
    @DrawableRes val SecurityAlerts: Int = R.drawable.core_designsystem_ic_list_alt

    /** V0.96 (UX-03, D-3): `smartphone`, "on this device", for the privacy card and its one-line row (step 4). */
    @DrawableRes val ThisDevice: Int = R.drawable.core_designsystem_ic_smartphone

    /** V0.96 UX-17: the app's own "Graph N" glyph for the dashboard's error state (NetLucid's artwork). */
    @DrawableRes val AppMark: Int = R.drawable.core_designsystem_brand_glyph

    // About & Privacy license list (UI-SCR-003)
    @DrawableRes val ExpandMore: Int = R.drawable.core_designsystem_ic_expand_more

    @DrawableRes val ExpandLess: Int = R.drawable.core_designsystem_ic_expand_less

    // Traffic (UI-SCR-020, UI-SCR-021)
    @DrawableRes val Refresh: Int = R.drawable.core_designsystem_ic_refresh

    /**
     * Generic app icon while an app's own icon loads, or when it has none (App Security, Privacy Monitor, App usage,
     * Usage history). V0.96 (UX-23): `category`, so it doesn't look like the App Security area icon (`apps`).
     */
    @DrawableRes val App: Int = R.drawable.core_designsystem_ic_category

    /** V0.96 (UX-14, D-4): the top-bar action "Export usage history" (Usage history, step 4). */
    @DrawableRes val Export: Int = R.drawable.core_designsystem_ic_download

    // Usage history (UI-SCR-022): previous and next period. Mirrored in right-to-left layouts.
    @DrawableRes val ChevronLeft: Int = R.drawable.core_designsystem_ic_chevron_left

    @DrawableRes val ChevronRight: Int = R.drawable.core_designsystem_ic_chevron_right
}
