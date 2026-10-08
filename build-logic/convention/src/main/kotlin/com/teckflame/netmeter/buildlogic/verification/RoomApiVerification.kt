package com.teckflame.netmeter.buildlogic.verification

/**
 * SEC-CTRL-018 (OD-036): NetMeter never enables Room's multi-instance invalidation, whose service is removed from
 * the merged manifest. Production code must not reference these builder methods. Hard-coded, like
 * [FORBIDDEN_USAGE_APIS].
 */
val FORBIDDEN_ROOM_APIS: List<String> = listOf(
    "enableMultiInstanceInvalidation",
    "setMultiInstanceInvalidationServiceIntent",
)

/** One violation per reference to a [FORBIDDEN_ROOM_APIS] name in [source], comments ignored. */
fun findForbiddenRoomApis(path: String, source: String): List<String> =
    findForbiddenReferences(path, source, FORBIDDEN_ROOM_APIS, "forbidden Room multi-instance invalidation API (SEC-CTRL-018)")

/**
 * PRIV-CTRL-013 (ADR-0014): no silent destructive migration. Room's destructive fallbacks delete the user's history
 * without asking. Every name starting with `fallbackToDestructiveMigration` is forbidden in production code, so the
 * current variants ([KNOWN_DESTRUCTIVE_MIGRATION_APIS]) and any future one are caught, as code or as a string.
 */
val KNOWN_DESTRUCTIVE_MIGRATION_APIS: List<String> = listOf(
    "fallbackToDestructiveMigration",
    "fallbackToDestructiveMigrationOnDowngrade",
    "fallbackToDestructiveMigrationFrom",
)

private val DESTRUCTIVE_MIGRATION = Regex("""\bfallbackToDestructiveMigration\w*""")

/** One violation per destructive-migration call in [source], comments ignored, as `path:line: …`. */
fun findDestructiveMigrations(path: String, source: String): List<String> =
    withoutComments(source).lines().flatMapIndexed { index, line ->
        DESTRUCTIVE_MIGRATION.findAll(line).map { match ->
            "$path:${index + 1}: forbidden destructive migration (PRIV-CTRL-013): ${match.value}"
        }.toList()
    }
