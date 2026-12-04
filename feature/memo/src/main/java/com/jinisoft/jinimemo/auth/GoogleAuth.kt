package com.jinisoft.jinimemo.auth

import android.accounts.Account
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.IntentSender
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.jinisoft.jinimemo.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** 드라이브 접근 동의 화면을 띄워야 할 때 던집니다. */
class DriveConsentRequired(val intentSender: IntentSender) : Exception("드라이브 접근 동의가 필요합니다.")

/** 구글 캘린더 접근 동의 화면을 띄워야 할 때 던집니다. */
class CalendarConsentRequired(val intentSender: IntentSender) : Exception("구글 캘린더 접근 동의가 필요합니다.")

/** 로그인한 구글 계정. (Firebase 없이 폰에 직접 저장합니다) */
data class GoogleAccount(
    val email: String,
    val displayName: String? = null,
)

/**
 * Google 로그인과 Google Drive·Calendar 접근 토큰을 맡습니다.
 *
 * 통합 앱(com.jinisoft.jini)에는 google-services.json 이 없어 Firebase 가 초기화되지 않습니다.
 * 예전에는 FirebaseAuth 로 로그인 상태를 확인했는데, 그 경우 앱을 켜는 순간
 * "Default FirebaseApp is not initialized" 로 튕겼습니다. 지금은 Firebase 를 아예 쓰지 않습니다.
 *
 * 1. 로그인: Credential Manager 로 기기의 Google 계정 ID 토큰을 받아, 그 안의 이메일·이름을
 *    SharedPreferences 에 저장합니다. 로그인 상태는 앱을 껐다 켜도 유지됩니다.
 * 2. 드라이브 접근: `drive.appdata` 범위의 액세스 토큰을 받습니다.
 *    처음 한 번은 동의 화면이 필요하므로 [DriveConsentRequired] 로 알려 줍니다.
 */
class GoogleAuth(private val context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 로그인한 계정 이메일. 로그아웃 상태면 null. */
    val accountEmail: String?
        get() = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }

    /** 로그인한 계정 이름(없으면 null). */
    val displayName: String?
        get() = prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() }

    /** 로그인했는지. */
    val isSignedIn: Boolean
        get() = accountEmail != null

    /** 로그인한 계정(이메일·이름). 로그아웃 상태면 null. */
    val currentUser: GoogleAccount?
        get() = accountEmail?.let { GoogleAccount(it, displayName) }

    private var cachedToken: String? = null
    private var cachedTokenExpiresAt: Long = 0L
    private var cachedCalendarToken: String? = null
    private var cachedCalendarExpiresAt: Long = 0L

    /** 로그인 창을 띄우고 성공하면 구글 계정을 돌려줍니다. */
    suspend fun signIn(activityContext: Context): GoogleAccount {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(
                GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId())
                    .setAutoSelectEnabled(false)
                    .build()
            )
            .build()

        val response = CredentialManager.create(activityContext).getCredential(activityContext, request)
        val credential = response.credential
        require(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "구글 로그인 정보를 읽을 수 없습니다."
        }
        val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val email = emailOf(googleCredential)
            ?: throw IllegalStateException("구글 계정 이메일을 읽지 못했습니다. 폰 설정 > 계정에서 Google 계정을 확인해 주세요.")
        val account = GoogleAccount(email = email, displayName = googleCredential.displayName)
        saveAccount(account)
        return account
    }

    fun signOut() {
        clearAccount()
    }

    /**
     * 로그인 직후 드라이브 접근 권한을 확인합니다. (동의 화면은 Activity 가 띄워야 합니다)
     * 이미 동의한 계정이면 조용히 토큰만 받아 옵니다.
     */
    suspend fun ensureDriveAccess(activity: Activity) {
        val email = requireEmail()
        try {
            currentToken()
            return
        } catch (e: DriveConsentRequired) {
            // 아래에서 동의 화면을 직접 띄웁니다.
        }

        val request = AuthorizationRequest.builder()
            .setAccount(Account(email, "com.google"))
            .setRequestedScopes(listOf(Scope(DRIVE_APPDATA_SCOPE)))
            .build()
        val result = Identity.getAuthorizationClient(activity).authorize(request).await()
        if (result.hasResolution()) {
            val pending = result.pendingIntent
                ?: throw IllegalStateException("드라이브 접근 동의 화면을 열 수 없습니다.")
            throw DriveConsentRequired(pending.intentSender)
        }
        val token = result.accessToken ?: throw IllegalStateException("드라이브 접근 토큰을 받지 못했습니다.")
        cache(token)
    }

    /**
     * 저장된 액세스 토큰(없거나 만료됐으면 새로 받기). 드라이브 요청에서 부릅니다.
     * 사용자가 동의를 취소했으면 [DriveConsentRequired] 를 던집니다.
     */
    suspend fun currentToken(forceRefresh: Boolean = false): String {
        if (!forceRefresh) {
            val cached = cachedToken
            if (cached != null && System.currentTimeMillis() < cachedTokenExpiresAt) return cached
        }
        val email = requireEmail()
        val token = withContext(Dispatchers.IO) {
            try {
                GoogleAuthUtil.getToken(
                    context,
                    Account(email, "com.google"),
                    "oauth2:$DRIVE_APPDATA_SCOPE",
                )
            } catch (e: UserRecoverableAuthException) {
                val intent = e.intent ?: throw IllegalStateException("드라이브 접근 동의가 필요합니다.")
                val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
                throw DriveConsentRequired(pending.intentSender)
            }
        }
        cache(token)
        return token
    }

    private fun cache(token: String) {
        cachedToken = token
        cachedTokenExpiresAt = System.currentTimeMillis() + TOKEN_LIFETIME_MS
    }

    /**
     * 일정 등록에 쓰는 구글 캘린더 액세스 토큰(`calendar.events`).
     * 처음 한 번은 동의가 필요하므로 [CalendarConsentRequired] 로 알려 줍니다.
     */
    suspend fun calendarToken(forceRefresh: Boolean = false): String {
        if (!forceRefresh) {
            val cached = cachedCalendarToken
            if (cached != null && System.currentTimeMillis() < cachedCalendarExpiresAt) return cached
        }
        val email = requireEmail()
        val token = withContext(Dispatchers.IO) {
            try {
                GoogleAuthUtil.getToken(
                    context,
                    Account(email, "com.google"),
                    "oauth2:$CALENDAR_SCOPE",
                )
            } catch (e: UserRecoverableAuthException) {
                val intent = e.intent ?: throw IllegalStateException("구글 캘린더 접근 동의가 필요합니다.")
                val pending = PendingIntent.getActivity(context, 1, intent, PendingIntent.FLAG_IMMUTABLE)
                throw CalendarConsentRequired(pending.intentSender)
            }
        }
        cachedCalendarToken = token
        cachedCalendarExpiresAt = System.currentTimeMillis() + TOKEN_LIFETIME_MS
        return token
    }

    /** 액티비티에서 구글 캘린더 접근 동의 화면을 띄웁니다(일정 등록에서). */
    suspend fun ensureCalendarAccess(activity: Activity) {
        val email = requireEmail()
        try {
            calendarToken()
            return
        } catch (e: CalendarConsentRequired) {
            // 아래에서 동의 화면을 직접 띄웁니다.
        }
        val request = AuthorizationRequest.builder()
            .setAccount(Account(email, "com.google"))
            .setRequestedScopes(listOf(Scope(DRIVE_APPDATA_SCOPE), Scope(CALENDAR_SCOPE)))
            .build()
        val result = Identity.getAuthorizationClient(activity).authorize(request).await()
        if (result.hasResolution()) {
            val pending = result.pendingIntent
                ?: throw IllegalStateException("구글 캘린더 접근 동의 화면을 열 수 없습니다.")
            throw CalendarConsentRequired(pending.intentSender)
        }
        val token = result.accessToken ?: throw IllegalStateException("구글 캘린더 접근 토큰을 받지 못했습니다.")
        cachedCalendarToken = token
        cachedCalendarExpiresAt = System.currentTimeMillis() + TOKEN_LIFETIME_MS
    }

    private fun requireEmail(): String = accountEmail ?: throw IllegalStateException("Google 로그인이 필요합니다.")

    private fun saveAccount(account: GoogleAccount) {
        val previous = accountEmail
        prefs.edit()
            .putString(KEY_EMAIL, account.email)
            .putString(KEY_NAME, account.displayName)
            .apply()
        if (previous != account.email) {
            // 다른 계정으로 로그인했으면 예전 계정으로 받아 둔 토큰을 버립니다.
            clearTokens()
        }
    }

    private fun clearAccount() {
        prefs.edit().clear().apply()
        clearTokens()
    }

    private fun clearTokens() {
        cachedToken = null
        cachedTokenExpiresAt = 0L
        cachedCalendarToken = null
        cachedCalendarExpiresAt = 0L
    }

    /** ID 토큰(JWT) 안의 email. 읽지 못하면 자격 증명의 id(= 보통 이메일)를 씁니다. */
    private fun emailOf(credential: GoogleIdTokenCredential): String? {
        val fromToken = try {
            val payload = credential.idToken.split('.').getOrNull(1)
            if (payload != null) {
                val json = String(
                    android.util.Base64.decode(payload, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING),
                    Charsets.UTF_8,
                )
                JSONObject(json).optString("email").takeIf { it.contains('@') }
            } else {
                null
            }
        } catch (t: Throwable) {
            null
        }
        if (fromToken != null) return fromToken
        return credential.id.takeIf { it.contains('@') }
    }

    /** google-services.json 의 웹 클라이언트 ID. */
    private fun webClientId(): String {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId != 0) {
            val value = context.getString(resId)
            if (value.isNotBlank()) return value
        }
        return BuildConfig.WEB_CLIENT_ID
    }

    companion object {
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events"
        private const val TOKEN_LIFETIME_MS = 45 * 60 * 1000L
        private const val PREFS_NAME = "jini_google_account"
        private const val KEY_EMAIL = "email"
        private const val KEY_NAME = "display_name"
    }
}
