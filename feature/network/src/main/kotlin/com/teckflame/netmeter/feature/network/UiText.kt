package com.teckflame.netmeter.feature.network

import android.content.res.Resources
import androidx.annotation.StringRes

/**
 * Text that the screen resolves against resources. The presentation layer builds it from domain values without
 * touching Android resources, so the mapping is JVM-testable. Arguments may be nested [UiText]s.
 */
internal sealed interface UiText {
    data class Resource(@param:StringRes val id: Int, val args: List<Any> = emptyList()) : UiText

    /** Text that is shown as reported, for example an IP address or an interface name. */
    data class Plain(val text: String) : UiText
}

internal fun text(@StringRes id: Int, vararg args: Any): UiText = UiText.Resource(id, args.toList())

internal fun UiText.resolve(resources: Resources): String = when (this) {
    is UiText.Plain -> text

    is UiText.Resource -> resources.getString(
        id,
        *args.map { if (it is UiText) it.resolve(resources) else it }.toTypedArray(),
    )
}
