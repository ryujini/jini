package com.jinisoft.jini.agent.island;

import android.view.View;

import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelStoreOwner;
import androidx.lifecycle.ViewTreeLifecycleOwner;
import androidx.lifecycle.ViewTreeViewModelStoreOwner;
import androidx.savedstate.SavedStateRegistryOwner;
import androidx.savedstate.ViewTreeSavedStateRegistryOwner;

/**
 * 오버레이 창의 ComposeView 에 생명주기 소유자를 붙여 주는 작은 통로(자바).
 *
 * <p>{@code ViewTreeLifecycleOwner} 같은 클래스는 바이트코드로는 public 이지만
 * Kotlin 메타데이터에서는 감춰져 있어 Kotlin 코드에서 이름으로 참조할 수 없습니다.
 * 그래서 이 한 곳만 자바로 두고, Kotlin 쪽({@code DynamicIslandOverlay})은 이 메서드만 부릅니다.
 */
public final class IslandWindowOwners {

    private IslandWindowOwners() {
    }

    /**
     * ComposeView 가 필요로 하는 세 가지 소유자(Lifecycle · SavedStateRegistry · ViewModelStore)를
     * 한 번에 붙입니다(Activity 없이 WindowManager 에 Compose 를 그리기 위한 최소 설정).
     */
    public static void attach(
            View view,
            LifecycleOwner lifecycleOwner,
            SavedStateRegistryOwner savedStateOwner,
            ViewModelStoreOwner viewModelOwner
    ) {
        ViewTreeLifecycleOwner.set(view, lifecycleOwner);
        ViewTreeSavedStateRegistryOwner.set(view, savedStateOwner);
        ViewTreeViewModelStoreOwner.set(view, viewModelOwner);
    }

    /** 창을 떼어 낼 때 소유자 참조를 풀어 둡니다(오래 남는 참조 방지). */
    public static void detach(View view) {
        ViewTreeLifecycleOwner.set(view, null);
        ViewTreeSavedStateRegistryOwner.set(view, null);
        ViewTreeViewModelStoreOwner.set(view, null);
    }
}
