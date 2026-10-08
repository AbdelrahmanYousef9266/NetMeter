package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import java.time.LocalDate
import javax.inject.Inject

/**
 * The CSV text of all stored history (FR-TRAFFIC-008, OD-035). Called only after the user confirmed the export
 * warning; the caller writes the text, UTF-8 encoded, to the location the user picked (no copy is kept).
 *
 * @param nameOf the name shown for an app key: the current label for an installed app, otherwise the package name
 *   or the category label (labels are UI strings, so the caller provides them). Called once per distinct key.
 */
class ExportUsageHistoryUseCase @Inject constructor(private val history: UsageHistoryRepository) {
    suspend operator fun invoke(nameOf: suspend (AppKey) -> String): String {
        val apps = history.appUsage(LocalDate.MIN, LocalDate.MAX)
        val names = apps.map { it.app }.distinct().associateWith { nameOf(it) }
        return UsageHistoryCsv.build(
            apps = apps,
            device = history.deviceUsage(LocalDate.MIN, LocalDate.MAX),
            nameOf = names::getValue,
        )
    }
}

/**
 * CSV format of the export (RFC 4180, OD-035):
 * - header row, then one row per day and network for the whole device ("Whole device"), then one per app;
 * - columns `date` (ISO `yyyy-MM-dd`, local), `app`, `package` (empty for categories and the whole device),
 *   `network` (`wifi` or `mobile`), `received_bytes`, `sent_bytes`, and for apps the foreground / background split;
 * - numbers are plain integers (no grouping, no units); no UID or device identifier;
 * - a field is quoted when it contains a comma, a double quote (doubled), CR, or LF;
 * - formula-injection guard: a text field that starts with `=`, `+`, `-`, `@`, tab, or CR is prefixed with `'`, so a
 *   spreadsheet shows it as text (app labels come from other developers);
 * - lines end with CRLF. The text is Unicode; the caller encodes it as UTF-8.
 */
object UsageHistoryCsv {
    const val DEVICE_NAME = "Whole device"

    val HEADER: List<String> = listOf(
        "date", "app", "package", "network", "received_bytes", "sent_bytes",
        "foreground_received_bytes", "foreground_sent_bytes", "background_received_bytes", "background_sent_bytes",
    )

    private const val LINE_END = "\r\n"
    private val FORMULA_STARTS = setOf('=', '+', '-', '@', '\t', '\r')
    private val QUOTE_TRIGGERS = setOf(',', '"', '\r', '\n')

    fun build(apps: List<DailyAppUsage>, device: List<DailyDeviceUsage>, nameOf: (AppKey) -> String): String {
        val deviceRows = device.sortedWith(compareBy({ it.day }, { it.network })).map { row ->
            DatedRow(
                row.day,
                listOf(
                    row.day.toString(), text(DEVICE_NAME), "", row.network.csvName(),
                    row.bytes.downloadBytes.toString(), row.bytes.uploadBytes.toString(), "", "", "", "",
                ),
            )
        }
        val appRows = apps.sortedWith(compareBy({ it.day }, { nameOf(it.app) }, { it.network })).map { row ->
            DatedRow(
                row.day,
                listOf(
                    row.day.toString(),
                    text(nameOf(row.app)),
                    text((row.app as? AppKey.Package)?.packageName.orEmpty()),
                    row.network.csvName(), row.total.downloadBytes.toString(), row.total.uploadBytes.toString(),
                    row.foreground.downloadBytes.toString(), row.foreground.uploadBytes.toString(),
                    row.background.downloadBytes.toString(), row.background.uploadBytes.toString(),
                ),
            )
        }
        // Per day: the whole-device rows first, then the apps.
        val body = (deviceRows + appRows).sortedBy { it.day }.map { it.fields }
        return (listOf(HEADER) + body).joinToString(separator = "") { fields ->
            fields.joinToString(separator = ",", transform = ::quoted) + LINE_END
        }
    }

    /** A text field with the formula-injection guard applied. */
    internal fun text(value: String): String = if (value.firstOrNull() in FORMULA_STARTS) "'$value" else value

    /** RFC 4180: quote a field containing a comma, a double quote, CR, or LF; double the quotes inside. */
    internal fun quoted(field: String): String = if (field.any { it in QUOTE_TRIGGERS }) {
        "\"" + field.replace("\"", "\"\"") + "\""
    } else {
        field
    }

    private fun UsageNetwork.csvName(): String = when (this) {
        UsageNetwork.WIFI -> "wifi"
        UsageNetwork.MOBILE -> "mobile"
    }

    private data class DatedRow(val day: LocalDate, val fields: List<String>)
}
