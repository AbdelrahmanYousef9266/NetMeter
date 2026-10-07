package com.teckflame.netmeter.core.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * JUnit 4 rule that replaces `Dispatchers.Main` with [testDispatcher] for the duration of a test.
 *
 * Create ViewModels inside the test or `by lazy`, never in a field initializer. JUnit builds the test class before
 * this rule runs, and `viewModelScope` picks its dispatcher when it is created: without a Main dispatcher it has none,
 * so its coroutines run on `Dispatchers.Default` threads and a test can see states in a different order than it sent
 * them (flaky NetworkViewModelTest in PR #9 CI, RISK-031).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val testDispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
