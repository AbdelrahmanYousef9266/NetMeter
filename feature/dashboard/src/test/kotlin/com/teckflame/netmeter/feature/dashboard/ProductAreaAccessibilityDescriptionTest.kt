package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * TC-V01-005 (accessibility copy), on the JVM without Robolectric or a device.
 *
 * Android `Resources` are not available in plain JVM unit tests, so this test reads the module's
 * real `strings.xml` and maps the generated `R.string` ids back to their names. It then calls the
 * production [accessibilityDescription] for every product area and compares the result with the
 * UI/UX specification (UI-SCR-001).
 */
class ProductAreaAccessibilityDescriptionTest {
    /** Expected TalkBack text per area, from the UI/UX specification's card copy and roadmap versions. */
    private val expected = mapOf(
        area(ProductAreaId.NETWORK, 2) to
            "Network. Connection type, IP and DNS details, and Wi-Fi signal. Planned for version 0.2.",
        area(ProductAreaId.TRAFFIC, 3) to
            "Traffic. Live data rates and per-app data usage. Planned for version 0.3.",
        area(ProductAreaId.APP_SECURITY, 5) to
            "App Security. Review apps' permissions and special access. Planned for version 0.5.",
        area(ProductAreaId.NETWORK_SECURITY, 6) to
            "Network Security. Check your Wi-Fi network's security, sign-in pages, and Private DNS. " +
            "Planned for version 0.6.",
        area(ProductAreaId.PRIVACY_MONITOR, 5) to
            "Privacy Monitor. See which apps can use your microphone, camera, and other sensitive capabilities. " +
            "Planned for version 0.5.",
        area(ProductAreaId.SECURITY_ALERTS, 7) to
            "Security Alerts. Explained findings from NetLucid's on-device checks. Planned for version 0.7.",
    )

    private val strings = XmlStringResolver(File("src/main/res/values/strings.xml"))

    @Test
    fun plannedDescriptionMatchesSpecForEveryArea() {
        assertEquals(ProductAreaId.entries.toSet(), expected.keys.map { it.id }.toSet())
        expected.forEach { (productArea, text) ->
            assertEquals(text, productArea.accessibilityDescription(strings))
        }
    }

    @Test
    fun noDescriptionContainsDoublePeriod() {
        val all = ProductAreaId.entries.flatMap { id ->
            listOf(
                ProductArea(id, Availability.Planned(ReleaseVersion(0, 2))).accessibilityDescription(strings),
                ProductArea(id, Availability.Available).accessibilityDescription(strings),
            )
        }
        all.forEach { text -> assertFalse("\"$text\" contains \"..\"", text.contains("..")) }
    }

    @Test
    fun availableDescriptionIsNameThenDescription() {
        assertEquals(
            "Network. Connection type, IP and DNS details, and Wi-Fi signal.",
            ProductArea(ProductAreaId.NETWORK, Availability.Available).accessibilityDescription(strings),
        )
    }

    /** TC-V03-008 (UI-SCR-001 V0.3): the Traffic card reads its rate in words, as given, instead of the parts. */
    @Test
    fun spokenSummaryReplacesTheVisibleParts() {
        val traffic = ProductArea(ProductAreaId.TRAFFIC, Availability.Available)

        assertEquals(
            "Traffic. Live data rates and per-app data usage. " +
                "Download 1.2 megabytes per second, upload 80 kilobytes per second.",
            traffic.accessibilityDescription(
                strings,
                summaryParts = listOf("↓ 1.2 MB/s", "↑ 80 kB/s"),
                spokenSummary = "Download 1.2 megabytes per second, upload 80 kilobytes per second.",
            ),
        )
    }

    /** TC-V02-008: the Network card summary is read as sentences after the description, without "..". */
    @Test
    fun availableDescriptionEndsWithTheSummary() {
        val network = ProductArea(ProductAreaId.NETWORK, Availability.Available)

        assertEquals(
            "Network. Connection type, IP and DNS details, and Wi-Fi signal. Wi-Fi. Internet access verified.",
            network.accessibilityDescription(strings, listOf("Wi-Fi", "Internet access verified")),
        )
        assertEquals(
            "Network. Connection type, IP and DNS details, and Wi-Fi signal. Airplane mode.",
            network.accessibilityDescription(strings, listOf("Airplane mode")),
        )
    }

    private fun area(id: ProductAreaId, minor: Int) = ProductArea(id, Availability.Planned(ReleaseVersion(0, minor)))

    /** Resolves string resources from a `strings.xml` file, formatting arguments like `Resources.getString`. */
    private class XmlStringResolver(file: File) : StringResolver {
        private val valuesByName: Map<String, String> = run {
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val nodes = document.getElementsByTagName("string")
            (0 until nodes.length).associate { index ->
                val node = nodes.item(index)
                node.attributes.getNamedItem("name").nodeValue to unescape(node.textContent)
            }
        }

        private val namesById: Map<Int, String> = R.string::class.java.fields.associate { it.getInt(null) to it.name }

        override fun get(id: Int, vararg args: Any): String {
            val name = requireNotNull(namesById[id]) { "No R.string field for id $id" }
            val value = requireNotNull(valuesByName[name]) { "No <string name=\"$name\"> in strings.xml" }
            return if (args.isEmpty()) value else String.format(Locale.ROOT, value, *args)
        }

        /** Android string-resource escapes used in this module. */
        private fun unescape(raw: String): String = raw.replace("\\'", "'").replace("\\\"", "\"")
    }
}
