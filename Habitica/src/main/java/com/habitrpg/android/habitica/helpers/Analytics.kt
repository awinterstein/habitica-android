package com.habitrpg.android.habitica.helpers

import android.content.Context
import javax.inject.Inject
import javax.inject.Singleton

interface AnalyticsManager {
    fun initialize(context: Context)

    fun setUserID(userID: String)

    fun clearUserID()

    fun logError(msg: String)

    fun logException(t: Throwable)

    fun setAnalyticsConsent(consents: Boolean?)
}

// Analytics are disabled for the self-hosted version.
@Singleton
class NoOpAnalyticsManager
    @Inject
    constructor() : AnalyticsManager {
        override fun initialize(context: Context) = Unit

        override fun setUserID(userID: String) = Unit

        override fun clearUserID() = Unit

        override fun logError(msg: String) = Unit

        override fun logException(t: Throwable) = Unit

        override fun setAnalyticsConsent(consents: Boolean?) = Unit
    }
