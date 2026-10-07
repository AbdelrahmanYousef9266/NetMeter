package com.teckflame.netmeter.core.data.source.usage

/*
 * Plain-Kotlin copies of what Android reports for per-app usage, taken inside the data sources. They keep Android
 * types out of the mapping logic, so the mappers can be tested on the JVM. Values are as Android reports them
 * (UIDs, `NetworkStats.Bucket.STATE_*`, app-op modes).
 */

/** One `NetworkStats.Bucket` from a summary query. */
internal data class RawUsageBucket(val uid: Int, val state: Int, val rxBytes: Long, val txBytes: Long)

/** A package NetMeter can see, with its label. */
internal data class RawPackage(val packageName: String, val label: String)
