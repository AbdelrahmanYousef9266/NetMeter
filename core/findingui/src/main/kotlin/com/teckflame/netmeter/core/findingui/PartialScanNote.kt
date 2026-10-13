package com.teckflame.netmeter.core.findingui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource

/** Test tag of [PartialScanNote], for the screens' tests. */
const val PARTIAL_SCAN_NOTE_TAG: String = "partialScanNote"

/**
 * "Some apps couldn't be fully checked this time. Open this screen again to check again." (V0.7 step 11c, DRAFT):
 * shown by App Security and Security Alerts when the last scan couldn't read every app, so such a scan is never
 * presented as complete. No app names.
 */
@Composable
fun PartialScanNote(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.core_findingui_partial_scan),
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier.testTag(PARTIAL_SCAN_NOTE_TAG),
    )
}
