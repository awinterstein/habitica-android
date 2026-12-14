package com.habitrpg.android.habitica.helpers

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet6Address
import java.net.InetAddress

/**
 * Starting with Android 17, apps targeting it need the ACCESS_LOCAL_NETWORK runtime permission to
 * connect to the local network, otherwise connections silently time out. A self-hosted server often
 * runs there, so the permission is requested when the selected server resolves to a local address.
 */
object LocalNetworkAccess {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    private const val ENFORCED_SDK = 37

    fun isGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < ENFORCED_SDK ||
            ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    suspend fun isNeeded(
        context: Context,
        serverUrl: String,
    ): Boolean = !isGranted(context) && isLocalServer(serverUrl)

    private suspend fun isLocalServer(serverUrl: String): Boolean =
        withContext(Dispatchers.IO) {
            val host = serverUrl.toUri().host ?: return@withContext false
            try {
                InetAddress.getAllByName(host).any { it.isLocal() }
            } catch (e: Exception) {
                false
            }
        }

    private fun InetAddress.isLocal(): Boolean =
        isSiteLocalAddress ||
            isLinkLocalAddress ||
            // IPv6 unique local addresses (fc00::/7)
            (this is Inet6Address && (address[0].toInt() and 0xfe) == 0xfc)
}
