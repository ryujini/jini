package com.ryujini.jinijanggi.ui

import android.app.Activity
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.ryujini.jinijanggi.R
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.net.NetworkPolicy
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 전면 광고를 언제 띄울지 정하는 규칙 — 화면(GameScreen)과 시험이 같은 판단을 씁니다.
 *
 * - 이긴 판·무승부 판에는 광고를 보여 주지 않습니다.
 * - 진 판은 결과 연출이 끝난 뒤 한 번 보여 주고, 그때 실제로 못 보았다면
 *   결과창의 `새 대국` 을 누를 때 다시 띄웁니다.
 */
object AdPolicy {

    /** 결과가 낮을 때 광고를 띄울 차례인가. */
    fun showsAfterGame(outcome: Outcome): Boolean = outcome == Outcome.LOSE

    /** `새 대국` 을 누를 때 전면 광고를 먼저 띄워야 하는가. */
    fun showBeforeNextGame(outcome: Outcome, alreadyShown: Boolean): Boolean =
        outcome == Outcome.LOSE && !alreadyShown
}

/**
 * 한 판이 끝났을 때 보여 주는 전면 광고.
 *
 * 광고가 아직 안 실렸거나, 비행기 모드처럼 불러오지 못해도 대국 흐름이 막히지 않도록
 * [showThen] 은 어떤 경우에도 넘겨받은 동작을 정확히 한 번 실행합니다.
 *
 * 광고 단위·앱 ID 는 res/values/strings.xml 의 admob_* 값을 바꾸면 갈아끼울 수 있습니다.
 * (지금은 구글 공식 테스트 ID 입니다.)
 */
class InterstitialHelper(private val activity: Activity) {

    private var ad: InterstitialAd? = null
    private var loading = false

    private val unitId: String by lazy {
        runCatching { activity.getString(R.string.admob_interstitial_id) }.getOrDefault("")
    }

    /** 미리 불러 둡니다. 실패해도 조용히 넘어갑니다. '외부 인터넷 연결 허용' 이 꺼져 있으면 부르지 않습니다. */
    fun preload() {
        if (!NetworkPolicy.isAllowed()) return
        if (ad != null || loading || unitId.isEmpty()) return
        loading = true
        try {
            InterstitialAd.load(
                activity,
                unitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        this@InterstitialHelper.ad = ad
                        loading = false
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        loading = false
                        this@InterstitialHelper.ad = null
                        Log.d("JiniJanggi", "interstitial load failed: ${error.message}")
                    }
                }
            )
        } catch (e: Exception) {
            loading = false
            Log.d("JiniJanggi", "interstitial load exception: ${e.message}")
        }
    }

    /**
     * 광고가 준비돼 있으면 보여 주고, 닫히면(또는 실패하면) [then] 을 실행합니다.
     * 준비된 광고가 없으면 곧바로 [then] 을 실행하고 다음 판을 위해 미리 불러 둡니다.
     *
     * [onShown] 은 광고가 **실제로 화면에 뜨는 순간** 한 번 불립니다.
     * (광고가 없어 바로 [then] 으로 넘어간 경우에는 불리지 않으므로,
     * 결과창에서 '아직 못 봤으면 다시 띄우기' 같은 판단에 쓸 수 있습니다.)
     */
    fun showThen(onShown: (() -> Unit)? = null, then: () -> Unit) {
        val fired = AtomicBoolean(false)
        val proceed = {
            if (fired.compareAndSet(false, true)) then()
        }
        // 외부 인터넷 연결이 꺼져 있으면 이미 받아 둔 광고도 띄우지 않습니다.
        if (!NetworkPolicy.isAllowed()) {
            ad = null
            proceed()
            return
        }
        val current = ad
        if (current == null) {
            preload()
            proceed()
            return
        }
        ad = null
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preload()
                proceed()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.d("JiniJanggi", "interstitial show failed: ${error.message}")
                preload()
                proceed()
            }

            override fun onAdShowedFullScreenContent() {
                shownCallback?.invoke()
            }
        }
        shownCallback = onShown
        try {
            current.show(activity)
        } catch (e: Exception) {
            Log.d("JiniJanggi", "interstitial show exception: ${e.message}")
            preload()
            proceed()
        }
    }

    /** 이번에 띄운 광고가 화면에 뜰 때 부를 곳. */
    private var shownCallback: (() -> Unit)? = null
}
