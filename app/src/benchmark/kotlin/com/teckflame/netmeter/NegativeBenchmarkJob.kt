package com.teckflame.netmeter

import android.content.Context

// NEGATIVE TEST (V0.95 step 10, TC-V095-016-05, must fail; never merge):
// JobScheduler in the benchmark build type's own sources.
internal fun negativeBenchmarkJob(context: Context): Any? =
    context.getSystemService(android.app.job.JobScheduler::class.java)
