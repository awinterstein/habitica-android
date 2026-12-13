package com.habitrpg.android.habitica.helpers

import javax.inject.Inject

interface PerformanceMonitor {
    fun newTrace(name: String): PerformanceTrace
}

interface PerformanceTrace {
    fun start()

    fun stop()
}

// Performance monitoring is disabled for the self-hosted version.
class NoOpPerformanceMonitor
    @Inject
    constructor() : PerformanceMonitor {
        override fun newTrace(name: String): PerformanceTrace = NoOpTrace

        private object NoOpTrace : PerformanceTrace {
            override fun start() = Unit

            override fun stop() = Unit
        }
    }
