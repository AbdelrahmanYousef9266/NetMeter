package com.teckflame.netmeter.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NavigationRow
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicense
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicenses
import com.teckflame.netmeter.core.designsystem.R as DesignR

/** Test tag of the About & Privacy list. */
internal const val ABOUT_PRIVACY_LIST_TAG = "aboutPrivacyList"

/** Test tag of the "Privacy policy" row (V0.96 UX-18). */
internal const val PRIVACY_POLICY_ROW_TAG = "aboutPrivacyPolicyRow"

private val MaxContentWidth = 840.dp

/**
 * Stateless About & Privacy screen (UI-SCR-003). V0.96 UX-18: the header card (the app's mark, "NetLucid", the
 * version); the privacy statements in short sections with headings (L-24); the "Privacy policy" row when
 * [privacyPolicyUrl] is a published address (OD-110 A: hidden while it is the placeholder); the open-source licenses.
 *
 * @param versionName and [versionCode] come from `:app`'s BuildConfig.
 */
@Suppress("LongParameterList") // The screen's inputs and events; named at the call site.
@Composable
fun AboutPrivacyScreen(
    versionName: String,
    versionCode: Long,
    licenses: List<OpenSourceLicense>,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    privacyPolicyUrl: String? = PrivacyPolicy.publishedUrl(),
    onOpenPrivacyPolicy: (url: String) -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_settings_about_privacy_title),
                onNavigateUp = onNavigateUp,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .testTag(ABOUT_PRIVACY_LIST_TAG),
                contentPadding = PaddingValues(vertical = 16.dp),
            ) {
                item(key = "app") { AppSection(versionName = versionName, versionCode = versionCode) }
                PrivacySections.forEach { (heading, statements) ->
                    item(key = "section:$heading") { PrivacySection(heading, statements) }
                }
                privacyPolicyUrl?.let { url ->
                    item(key = "privacyPolicy") {
                        NavigationRow(
                            title = stringResource(R.string.feature_settings_privacy_policy),
                            onClick = { onOpenPrivacyPolicy(url) },
                            modifier = Modifier.testTag(PRIVACY_POLICY_ROW_TAG),
                        )
                    }
                }
                item(key = "licensesHeader") {
                    SectionHeader(text = stringResource(R.string.feature_settings_licenses_header))
                }
                items(items = licenses, key = { it.name }) { license ->
                    LicenseItem(license = license)
                }
            }
        }
    }
}

/** V0.96 UX-19: the app's mark, "NetLucid" (a heading), and the version, in the header card (as Settings). */
@Composable
private fun AppSection(versionName: String, versionCode: Long) {
    AppHeader(versionName, versionCode, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

/**
 * V0.96 UX-18 (L-24): the privacy statements in short sections; every statement unchanged except the baseline's
 * opening (L-26). Each must stay accurate for the installed version (PRIV-CTRL-008).
 */
private val PrivacySections: List<Pair<Int, List<Int>>> = listOf(
    R.string.feature_settings_section_this_phone to listOf(
        R.string.feature_settings_privacy_local_first,
        R.string.feature_settings_privacy_backup,
    ),
    R.string.feature_settings_section_reads to listOf(
        R.string.feature_settings_privacy_this_version,
        R.string.feature_settings_privacy_app_security,
        R.string.feature_settings_privacy_correlation,
        R.string.feature_settings_privacy_baseline,
        R.string.feature_settings_privacy_security_alerts,
        R.string.feature_settings_privacy_network_security,
    ),
    R.string.feature_settings_section_stored to listOf(
        R.string.feature_settings_privacy_stored,
        R.string.feature_settings_privacy_marks_kept,
    ),
    R.string.feature_settings_section_delete to listOf(R.string.feature_settings_privacy_delete_all),
)

@Composable
private fun PrivacySection(heading: Int, statements: List<Int>) {
    Column(
        modifier = Modifier.padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionHeader(text = stringResource(heading))
        statements.forEach { statement ->
            Text(
                text = stringResource(statement),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

/** One license with an expandable text. Expansion is UI state only and survives configuration changes. */
@Composable
private fun LicenseItem(license: OpenSourceLicense) {
    var expanded by rememberSaveable(license.name) { mutableStateOf(false) }
    Column {
        ListItem(
            headlineContent = { Text(text = stringResource(license.name)) },
            supportingContent = {
                Text(text = stringResource(license.detail) + "\n" + stringResource(license.licenseName))
            },
            trailingContent = {
                // V0.95 step 5 (WCAG 4.1.2): TalkBack reads the button's action and the license text's state.
                val state = stringResource(
                    if (expanded) {
                        DesignR.string.core_designsystem_expanded
                    } else {
                        DesignR.string.core_designsystem_collapsed
                    },
                )
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.semantics { stateDescription = state },
                ) {
                    val icon = if (expanded) NetMeterIcons.ExpandLess else NetMeterIcons.ExpandMore
                    val label = if (expanded) {
                        R.string.feature_settings_license_hide
                    } else {
                        R.string.feature_settings_license_show
                    }
                    Icon(painter = painterResource(icon), contentDescription = stringResource(label))
                }
            },
        )
        if (expanded) {
            Text(
                text = stringResource(license.licenseText),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        HorizontalDivider()
    }
}

@Preview
@Composable
private fun AboutPrivacyScreenPreview() {
    NetMeterTheme {
        AboutPrivacyScreen(versionName = "0.1.0", versionCode = 100, licenses = OpenSourceLicenses, onNavigateUp = {})
    }
}
