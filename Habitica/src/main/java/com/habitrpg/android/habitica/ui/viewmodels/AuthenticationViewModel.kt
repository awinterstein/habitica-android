package com.habitrpg.android.habitica.ui.viewmodels

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.habitrpg.android.habitica.BuildConfig
import com.habitrpg.android.habitica.data.ApiClient
import com.habitrpg.android.habitica.data.UserRepository
import com.habitrpg.android.habitica.extensions.AuthenticationErrors
import com.habitrpg.android.habitica.helpers.AnalyticsManager
import com.habitrpg.android.habitica.helpers.AppConfigManager
import com.habitrpg.android.habitica.models.user.User
import com.habitrpg.android.habitica.modules.AuthenticationHandler
import com.habitrpg.android.habitica.widget.glance.work.WidgetRefreshWorker
import com.habitrpg.common.habitica.api.HostConfig
import com.habitrpg.common.habitica.api.ServerSettings
import com.habitrpg.common.habitica.helpers.KeyHelper
import com.habitrpg.common.habitica.models.auth.UserAuthResponse
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthenticationViewModel
    @Inject
    constructor(
        val apiClient: ApiClient,
        val userRepository: UserRepository,
        val sharedPrefs: SharedPreferences,
        val authenticationHandler: AuthenticationHandler,
        val configManager: AppConfigManager,
        val hostConfig: HostConfig,
        private val keyHelper: KeyHelper?,
        @ApplicationContext private val appContext: Context,
        private val analytics: AnalyticsManager,
    ) : ViewModel() {
        val email = mutableStateOf("")
        val password = mutableStateOf("")
        val username = mutableStateOf("")
        val user = mutableStateOf<User?>(null)
        val isRegistering = mutableStateOf(false)

        private val _showAuthProgress = MutableStateFlow(false)
        private val _authenticationError: MutableSharedFlow<AuthenticationErrors?> = MutableSharedFlow()
        private val _authenticationSuccess = MutableStateFlow<Boolean?>(null)
        private val _isUsernameValid = MutableStateFlow<Boolean?>(null)
        private var _usernameIssues = MutableStateFlow<String?>(null)
        private val _showServerSettingsDialog: MutableStateFlow<ServerSettings?> = MutableStateFlow(null)
        private val _customServerUrl = MutableStateFlow(sharedPrefs.getString("server_url", null))
        val customServerUrl: StateFlow<String?> = _customServerUrl
        private val _serverSettingsRevealed = MutableStateFlow(true)
        val serverSettingsRevealed: StateFlow<Boolean> = _serverSettingsRevealed

        val showAuthProgress: Flow<Boolean> = _showAuthProgress
        val authenticationError: Flow<AuthenticationErrors> =
            _authenticationError
                .filterNotNull()
                .onEach { _showAuthProgress.value = false }
        val authenticationSuccess: Flow<Boolean?> =
            _authenticationSuccess
                .onEach { _showAuthProgress.value = false }
        val isUsernameValid: Flow<Boolean?> = _isUsernameValid
        val usernameIssues: Flow<String?> = _usernameIssues
        val showServerSettingsDialog: Flow<ServerSettings?> = _showServerSettingsDialog

        override fun onCleared() {
            userRepository.close()
            super.onCleared()
        }

        fun clearAuthenticationState() {
            _showAuthProgress.value = false
            _authenticationSuccess.value = null
        }

        suspend fun checkUsername() {
            try {
                val response = apiClient.verifyUsername(username.value)
                _isUsernameValid.value = response?.isUsable == true
                _usernameIssues.value = response?.issues?.joinToString("\n") { it }
            } catch (e: Exception) {
                _isUsernameValid.value = null
                analytics.logException(e)
            }
        }

        fun checkEmail() {
            _showAuthProgress.value = true
            viewModelScope.launch {
                try {
                    val response = apiClient.verifyEmail(email.value)
                    if (response?.valid == true) {
                        _authenticationSuccess.value = true
                    } else {
                        _authenticationError.emit(
                            AuthenticationErrors.INVALID_EMAIL.apply {
                                message = response?.error
                            },
                        )
                    }
                    _showAuthProgress.value = false
                } catch (e: Exception) {
                    analytics.logException(e)
                    _showAuthProgress.value = false
                }
            }
        }

        fun invalidateUsernameState() {
            _isUsernameValid.value = null
            _usernameIssues.value = null
        }

        suspend fun login() {
            _showAuthProgress.value = true
            isRegistering.value = false
            try {
                val response = apiClient.connectUser(email.value, password.value)
                handleAuthResponse(response)
            } catch (e: Exception) {
                authenticationError()
                analytics.logException(e)
            }
        }

        suspend fun register(
            username: String? = null,
            email: String? = null,
            password: String? = null,
        ) {
            _showAuthProgress.value = true
            isRegistering.value = true
            try {
                val response =
                    apiClient.registerUser(
                        username ?: this@AuthenticationViewModel.username.value,
                        email ?: this@AuthenticationViewModel.email.value,
                        password ?: this@AuthenticationViewModel.password.value,
                        password ?: this@AuthenticationViewModel.password.value,
                    )
                if (response?.id?.isBlank() == true && response.apiToken.isBlank()) {
                    // User added password to social account
                    return
                }
                handleAuthResponse(response)
            } catch (e: Exception) {
                authenticationError()
                analytics.logException(e)
            }
        }

        suspend fun retrieveUser(): User? {
            user.value = userRepository.retrieveUser(true, true)
            return user.value
        }

        suspend fun removeSocialAuth(network: String): Boolean {
            val success = apiClient.disconnectSocial(network)
            if (success) {
                retrieveUser()
            }
            return success
        }

        private fun authenticationError(error: AuthenticationErrors? = null) {
            viewModelScope.launch {
                _showAuthProgress.value = false
                _authenticationError.emit(error)
            }
        }

        private suspend fun handleAuthResponse(response: UserAuthResponse?) {
            if (response == null) {
                authenticationError()
                return
            }
            try {
                saveTokens(response.apiToken, response.id)
            } catch (e: Exception) {
                analytics.logException(e)
            }

            val wasRegistering = isRegistering.value
            retrieveUser()
            _authenticationSuccess.value = response.newUser

            sharedPrefs.edit {
                if (wasRegistering) {
                    putBoolean("pending_registration_event", true)
                } else {
                    putBoolean("pending_login_event", true)
                }
            }
        }

        @Throws(Exception::class)
        fun saveTokens(
            api: String,
            user: String,
        ) {
            this.apiClient.updateAuthenticationCredentials(user, api)
            authenticationHandler.updateUserID(user)
            sharedPrefs.edit {
                putString("UserID", user)
                val encryptedKey =
                    if (keyHelper != null) {
                        try {
                            keyHelper.encrypt(api)
                        } catch (e: Exception) {
                            null
                        }
                    } else {
                        null
                    }
                if ((encryptedKey?.length ?: 0) > 5) {
                    putString(user, encryptedKey)
                } else {
                    putString("APIToken", api)
                }
            }
            WidgetRefreshWorker.enqueueOneTime(appContext)
        }

        suspend fun updateUsername() {
            apiClient.updateUsername(username.value)
        }

        fun startedSocialAuth(): Boolean = false

        suspend fun completeRegistration() {
            register()
        }

        suspend fun prefillUsername() {
            val email = email.value
            if (email.isNotBlank()) {
                var suggested = email.substringBefore('@').takeIf { it.isNotBlank() } ?: ""
                suggested = suggested.replace(Regex("[+\\s]"), "")
                username.value = suggested
            }
            checkUsername()
            if (_isUsernameValid.value == false) {
                username.value = ""
                _isUsernameValid.value = null
            }
        }

        fun onServerSettingsUnlocked() {
            _serverSettingsRevealed.value = true
            showServerSettings()
        }

        fun showServerSettings() {
            _showServerSettingsDialog.value =
                ServerSettings(
                    baseUrl = BuildConfig.BASE_URL,
                    customUrl = sharedPrefs.getString("server_url", null),
                )
        }

        fun onServerSettingsChanged(newUrl: String) {
            sharedPrefs.edit { putString("server_url", newUrl) }
            apiClient.updateServerUrl(newAddress = newUrl)
            _customServerUrl.value = newUrl
            onServerSettingsDismissed()
        }

        fun onServerSettingsReset(baseUrl: String) {
            sharedPrefs.edit { remove("server_url") }
            apiClient.updateServerUrl(newAddress = baseUrl)
            _customServerUrl.value = null
            onServerSettingsDismissed()
        }

        fun onServerSettingsDismissed() {
            _showServerSettingsDialog.value = null
        }
    }
