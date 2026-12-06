package com.jinisoft.jini.agent.island

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.DisplayCutout
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import com.jinisoft.jini.agent.MainActivity
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import com.jinisoft.jini.core.ui.JiniTheme
import kotlinx.coroutines.flow.StateFlow

/**
 * 상단 알약 창(오버레이).
 *
 * `WindowManager` 에 [ComposeView] 를 붙여 그립니다. 화면 구성(회전·폴더블 펼침)이 바뀌면
 * 표시 정보와 컷아웃을 다시 읽어 자리를 다시 잡습니다.
 *
 * 창 설정:
 * - [WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY] (다른 앱 위에 그리기 권한 필요)
 * - `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL` — 키보드·포커스를 뺏지 않고, 알약 바깥 터치는
 *   아래 앱으로 그대로 전달합니다(창 크기가 알약 크기만 하므로 알약만 터치됩니다).
 */
class DynamicIslandOverlay(
    private val context: Context,
    private val state: StateFlow<DynamicIslandState>
) {

    private val windowManager: WindowManager? =
        context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    private var view: ComposeView? = null
    private var params: WindowManager.LayoutParams? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var shown = false

    private val displayManager: DisplayManager? =
        context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager

    /** 화면 구성이 바뀌면(회전 등) 자리를 다시 잡습니다. */
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) = refreshPlacement()
    }

    val isShown: Boolean get() = shown

    /** 창을 붙입니다. 이미 떠 있으면 true. 권한·창 관리자 문제로 실패하면 false. */
    fun show(): Boolean {
        if (shown) return true
        val manager = windowManager ?: return false
        if (!IslandOverlayPermission.canDraw(context)) return false
        return runCatching {
            val owner = OverlayLifecycleOwner().also { it.attach() }
            val compose = ComposeView(context).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
                // Activity 없이 Compose 를 그리기 위한 최소 소유자(자바 도우미 — IslandWindowOwners 참고).
                IslandWindowOwners.attach(this, owner, owner, owner)
                setContent {
                    JiniTheme {
                        val islandState by state.collectAsState()
                        DynamicIslandOverlayContent(
                            state = islandState,
                            onToggle = { id -> DynamicIslandController.toggleExpanded(id) },
                            onAction = { openAgentScreen() }
                        )
                    }
                }
            }
            val layoutParams = buildParams()
            applyPlacement(layoutParams)
            manager.addView(compose, layoutParams)
            view = compose
            params = layoutParams
            lifecycleOwner = owner
            shown = true
            registerDisplayListener()
            true
        }.getOrElse { throwable ->
            JiniCrashLogging.reportNonFatal("agent:island", throwable, "상단 알약 창을 열지 못했습니다")
            discard()
            false
        }
    }

    /** 창을 떼어 냅니다. */
    fun hide() {
        unregisterDisplayListener()
        discard()
        shown = false
    }

    /** 컷아웃·상태 표시줄 정보를 다시 읽어 자리를 다시 잡습니다(회전·펼침). */
    fun refreshPlacement() {
        val manager = windowManager ?: return
        val compose = view ?: return
        val layoutParams = params ?: return
        if (!shown) return
        runCatching {
            applyPlacement(layoutParams)
            manager.updateViewLayout(compose, layoutParams)
        }
    }

    // ── 내부 ────────────────────────────────────────────────

    private fun discard() {
        val manager = windowManager
        val compose = view
        view = null
        params = null
        if (manager != null && compose != null) {
            runCatching { manager.removeView(compose) }
            // 창에서 떨어낸 뒤 소유자 참조를 콜아 둡니다(오래 남는 참조 방지).
            runCatching { IslandWindowOwners.detach(compose) }
        }
        lifecycleOwner?.destroy()
        lifecycleOwner = null
    }

    private fun buildParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            title = "지니 에이전트 상단 알약"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // 컷아웃(카메라 홀) 아래에 붙어도 잘리지 않게 합니다.
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

    /** 지금 화면 크기·컷아웃으로 창 위치를 계산해 넣습니다. */
    private fun applyPlacement(layoutParams: WindowManager.LayoutParams) {
        val density = context.resources.displayMetrics.density
        val screenWidth: Int
        val screenHeight: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager?.currentWindowMetrics?.bounds
            screenWidth = bounds?.width() ?: context.resources.displayMetrics.widthPixels
            screenHeight = bounds?.height() ?: context.resources.displayMetrics.heightPixels
        } else {
            screenWidth = context.resources.displayMetrics.widthPixels
            screenHeight = context.resources.displayMetrics.heightPixels
        }
        val placement = DynamicIslandGeometry.placement(
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            cutout = readTopCutout(),
            statusBarHeightPx = statusBarHeightPx(),
            pillHeightPx = (PILL_HEIGHT_DP * density).toInt(),
            edgeMarginPx = (EDGE_MARGIN_DP * density).toInt(),
            verticalGapPx = (VERTICAL_GAP_DP * density).toInt()
        )
        // gravity 가 CENTER_HORIZONTAL 이므로 x 는 화면 가운데에서의 어긋남(px)입니다.
        layoutParams.x = placement.centerX - screenWidth / 2
        layoutParams.y = placement.top
    }

    /** 위쪽 컷아웃 영역을 읽습니다(없으면 null). */
    private fun readTopCutout(): CutoutBounds? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val cutout: DisplayCutout = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                windowManager?.currentWindowMetrics?.windowInsets?.displayCutout

            else -> {
                @Suppress("DEPRECATION")
                windowManager?.defaultDisplay?.cutout
            }
        } ?: return null
        val rects = cutout.boundingRects
        if (rects.isNullOrEmpty()) return null
        // 위쪽 가장자리에 붙은 사각형만 모아 하나로 합칩니다(좌우 펀치홀 대응).
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = Int.MIN_VALUE
        var bottom = Int.MIN_VALUE
        rects.forEach { rect ->
            if (rect.width() > 0 && rect.height() > 0 && rect.top <= 4) {
                if (rect.left < left) left = rect.left
                if (rect.top < top) top = rect.top
                if (rect.right > right) right = rect.right
                if (rect.bottom > bottom) bottom = rect.bottom
            }
        }
        if (left == Int.MAX_VALUE) return null
        return CutoutBounds(left = left, top = top, right = right, bottom = bottom)
    }

    /** 상태 표시줄 높이(px). 시스템 리소스가 없으면 24dp 로 봅니다. */
    private fun statusBarHeightPx(): Int {
        val res = context.resources
        val id = res.getIdentifier("status_bar_height", "dimen", "android")
        val fromSystem = if (id > 0) runCatching { res.getDimensionPixelSize(id) }.getOrDefault(0) else 0
        return if (fromSystem > 0) fromSystem else (24 * res.displayMetrics.density).toInt()
    }

    private fun registerDisplayListener() {
        runCatching { displayManager?.registerDisplayListener(displayListener, null) }
    }

    private fun unregisterDisplayListener() {
        runCatching { displayManager?.unregisterDisplayListener(displayListener) }
    }

    /** 알약의 액션을 누르면 지니 에이전트 화면을 엽니다. */
    private fun openAgentScreen() {
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }.onFailure {
            JiniCrashLogging.reportNonFatal("agent:island", it, "상단 알약에서 에이전트 화면을 열지 못했습니다")
        }
    }

    companion object {
        /** 접힌 알약 높이(dp) — 배치 계산과 화면 그리기가 같은 값을 씁니다. */
        const val PILL_HEIGHT_DP = 34f

        /** 상태 표시줄 띠 아래로 띄우는 간격(dp). */
        private const val VERTICAL_GAP_DP = 2f

        /** 화면 양옆 최소 여백(dp). */
        private const val EDGE_MARGIN_DP = 8f
    }
}

/**
 * 오버레이 창 안의 Compose 가 쓰는 최소 생명주기 소유자.
 *
 * ComposeView 는 Activity 없이도 `LifecycleOwner` · `SavedStateRegistryOwner` ·
 * `ViewModelStoreOwner` 가 있으면 동작합니다(사양 §9-3).
 */
private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val registry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun attach() {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
        runCatching {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
    }
}
