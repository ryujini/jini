package com.jinisoft.jini.jolraman.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jinisoft.jini.jolraman.engine.Job
import com.jinisoft.jini.jolraman.engine.MonsterKind
import com.jinisoft.jini.jolraman.engine.NpcRole
import com.jinisoft.jini.jolraman.engine.Zones
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * 에셋 경로표. 화면에 쓰는 그림이 모두 여기에 모여 있어, 이름이 하나만 틀려도 단위 테스트에서 잡힙니다.
 */
object AssetMap {

    fun map(zoneId: String): String? = when (zoneId) {
        Zones.FIELD -> "maps/map_field.webp"
        Zones.DUNGEON -> "maps/map_dungeon.webp"
        Zones.VILLAGE -> "maps/map_town.webp"
        // 새로 연 고레벨 사냥터는 바닥을 도형으로 그립니다(지도 그림 없음).
        else -> null
    }

    fun hero(job: Job): String = when (job) {
        Job.KNIGHT -> "sprites/hero_knight.png"
        Job.ELF -> "sprites/hero_elf.png"
        Job.WIZARD -> "sprites/hero_mage.png"
        Job.MONARCH -> "sprites/hero_lord.png"
    }

    fun mob(kind: MonsterKind): String = when (kind) {
        MonsterKind.SLIME -> "sprites/mob_slime.png"
        MonsterKind.GOBLIN -> "sprites/mob_goblin.png"
        MonsterKind.SKELETON -> "sprites/mob_skeleton.png"
        MonsterKind.ORC -> "sprites/mob_orc.png"
        MonsterKind.WOLF, MonsterKind.WEREWOLF -> "sprites/mob_wolf.png"
        MonsterKind.DEATH_KNIGHT -> "sprites/mob_deathknight.png"
        MonsterKind.DRAGON -> "sprites/mob_dragon.png"
        MonsterKind.DRAKE -> "sprites/mob_dragon.png"
        MonsterKind.WYVERN -> "sprites/mob_dragon.png"
        MonsterKind.BULL -> "sprites/mob_bull.png"
        MonsterKind.GHOUL -> "sprites/mob_skeleton.png"
        MonsterKind.OMAN_KNIGHT -> "sprites/mob_deathknight.png"
    }

    fun npc(role: NpcRole): String = when (role) {
        NpcRole.TELEPORTER -> "sprites/npc_teleporter.png"
        NpcRole.BLACKSMITH -> "sprites/npc_blacksmith.png"
        NpcRole.SHOP -> "sprites/npc_merchant.png"
        NpcRole.WAREHOUSE -> "sprites/npc_storage.png"
    }

    /**
     * 장비 강화 단계에 따라 등 뒤에 펼쳐지는 날개.
     * +5 이상 은빛, +7 이상 금빛, +9 이상 불꽃 날개(시안 1번의 장비 작용/강화).
     */
    fun wings(level: Int): String? = when {
        level >= 9 -> "sprites/wings_fire.png"
        level >= 7 -> "sprites/wings_gold.png"
        level >= 5 -> "sprites/wings_silver.png"
        else -> null
    }

    fun icon(name: String): String = "icons/$name.png"

    const val ATTACK = "icons/attack.png"
    const val COIN = "icons/coin.png"
    const val GEM = "icons/gem.png"
    const val BAG = "icons/bag.png"
    const val SHOP = "icons/shop.png"
    const val ENHANCE = "icons/enhance.png"
    const val QUEST = "icons/quest.png"
    const val SETTINGS = "icons/settings.png"
    const val POTION_RED = "icons/potion_red.png"
    const val POTION_BLUE = "icons/potion_blue.png"
    /** 마법서(스킬) 패널 버튼. 기존 번개 그림을 씁니다. */
    const val SKILL = "icons/lightning.png"
}

/**
 * 게임 그림을 한 번만 풀어 두고 함께 쓰는 저장소.
 *
 * - 지도는 2048 폭, 스프라이트는 512, 아이콘은 128 로만 디코딩해 메모리를 아낍니다(inSampleSize).
 * - 처음 그릴 때는 아직 없으므로 null 을 돌려주고, 뒤에서 조용히 풀어 둡니다.
 *   화면은 매 프레임 다시 그려지므로 그림이 준비되면 다음 프레임부터 자연스럽게 나타납니다.
 * - 오래 안 쓴 그림은 LruCache 가 스스로 버려 저사양 기기에서 OOM 이 나지 않습니다.
 */
class GameAssets(context: Context?) {

    private val resolver = context?.assets

    private val cache = object : LruCache<String, ImageBitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    private val loading = LinkedHashSet<String>()

    @Volatile private var released = false

    /** 그림이 새로 준비될 때마다 올라가는 번호. 화면(Compose)이 이 값을 읽어 다시 그립니다. */
    val version = mutableIntStateOf(0)

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "jolraman-assets").apply { isDaemon = true }
    }

    /** 준비된 그림. 아직 없으면 null 이고, 뒤에서 한 번만 풀어 둡니다. */
    fun get(path: String): ImageBitmap? {
        val ready = cache.get(path)
        if (ready != null) return ready
        schedule(path)
        return null
    }

    /** 구역 지도를 미리 풀어 둡니다(이동할 때 끊김이 없게). */
    fun preloadZone(zoneId: String) {
        AssetMap.map(zoneId)?.let { schedule(it) }
        schedule(AssetMap.hero(Job.KNIGHT))
    }

    fun release() {
        released = true
        cache.evictAll()
        executor.shutdownNow()
    }

    @Synchronized
    private fun schedule(path: String) {
        if (released || resolver == null) return
        if (cache.get(path) != null || loading.contains(path)) return
        if (loading.size > 8) return
        loading.add(path)
        runCatching {
            executor.execute {
                val image = runCatching { decode(path) }.getOrNull()
                synchronized(this) {
                    loading.remove(path)
                    if (image != null && !released) {
                        cache.put(path, image)
                        version.intValue++
                    }
                }
            }
        }.onFailure { loading.remove(path) }
    }

    private fun decode(path: String): ImageBitmap? {
        val assets = resolver ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val target = targetSize(path)
        var sample = 1
        var w = bounds.outWidth
        var h = bounds.outHeight
        while (w / 2 >= target && h / 2 >= target && sample < 8) {
            sample *= 2
            w /= 2
            h /= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap: Bitmap = assets.open(path).use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        return bitmap.asImageBitmap()
    }

    private fun targetSize(path: String): Int = when {
        path.startsWith("maps/") -> 2048
        path.startsWith("sprites/") -> 512
        else -> 128
    }

    companion object {
        /** 캐시 상한(48MB). 지도 1장 + 스프라이트 여러 장이 들어갑니다. */
        private const val MAX_BYTES = 48 * 1024 * 1024
    }
}

/**
 * 그림을 발밑 기준으로 그립니다. 그림이 없으면 false 를 돌려주어 예전 도형 그림으로 넘어갑니다.
 *
 * @param cx 발밑 가운데 x
 * @param groundY 발밑 y
 * @param height 그림 높이(px)
 * @param flipX 왼쪽을 볼 때 좌우 반전
 * @param tint 피격 때 하얗게 번쩍이는 색
 */
fun DrawScope.drawAsset(
    image: ImageBitmap?,
    cx: Float,
    groundY: Float,
    height: Float,
    flipX: Boolean = false,
    alpha: Float = 1f,
    tint: Color? = null
): Boolean {
    if (image == null || height <= 0f) return false
    val width = height * image.width / image.height
    if (width <= 0f) return false
    val dst = IntOffset((cx - width / 2f).roundToInt(), (groundY - height).roundToInt())
    val dstSize = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1))
    val filter = if (tint == null) null else ColorFilter.tint(tint)
    if (flipX) {
        scale(scaleX = -1f, scaleY = 1f, pivot = Offset(cx, groundY)) {
            drawImage(
                image = image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(image.width, image.height),
                dstOffset = dst,
                dstSize = dstSize,
                alpha = alpha.coerceIn(0f, 1f),
                colorFilter = filter,
                filterQuality = FilterQuality.Medium
            )
        }
    } else {
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = dst,
            dstSize = dstSize,
            alpha = alpha.coerceIn(0f, 1f),
            colorFilter = filter,
            filterQuality = FilterQuality.Medium
        )
    }
    return true
}
