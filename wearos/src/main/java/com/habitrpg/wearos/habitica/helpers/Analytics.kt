package com.habitrpg.wearos.habitica.helpers

// Analytics and crash reporting are disabled for the self-hosted version.
object Analytics {
    fun initialize() = Unit

    fun setUserID(userID: String?) = Unit

    fun setAnalyticsConsent(consents: Boolean?) = Unit
}
