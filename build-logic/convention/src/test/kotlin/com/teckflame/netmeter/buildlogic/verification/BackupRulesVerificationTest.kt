package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Fixture tests for the backup rules check (PRIV-CTRL-003, TC-V04-017). The files in `backup-rules/allowed/` are
 * copies of NetMeter's own rules and must pass; each file in `backup-rules/forbidden/` would let NetMeter data
 * into cloud backup or device transfer and must fail with the reason.
 */
class BackupRulesVerificationTest {
    private fun text(path: String): String =
        requireNotNull(javaClass.getResource("/backup-rules/$path")) { "Missing fixture $path" }.readText()

    @Test
    fun netMeterRulesPass() {
        assertEquals(
            emptyList<String>(),
            verifyDataExtractionRules("data_extraction_rules.xml", text("allowed/data_extraction_rules.xml")),
        )
        assertEquals(emptyList<String>(), verifyFullBackupContent("backup_rules.xml", text("allowed/backup_rules.xml")))
    }

    @Test
    fun includeFails() {
        assertEquals(
            listOf(
                "IncludesDatabase.xml: <cloud-backup> must not contain <include domain=\"database\">",
                "IncludesDatabase.xml: <cloud-backup> must contain <exclude domain=\"database\" path=\".\" />",
            ),
            verifyDataExtractionRules("IncludesDatabase.xml", text("forbidden/IncludesDatabase.xml")),
        )
    }

    @Test
    fun missingDeviceTransferFails() {
        assertEquals(
            listOf("NoDeviceTransfer.xml: <device-transfer> is missing"),
            verifyDataExtractionRules("NoDeviceTransfer.xml", text("forbidden/NoDeviceTransfer.xml")),
        )
    }

    @Test
    fun partialExclusionOfTheSettingsFileFails() {
        assertEquals(
            listOf("DataStoreNotExcluded.xml: <full-backup-content> must contain <exclude domain=\"file\" path=\".\" />"),
            verifyFullBackupContent("DataStoreNotExcluded.xml", text("forbidden/DataStoreNotExcluded.xml")),
        )
    }

    @Test
    fun wrongRootElementFails() {
        assertEquals(
            listOf("x.xml: root element must be <data-extraction-rules>"),
            verifyDataExtractionRules("x.xml", "<full-backup-content />"),
        )
    }
}
