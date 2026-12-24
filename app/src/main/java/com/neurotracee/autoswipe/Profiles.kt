package com.neurotracee.autoswipe

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 一套「场景」= 一次滑动全部可调的参数。
 *
 * 典型用法：刷短视频一套（向上、随机 2–30 秒、用系统轨迹），
 * 看小说一套（向上、固定 8 秒、用我录的那条慢速轨迹），
 * 刷横向列表一套（向左、快一点）。
 * 以前这些只能全局存一份，换个 App 就得进设置改一遍；现在存成几套，点一下切。
 *
 * 只装「跟滑动行为有关」的东西。主题、语言、更新源、悬浮球显示与否这些是本机偏好，
 * 跟场景无关，不进这里——否则切场景会顺手把深色模式换掉，很怪。
 */
data class Scene(
    val dir: String = "up",
    val gapMode: String = "random",
    val gapMin: Int = 2,
    val gapMax: Int = 30,
    val gapFixed: Int = 5,
    val speedMode: String = "fixed",
    val speedMin: Float = 0.9f,
    val speedMax: Float = 1.1f,
    val speedFixed: Float = 1f,
    val pathSource: String = "auto",
    /** 仅用于存档兼容；轨迹池全局共享，切换场景时不会用它回滚 AppPrefs.recordedPaths */
    val recordedPaths: String = "",
    val seqDigits: String = "",
    val seqModes: String = "",
    val seqOn: Boolean = false,
    val jitter: Boolean = true,
    val aspect: Float = 2.2f
)

data class Profile(
    val id: String,
    val name: String,
    val scene: Scene
)

/**
 * 内置预设：常见的几种刷法先备好，用户点一下就有，不必从零调四个参数。
 * 只是「起点」，加进去之后照样能改名、能再微调。
 */
data class Preset(
    val key: String,
    val zh: String,
    val en: String,
    val scene: Scene
) {
    fun displayName(): String = if (AppPrefs.lang == "en") en else zh
}

/**
 * 场景库：存成一条 JSON 放在同一个 SharedPreferences 里，最多 [MAX] 套。
 *
 * 切换场景 = 把这一套的参数整批写回 [AppPrefs]（一次落盘、一条日志），
 * 无障碍服务每滑一下都现读 AppPrefs，所以正在跑的时候切也立刻生效。
 */
object Profiles {

    private const val FILE = "autoswipe"
    private const val KEY = "profilesJson"
    private const val KEY_ACTIVE = "profileActiveId"

    /** 上限只是防手滑存一堆，不是功能限制 */
    const val MAX = 12

    /**
     * 内置预设。数值只是「像那样刷」的合理起点：
     * 短视频翻得快、间隔短；小说一页要看一会儿，所以固定 10s 且放慢轨迹；
     * 长文更慢；横向图集往左滑、间隔和短视频差不多。
     */
    val presets: List<Preset> = listOf(
        Preset(
            "short", "短视频", "Short video",
            Scene(dir = "up", gapMode = "random", gapMin = 3, gapMax = 15,
                speedMode = "fixed", speedFixed = 1f)
        ),
        Preset(
            "novel", "小说", "Novel",
            Scene(dir = "up", gapMode = "fixed", gapFixed = 10,
                speedMode = "fixed", speedFixed = 0.8f)
        ),
        Preset(
            "article", "长文", "Long read",
            Scene(dir = "up", gapMode = "fixed", gapFixed = 22,
                speedMode = "fixed", speedFixed = 0.7f)
        ),
        Preset(
            "gallery", "横向图集", "Gallery",
            Scene(dir = "left", gapMode = "fixed", gapFixed = 6,
                speedMode = "fixed", speedFixed = 1f)
        )
    )

    val items = mutableStateListOf<Profile>()

    /** 当前正在用哪一套；空串表示还没建档（老用户首次升级时会自动建一套「默认」） */
    var activeId by mutableStateOf("")
        private set

    private var sp: SharedPreferences? = null

    val active: Profile?
        get() = items.firstOrNull { it.id == activeId }

    fun init(ctx: Context) {
        if (sp != null) return
        sp = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        load()
        if (items.isEmpty()) {
            // 老用户升级上来：把「现在这一套」直接收成第一套，不用他重新配一遍
            val first = Profile(newId(), if (AppPrefs.lang == "en") "Default" else "默认", AppPrefs.sceneNow())
            items.add(first)
            // 再把最常用的两套预设（短视频、小说）一起备好：
            // 这样第一次长按悬浮球，环里就有的可切，不用先去设置里造场景
            presets.take(2).forEach { items.add(Profile(newId(), it.displayName(), it.scene)) }
            activeId = first.id
            persist()
            LogBook.ev(
                "场景", "建立首个场景", "名=" + first.name + " 另加 " + items.size + " 套预设",
                LogBook.Outcome.OK,
                "从当前设置生成，" + sceneSummary(first.scene)
            )
        } else {
            activeId = sp?.getString(KEY_ACTIVE, "").orEmpty()
                .takeIf { id -> items.any { it.id == id } }
                ?: items.first().id
        }
    }

    // ------------------------------------------------------------------ 增删改

    /** 把「当前正在用的这一套」另存成一个新场景 */
    fun captureCurrent(name: String): Profile? {
        if (items.size >= MAX) return null
        val p = Profile(newId(), cleanName(name, "场景 " + (items.size + 1)), AppPrefs.sceneNow())
        items.add(p)
        persist()
        LogBook.ev("场景", "新建场景", "名=" + p.name, LogBook.Outcome.OK, "从当前设置复制")
        return p
    }

    /** 从内置预设加一套；同名就自动补个序号，不覆盖用户已有的 */
    fun addPreset(preset: Preset): Profile? {
        if (items.size >= MAX) return null
        val base = preset.displayName()
        var name = base
        var n = 2
        while (items.any { it.name == name }) {
            name = base + " " + n
            n++
        }
        val p = Profile(newId(), name, preset.scene)
        items.add(p)
        persist()
        LogBook.ev("场景", "添加预设场景", "名=" + name, LogBook.Outcome.OK, sceneSummary(p.scene))
        return p
    }

    fun rename(id: String, name: String): Boolean {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return false
        val old = items[i]
        val n = cleanName(name, old.name)
        if (n == old.name) return false
        items[i] = old.copy(name = n)
        persist()
        LogBook.ev("场景", "重命名场景", "旧=" + old.name + " 新=" + n, LogBook.Outcome.OK, "已保存")
        return true
    }

    fun duplicate(id: String): Profile? {
        if (items.size >= MAX) return null
        val src = items.firstOrNull { it.id == id } ?: return null
        val p = Profile(newId(), cleanName(src.name + " 副本", "副本"), src.scene)
        val at = items.indexOfFirst { it.id == id } + 1
        items.add(at, p)
        persist()
        LogBook.ev("场景", "复制场景", "源=" + src.name + " 新=" + p.name, LogBook.Outcome.OK, "已保存")
        return p
    }

    /**
     * 删除。至少留一套——不然「当前场景」这个概念就没了。
     * 删的正好是正在用的那套时，顺手切到剩下的第一套，免得界面显示一个不存在的名字。
     */
    fun delete(id: String): Boolean {
        if (items.size <= 1) return false
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return false
        val wasActive = activeId == id
        val gone = items.removeAt(i)
        if (wasActive) {
            val fallback = items.first()
            activeId = fallback.id
            AppPrefs.applyScene(fallback.scene, fallback.name, logSwitch = false)
        }
        persist()
        LogBook.ev("场景", "删除场景", "名=" + gone.name, LogBook.Outcome.OK,
            if (wasActive) "已删除，当前切到 " + (active?.name ?: "—") else "已删除")
        return true
    }

    /** 切到指定场景：整批写回设置 */
    fun apply(id: String): Boolean {
        val p = items.firstOrNull { it.id == id } ?: return false
        if (id == activeId) return false
        activeId = id
        sp?.edit()?.putString(KEY_ACTIVE, id)?.apply()
        AppPrefs.applyScene(p.scene, p.name, logSwitch = true)
        return true
    }

    /** 悬浮球长按：按列表顺序切到下一套，转一圈回到第一套 */
    fun cycle(): Profile? {
        if (items.size <= 1) return null
        val i = items.indexOfFirst { it.id == activeId }
        val next = items[(if (i < 0) 0 else i + 1) % items.size]
        if (apply(next.id)) return next else return null
    }

    /** 改名后当前场景名可能变，界面靠这个刷新 */
    fun markActiveIfEmpty() {
        if (activeId.isBlank() && items.isNotEmpty()) activeId = items.first().id
    }

    // ------------------------------------------------------------------ 序列化

    private fun persist() {
        val arr = org.json.JSONArray()
        items.forEach { p ->
            arr.put(
                org.json.JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("dir", p.scene.dir)
                    put("gapMode", p.scene.gapMode)
                    put("gapMin", p.scene.gapMin)
                    put("gapMax", p.scene.gapMax)
                    put("gapFixed", p.scene.gapFixed)
                    put("speedMode", p.scene.speedMode)
                    put("speedMin", p.scene.speedMin.toDouble())
                    put("speedMax", p.scene.speedMax.toDouble())
                    put("speedFixed", p.scene.speedFixed.toDouble())
                    put("pathSource", p.scene.pathSource)
                    put("recordedPaths", p.scene.recordedPaths)
                    put("seqDigits", p.scene.seqDigits)
                    put("seqModes", p.scene.seqModes)
                    put("seqOn", p.scene.seqOn)
                    put("jitter", p.scene.jitter)
                    put("aspect", p.scene.aspect.toDouble())
                }
            )
        }
        sp?.edit()?.putString(KEY, arr.toString())?.putString(KEY_ACTIVE, activeId)?.apply()
    }

    private fun load() {
        val raw = sp?.getString(KEY, "").orEmpty()
        items.clear()
        if (raw.isBlank()) return
        runCatching {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").ifBlank { newId() }
                val gapMin = o.optInt("gapMin", 2).coerceIn(AppPrefs.MIN_GAP_SEC, AppPrefs.MAX_GAP_SEC)
                val speedMin = o.optDouble("speedMin", 0.9).toFloat()
                    .takeIf { it.isFinite() }?.coerceIn(AppPrefs.MIN_SPEED, AppPrefs.MAX_SPEED) ?: 0.9f
                val scene = Scene(
                    dir = o.optString("dir", "up").takeIf { it in AppPrefs.DIRECTIONS } ?: "up",
                    gapMode = if (o.optString("gapMode", "random") == "fixed") "fixed" else "random",
                    gapMin = gapMin,
                    gapMax = o.optInt("gapMax", 30).coerceIn(gapMin, AppPrefs.MAX_GAP_SEC),
                    gapFixed = o.optInt("gapFixed", 5).coerceIn(AppPrefs.MIN_GAP_SEC, AppPrefs.MAX_GAP_SEC),
                    speedMode = if (o.optString("speedMode", "fixed") == "random") "random" else "fixed",
                    speedMin = speedMin,
                    speedMax = o.optDouble("speedMax", 1.1).toFloat()
                        .takeIf { it.isFinite() }?.coerceIn(speedMin, AppPrefs.MAX_SPEED) ?: 1.1f,
                    speedFixed = o.optDouble("speedFixed", 1.0).toFloat()
                        .takeIf { it.isFinite() }?.coerceIn(AppPrefs.MIN_SPEED, AppPrefs.MAX_SPEED) ?: 1f,
                    pathSource = o.optString("pathSource", "auto").takeIf { it in AppPrefs.SOURCES } ?: "auto",
                    recordedPaths = o.optString("recordedPaths", ""),
                    seqDigits = o.optString("seqDigits", "").filter { it in '1'..'4' }.take(8),
                    seqModes = o.optString("seqModes", "").filter { it == 'm' || it == 'a' },
                    seqOn = o.optBoolean("seqOn", false),
                    jitter = o.optBoolean("jitter", true),
                    aspect = o.optDouble("aspect", 2.2).toFloat().takeIf { it in 0.3f..5f } ?: 2.2f
                )
                items.add(Profile(id, o.optString("name", "场景").ifBlank { "场景" }, scene))
            }
        }
    }

    private fun newId(): String = "p" + System.currentTimeMillis().toString(36) +
        "_" + (1000..9999).random()

    /** 名字去掉换行、压到 12 字，空名用兜底 */
    private fun cleanName(raw: String, fallback: String): String {
        val s = raw.replace("\n", " ").replace("\r", " ").trim().take(12)
        return if (s.isBlank()) fallback else s
    }

    /** 一行摘要，列表和日志共用：方向 · 节奏 · 轨迹来源 */
    fun sceneSummary(s: Scene): String {
        val dirZh = when (s.dir) {
            "down" -> "向下"
            "left" -> "向左"
            "right" -> "向右"
            else -> "向上"
        }
        val gap = if (s.gapMode == "fixed") "固定 ${s.gapFixed}s"
        else "${s.gapMin}–${s.gapMax}s"
        val src = when {
            s.pathSource == "sequence" && s.seqDigits.isNotBlank() -> "顺序 " + s.seqDigits
            s.pathSource == "manual" && AppPrefs.recordedPaths.isNotBlank() -> "我录的"
            s.pathSource == "manual" -> "我录的(空)"
            else -> "系统轨迹"
        }
        val speed = if (s.speedMode == "random") "速度随机" else "速度 ${fmtSpeed(s.speedFixed)}"
        return "$dirZh · $gap · $src · $speed"
    }

    fun dirLabelZh(dir: String): String = when (dir) {
        "down" -> "向下"
        "left" -> "向左"
        "right" -> "向右"
        else -> "向上"
    }

    private fun fmtSpeed(v: Float): String =
        if (v >= 10f) String.format(java.util.Locale.US, "%.0f×", v)
        else String.format(java.util.Locale.US, "%.1f×", v)
}