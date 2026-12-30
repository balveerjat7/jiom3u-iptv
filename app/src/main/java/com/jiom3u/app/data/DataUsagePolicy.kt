package com.jiom3u.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.jiom3u.app.model.JioTvQuality
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

enum class NetworkKind {
    WIFI,
    MOBILE,
    OTHER
}

object DataUsagePolicy {

    const val UNLIMITED_HEIGHT = Int.MAX_VALUE
    const val HD_ONLY_MOBILE_CAP = 480

    fun detectNetworkKind(context: Context): NetworkKind {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkKind.OTHER
        val network = cm.activeNetwork ?: return NetworkKind.OTHER
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkKind.OTHER
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkKind.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkKind.MOBILE
            else -> NetworkKind.OTHER
        }
    }

    fun observeNetworkKind(context: Context): Flow<NetworkKind> = callbackFlow {
        val appCtx = context.applicationContext
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(NetworkKind.OTHER)
            close()
            return@callbackFlow
        }
        trySend(detectNetworkKind(appCtx))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(detectNetworkKind(appCtx))
            }

            override fun onLost(network: Network) {
                trySend(detectNetworkKind(appCtx))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(detectNetworkKind(appCtx))
            }
        }
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(req, callback) }
        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    /**
     * Computes maximum allowed video height for the current network and user data-saver settings.
     * Returns [UNLIMITED_HEIGHT] when no cap applies.
     */
    fun computeMaxVideoHeight(
        networkKind: NetworkKind,
        mobileDataMaxHeight: Int,
        hdOnlyOnWifi: Boolean
    ): Int {
        if (networkKind != NetworkKind.MOBILE) return UNLIMITED_HEIGHT
        val configuredCap = if (mobileDataMaxHeight > 0) mobileDataMaxHeight else UNLIMITED_HEIGHT
        val wifiOnlyCap = if (hdOnlyOnWifi) HD_ONLY_MOBILE_CAP else UNLIMITED_HEIGHT
        return minOf(configuredCap, wifiOnlyCap)
    }

    fun describeActiveLimit(
        networkKind: NetworkKind,
        mobileDataMaxHeight: Int,
        hdOnlyOnWifi: Boolean
    ): String? {
        if (networkKind != NetworkKind.MOBILE) return null
        val cap = computeMaxVideoHeight(networkKind, mobileDataMaxHeight, hdOnlyOnWifi)
        if (cap == UNLIMITED_HEIGHT) return null
        return if (hdOnlyOnWifi && (mobileDataMaxHeight <= 0 || mobileDataMaxHeight > HD_ONLY_MOBILE_CAP)) {
            "Data Saver: ${cap}p (Wi-Fi only HD)"
        } else {
            "Data Saver: ${cap}p (Mobile Data)"
        }
    }

    /**
     * Maps preferred JioTV Go stream quality to a lower tier when a mobile-data height cap is active.
     */
    fun computeEffectiveJioQuality(
        preferred: JioTvQuality,
        networkKind: NetworkKind,
        mobileDataMaxHeight: Int,
        hdOnlyOnWifi: Boolean
    ): JioTvQuality {
        val cap = computeMaxVideoHeight(networkKind, mobileDataMaxHeight, hdOnlyOnWifi)
        if (cap == UNLIMITED_HEIGHT) return preferred
        return when {
            cap <= 360 -> JioTvQuality.LOW
            cap <= 540 -> if (preferred == JioTvQuality.LOW) JioTvQuality.LOW else JioTvQuality.MEDIUM
            else -> preferred
        }
    }

    /**
     * Resolves the effective JioTV Go quality for a requested quality when the
     * "Max video quality" ([AppSettings.preferMaxVideoQuality]) setting is on.
     * Max quality always uses the adaptive stream (AUTO) so the player can pick
     * the highest bitrate the stream offers; a data-saver height cap still
     * applies through the player's maxVideoHeight constraints.
     */
    fun resolveJioQualityForMax(
        preferred: JioTvQuality,
        preferMaxVideoQuality: Boolean,
        networkKind: NetworkKind,
        mobileDataMaxHeight: Int,
        hdOnlyOnWifi: Boolean
    ): JioTvQuality {
        if (preferMaxVideoQuality) return JioTvQuality.AUTO
        return computeEffectiveJioQuality(preferred, networkKind, mobileDataMaxHeight, hdOnlyOnWifi)
    }
}
