package com.jinisoft.jinibasket.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

/**
 * 내려받은 APK 의 서명이 지금 설치된 앱과 같은지 확인합니다.
 *
 * 서명이 다르면 안드로이드는 덮어쓰기 설치를 거부합니다(기존 앱을 지워야 함).
 * 미리 알고 안내하면 사용자가 이유를 모른 채 '설치 실패' 화면을 보는 일이 없습니다.
 */
object ApkSignature {

    /** 같으면 true, 다르면 false, 판단할 수 없으면 null(그냥 진행). */
    fun sameAsInstalled(context: Context, apk: File): Boolean? {
        return runCatching {
            val manager = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val archive = manager.getPackageArchiveInfo(apk.absolutePath, flags) ?: return null
            val installed = manager.getPackageInfo(context.packageName, flags)
            val newCerts = signerDigests(archive)
            val oldCerts = signerDigests(installed)
            if (newCerts.isEmpty() || oldCerts.isEmpty()) null else newCerts == oldCerts
        }.getOrNull()
    }

    private fun signerDigests(info: PackageInfo): Set<String> {
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (info.signingInfo ?: return emptySet()).apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: return emptySet()
        }
        val digest = MessageDigest.getInstance("SHA-256")
        return certs.mapNotNull { cert ->
            digest.reset()
            digest.digest(cert.toByteArray())
                .joinToString("") { byte -> String.format(java.util.Locale.US, "%02x", byte) }
        }.toSet()
    }
}
