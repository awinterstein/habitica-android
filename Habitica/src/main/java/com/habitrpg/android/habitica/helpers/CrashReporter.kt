package com.habitrpg.android.habitica.helpers

import javax.inject.Inject

interface CrashReporter {
    fun setCustomKey(
        key: String,
        value: String,
    )

    fun recordException(throwable: Throwable)
}

// Crash reporting is disabled for the self-hosted version.
class NoOpCrashReporter
    @Inject
    constructor() : CrashReporter {
        override fun setCustomKey(
            key: String,
            value: String,
        ) = Unit

        override fun recordException(throwable: Throwable) = Unit
    }
