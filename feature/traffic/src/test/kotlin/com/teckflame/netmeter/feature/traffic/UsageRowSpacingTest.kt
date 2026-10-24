package com.teckflame.netmeter.feature.traffic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V0.96 step 5 (UX-01 for the usage rows): in the visible usage lines of App usage and Usage history, each label is
 * joined to its amount by a no-break space ("Background 20 MB", "Mobile data 30 MB"), so a line breaks only at the
 * " · " separators (and after "Whole device:"). The TalkBack strings are unchanged. Read from `strings.xml` as written
 * (the ` ` escape), as DataFormatTest does.
 */
class UsageRowSpacingTest {
    @Test
    fun aLineBreaksOnlyAtTheSeparators() {
        mapOf(
            "feature_traffic_row_networks" to "Wi-Fi\\u00A0%1\$s · Mobile\\u00A0data\\u00A0%2\$s",
            "feature_traffic_row_states" to "Foreground\\u00A0%1\$s · Background\\u00A0%2\$s",
            "feature_traffic_whole_device" to "Whole device: Wi-Fi\\u00A0%1\$s · Mobile\\u00A0data\\u00A0%2\$s",
        ).forEach { (name, expected) ->
            val value = string(name)
            assertEquals(name, expected, value)
            val breakable = value.replace(" · ", "").removePrefix("Whole device: ")
            assertTrue("$name: a plain space outside the separators in \"$value\"", ' ' !in breakable)
        }
    }

    @Test
    fun theSpokenStringsAreUnchanged() {
        assertEquals(
            "%1\$s, %2\$s. Wi-Fi %3\$s, mobile data %4\$s. Foreground %5\$s, background %6\$s.",
            string("feature_traffic_row_spoken"),
        )
        assertEquals("Whole device: Wi-Fi %1\$s, mobile data %2\$s.", string("feature_traffic_whole_device_spoken"))
    }

    private fun string(name: String): String =
        requireNotNull(Regex("<string name=\"$name\">(.*?)</string>").find(STRINGS.readText())) { name }.groupValues[1]

    private companion object {
        val STRINGS = File("src/main/res/values/strings.xml")
    }
}
