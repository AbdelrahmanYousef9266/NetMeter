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
