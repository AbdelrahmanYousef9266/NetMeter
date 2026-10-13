package com.teckflame.netmeter

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * Runs a phone check only with `-e runPhoneCheck <id>` (V0.7 step 11d). Use it as the **outermost** rule
 * (`@get:Rule(order = 0)`): the assumption is checked before any inner rule starts, so a skipped check builds no
 * Hilt component, injects nothing, and launches no activity. Checked in `@Before` instead, the activity of a compose
 * rule was already running and opened the app's settings DataStore in that test's Hilt graph (step 11 CI:
 * `DeleteAllResetsScanTest` then failed with a second DataStore on the same file).
 */
class PhoneCheckRule(private val id: String) : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            val requested = InstrumentationRegistry.getArguments().getString("runPhoneCheck")
            assumeTrue("Runs only with -e runPhoneCheck $id", requested == id)
            base.evaluate()
        }
    }
}
