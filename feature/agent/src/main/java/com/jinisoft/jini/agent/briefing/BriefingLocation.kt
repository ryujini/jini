package com.jinisoft.jini.agent.briefing

import android.Manifest
import android.content.Context
import android.location.LocationManager
import android.os.Build
import com.jinisoft.jini.agent.data.AgentSettings
import com.jinisoft.jini.agent.permissions.AgentPermissionsGateway

/**
 * 브리핑에 쓸 좌표.
 *
 * 위치 권한이 있고 마지막으로 알던 위치가 있으면 그 좌표를, 없으면 설정의 기본 좌표(서울)를 씁니다.
 * 좌표는 날씨 조회에만 쓰이고 저장되지 않습니다(캐시에는 날씨 값만 남습니다).
 */
object BriefingLocation {

    fun coordinates(context: Context, settings: AgentSettings): Pair<Double, Double> {
        if (!settings.useLocation) return settings.weatherLatitude to settings.weatherLongitude
        val fine = AgentPermissionsGateway.granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = AgentPermissionsGateway.granted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (!fine && !coarse) return settings.weatherLatitude to settings.weatherLongitude
        return try {
            val manager = context.getSystemService(LocationManager::class.java)
            val provider = manager?.getProviders(true)?.firstOrNull() ?: return settings.weatherLatitude to settings.weatherLongitude
            val location = manager.getLastKnownLocation(provider) ?: return settings.weatherLatitude to settings.weatherLongitude
            location.latitude to location.longitude
        } catch (t: SecurityException) {
            settings.weatherLatitude to settings.weatherLongitude
        } catch (t: Throwable) {
            settings.weatherLatitude to settings.weatherLongitude
        }
    }
}
