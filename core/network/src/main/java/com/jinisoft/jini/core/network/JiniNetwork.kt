package com.jinisoft.jini.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** 지금 인터넷을 쓸 수 있는지(설정에서 '외부 인터넷 연결'을 끈 경우까지 함께 봅니다). */
object JiniNetwork {

    fun isOnline(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** 와이파이인지(큰 파일을 와이파이에서만 받고 싶을 때). */
    fun isWifi(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
