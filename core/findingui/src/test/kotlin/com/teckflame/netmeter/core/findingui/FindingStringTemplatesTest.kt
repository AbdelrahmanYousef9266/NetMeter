package com.teckflame.netmeter.core.findingui

import com.teckflame.netmeter.core.testing.golden.AndroidStringResources
import com.teckflame.netmeter.core.testing.golden.recordOrCompare
import com.teckflame.netmeter.core.testing.golden.repositoryRoot
import org.junit.Test
import java.io.File

/**
 * TC-V07-022 (V0.7 step 10b): the list of this module's string templates as the JVM reader compiles them
 * (`src/androidTest/assets/golden/string-templates.txt`), which the instrumented `StringTemplatesTest` compares with
 * Android's own resources on CI. Moved from `:feature:appsecurity` (step 10a); since step 10b it lists the strings of
 * this module: the finding strings of both features (each line byte-identical to its step 10a line) and the new
 * C-01/C-02 strings. Recording: with the golden records (`-Pnetmeter.recordFindingTexts=true`), never in CI.
 */
class FindingStringTemplatesTest {
    @Test
    fun templateListMatchesTheStrings() {
        val module = File(repositoryRoot(), "core/findingui")
        val strings = AndroidStringResources.parse(File(module, "src/main/res/values/strings.xml"))
        recordOrCompare(
            File(module, "src/androidTest/assets/golden/string-templates.txt"),
            strings.templateLines(),
            "netmeter.recordFindingTexts",
        )
    }
}
