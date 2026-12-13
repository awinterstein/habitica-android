package com.habitrpg.wearos.habitica.ui.viewmodels

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.habitrpg.common.habitica.helpers.KeyHelper
import com.habitrpg.common.habitica.models.auth.UserAuthResponse
import com.habitrpg.wearos.habitica.data.ApiClient
import com.habitrpg.wearos.habitica.data.repositories.TaskRepository
import com.habitrpg.wearos.habitica.data.repositories.UserRepository
import com.habitrpg.wearos.habitica.managers.AppStateManager
import com.habitrpg.wearos.habitica.util.ExceptionHandlerBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class LoginViewModel
    @Inject
    constructor(
        userRepository: UserRepository,
        taskRepository: TaskRepository,
        exceptionBuilder: ExceptionHandlerBuilder,
        private val keyHelper: KeyHelper?,
        val sharedPreferences: SharedPreferences,
        val apiClient: ApiClient,
        appStateManager: AppStateManager,
    ) : BaseViewModel(userRepository, taskRepository, exceptionBuilder, appStateManager) {
        lateinit var onLoginCompleted: () -> Unit

        // Google login is not available for the self-hosted version.
        val isGoogleLoginSupported: Boolean = false

        @Suppress("UNUSED_PARAMETER")
        fun handleGoogleLogin(context: Context) = Unit

        private suspend fun handleAuthResponse(userAuthResponse: UserAuthResponse?) {
            if (userAuthResponse == null) return
            try {
                saveTokens(userAuthResponse.apiToken, userAuthResponse.id)
            } catch (e: Exception) {
                return
            }
            val user = userRepository.retrieveUser(true)
            taskRepository.retrieveTasks(user?.tasksOrder, true)
            onLoginCompleted()
        }

        @Throws(Exception::class)
        private fun saveTokens(
            api: String,
            user: String,
        ) {
            this.apiClient.updateAuthenticationCredentials(user, api)
            sharedPreferences.edit {
                putString("UserID", user)
                val encryptedKey =
                    try {
                        keyHelper?.encrypt(api)
                    } catch (e: Exception) {
                        null
                    }
                if ((encryptedKey?.length ?: 0) > 5) {
                    putString(user, encryptedKey)
                } else {
                    putString("APIToken", api)
                }
            }
        }
    }
