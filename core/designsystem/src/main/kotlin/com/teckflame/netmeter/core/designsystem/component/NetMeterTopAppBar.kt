package com.teckflame.netmeter.core.designsystem.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.teckflame.netmeter.core.designsystem.R
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/**
 * Top app bar shared by all screens (UI/UX Specification, Global).
 *
 * @param title already-resolved screen title.
 * @param onNavigateUp shows an Up button when not null (non-root screens).
 * @param actions trailing actions, for example the dashboard's Settings button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetMeterTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateUp: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        // V0.95 step 5 (NFR-A11Y-001, WCAG 1.3.1): the screen title is announced as a heading.
        title = { Text(text = title, modifier = Modifier.semantics { heading() }) },
        modifier = modifier,
        navigationIcon = {
            if (onNavigateUp != null) {
                IconButton(onClick = onNavigateUp) {
                    Icon(
                        painter = painterResource(NetMeterIcons.ArrowBack),
                        contentDescription = stringResource(R.string.core_designsystem_navigate_up),
                    )
                }
            }
        },
        actions = actions,
    )
}

@Preview(name = "Root screen with action")
@Composable
private fun NetMeterTopAppBarRootPreview() {
    NetMeterTheme(dynamicColor = false) {
        NetMeterTopAppBar(
            title = "NetLucid",
            actions = {
                IconButton(onClick = {}) {
                    Icon(painter = painterResource(NetMeterIcons.Settings), contentDescription = "Settings")
                }
            },
        )
    }
}

@Preview(name = "Child screen, dark")
@Composable
private fun NetMeterTopAppBarChildPreview() {
    NetMeterTheme(darkTheme = true, dynamicColor = false) {
        NetMeterTopAppBar(title = "Settings", onNavigateUp = {})
    }
}
