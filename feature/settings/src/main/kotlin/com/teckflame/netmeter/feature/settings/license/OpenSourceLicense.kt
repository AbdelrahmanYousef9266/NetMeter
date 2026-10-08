package com.teckflame.netmeter.feature.settings.license

import androidx.annotation.StringRes
import com.teckflame.netmeter.feature.settings.R

/** One bundled open-source component and its license (FR-APP-003). All values are string resources. */
data class OpenSourceLicense(
    @param:StringRes val name: Int,
    @param:StringRes val detail: Int,
    @param:StringRes val licenseName: Int,
    @param:StringRes val licenseText: Int,
)

/**
 * Hand-maintained list of bundled components (the oss-licenses plugin is excluded because it depends on
 * Google Play services). Every runtime entry in the dependency register must be covered here.
 */
val OpenSourceLicenses: List<OpenSourceLicense> = listOf(
    apache2(R.string.feature_settings_oss_androidx_name, R.string.feature_settings_oss_androidx_detail),
    apache2(R.string.feature_settings_oss_dagger_name, R.string.feature_settings_oss_dagger_detail),
    apache2(R.string.feature_settings_oss_kotlin_name, R.string.feature_settings_oss_kotlin_detail),
    apache2(R.string.feature_settings_oss_coroutines_name, R.string.feature_settings_oss_coroutines_detail),
    apache2(R.string.feature_settings_oss_serialization_name, R.string.feature_settings_oss_serialization_detail),
    apache2(R.string.feature_settings_oss_javax_inject_name, R.string.feature_settings_oss_javax_inject_detail),
    apache2(R.string.feature_settings_oss_guava_name, R.string.feature_settings_oss_guava_detail),
    apache2(R.string.feature_settings_oss_okio_name, R.string.feature_settings_oss_okio_detail),
    // BSD-3-Clause: DataStore ships a repackaged copy of Protocol Buffers (V0.4 step 11 license check).
    OpenSourceLicense(
        name = R.string.feature_settings_oss_protobuf_name,
        detail = R.string.feature_settings_oss_protobuf_detail,
        licenseName = R.string.feature_settings_license_name_bsd_3_clause,
        licenseText = R.string.feature_settings_license_text_bsd_3_clause,
    ),
    apache2(R.string.feature_settings_oss_annotations_name, R.string.feature_settings_oss_annotations_detail),
    apache2(R.string.feature_settings_oss_material_symbols_name, R.string.feature_settings_oss_material_symbols_detail),
)

private fun apache2(@StringRes name: Int, @StringRes detail: Int) = OpenSourceLicense(
    name = name,
    detail = detail,
    licenseName = R.string.feature_settings_license_name_apache_2_0,
    licenseText = R.string.feature_settings_license_text_apache_2_0,
)
