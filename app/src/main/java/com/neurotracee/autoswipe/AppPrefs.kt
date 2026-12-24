package com.neurotracee.autoswipe

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 全部本地设置：主题、悬浮球位置、更新检查方式与更新源。
 * 用 Compose 的 MutableState 承载，改完界面立刻重组，不需要重启。
 * 所有设置都只存在本机的 SharedPreferences 里，不往外传。
 */
object AppPrefs {

    private const val FILE = "autoswipe"

    /** 主题：system / light / dark */
    var themeMode by mutableStateOf("system")
        private set

    /** 上次退出时悬浮球是不是开着的：重新开启无障碍后自动恢复 */
    var ballVisible by mutableStateOf(false)
        private set

    /** 悬浮球上次停的位置（像素，左上角）；-1 表示还没拖过，用默认位置 */
    var ballX by mutableStateOf(-1)
        private set
    var ballY by mutableStateOf(-1)
        private set

    /** 启动时自动检查更新；关掉就是纯手动 */
    var autoCheck by mutableStateOf(true)
        private set

    /** 更新源：auto（跟随环境并允许回退）/ gitee / cnb / atomgit / github（强制只用该源） */
    var updateSource by mutableStateOf("auto")
        private set

    /** 界面语言：zh / en。默认跟系统走，切了之后不再跟系统变 */
    var lang by mutableStateOf("zh")
        private set

    /** 息屏时自动暂停：默认开 */
    var pauseOnScreenOff by mutableStateOf(true)
        private set

    /** 音量键强制停止：默认开。无障碍服务里拦音量键，按一下就把循环停掉 */
    var volumeKeyStop by mutableStateOf(true)
        private set

    /**
     * 运行中自动把小球收回成一个小圆点：默认开。
     * 开着时，跑起来后静置一段时间就缩成点，点一下再弹回大球。
     */
    var ballAutoCollapse by mutableStateOf(true)
        private set

    /**
     * 收起的等待秒数。0 表示「系统默认」（[DEFAULT_COLLAPSE_SEC]），
     * 其余为用户自选的固定秒数，范围 [MIN_COLLAPSE_SEC, MAX_COLLAPSE_SEC]。
     */
    var ballCollapseSec by mutableStateOf(0)
        private set

    /**
     * 滑动节奏：random = 在区间里随机；fixed = 固定秒数。
     * 首次启动会让用户自己选一次，之后可以在设置里随时改。
     */
    var gapMode by mutableStateOf("random")
        private set

    /** 随机区间的下限（秒），默认 2 */
    var gapMinSec by mutableStateOf(2)
        private set

    /** 随机区间的上限（秒），默认 30 */
    var gapMaxSec by mutableStateOf(30)
        private set

    /** 固定间隔（秒），默认 5 */
    var gapFixedSec by mutableStateOf(5)
        private set

    /** 首次启动的节奏选择是否已经做过：只在第一次安装后问一遍，不再骚扰 */
    var gapChosen by mutableStateOf(false)
        private set

    /**
     * 风险告知已确认的版本号。
     * 确认过一次（或在合并协议页同意过一次）后不再弹；只在从未确认过时弹出。
     */
    var riskAckVersion by mutableStateOf("")
        private set

    /** 滑动方向：up（向上，短视频推荐）/ down / left / right */
    var direction by mutableStateOf("up")
        private set

    /** 限时：本次最多跑多少秒，0 表示不限 */
    var limitSec by mutableStateOf(0)
        private set

    /** 限次：本次最多滑多少页，0 表示不限 */
    var limitSwipes by mutableStateOf(0)
        private set

    /**
     * 单次滑动的速度倍率：1.0 是原速，越小越慢（滑得久）、越大越快。
     * 只缩放“这一下手指从按下到抬起”的时长，和每页停留的节奏无关。
     * 和间隔一样分固定 / 随机两档：固定用一个值，随机在 [min,max] 里每次抽一个。
     */
    var speedMode by mutableStateOf("fixed")
        private set

    var speedMin by mutableStateOf(0.9f)
        private set

    var speedMax by mutableStateOf(1.1f)
        private set

    var speedFixed by mutableStateOf(1f)
        private set

    /** 录制的轨迹（每条带方向，最多 5 条），格式见 [PathCodec] */
    var recordedPaths by mutableStateOf("")
        private set

    /** 兼容旧值：老版本只有「用录制轨迹」这一个开关 */
    var useRecorded by mutableStateOf(false)
        private set

    /**
     * 滑动用哪种轨迹：
     * - `auto`：系统默认轨迹（内置、按方向生成），不需要录；
     * - `manual`：用我手动录的那几条，按当前方向挑；
     * - `sequence`：按自定义顺序走（1 上 / 2 下 / 3 左 / 4 右），可逐步指定手动或自动。
     */
    var pathSource by mutableStateOf("auto")
        private set

    /** 自定义顺序：1–4 连写，如 `134` 表示「上滑 → 左滑 → 右滑」 */
    var seqDigits by mutableStateOf("")
        private set

    /** 自定义顺序每一步的方式：`m` 手动录制的轨迹 / `a` 系统默认轨迹 */
    var seqModes by mutableStateOf("")
        private set

    /** 自定义顺序总开关（默认关，只在用户主动打开时生效） */
    var seqOn by mutableStateOf(false)
        private set

    /**
     * 回放录制轨迹时，是否在此基础上再叠一点随机抖动（起止点、整体缩放、时间）。
     * 开着更像真人重复同一种划法；关掉就是逐点复刻你录的那一条。
     */
    var pathJitter by mutableStateOf(true)
        private set

    /**
     * 录制白板的宽高比（高 / 宽）。轨迹的 x、y 分别按白板宽、高归一化，
     * 回放时要按这个比例等比放大，否则曲线会被拉直或拧弯。
     * 老数据没有这一项，默认按手机整屏比例兜底。
     */
    var pathAspect by mutableStateOf(2.2f)
        private set

    /** 已同意的「用户协议 + 隐私 + 风险告知」版本 */
    var agreeVersion by mutableStateOf("")
        private set

    /** 新功能引导已经处理过的版本（含「不再询问」） */
    var tourVersion by mutableStateOf("")
        private set

    /** 用户勾了「后续不再询问新功能」 */
    var tourMuted by mutableStateOf(false)
        private set

    /** 弹窗里「记住上次选择」总开关 */
    var rememberChoice by mutableStateOf(true)
        private set

    /**
     * 更新弹窗里的「安装时提示开发者身份未验证」说明：用户点了「不再提醒」就记 true，
     * 以后任何版本都不再展示这条告知（只是不再展示，下载和安装流程本身不受影响）。
     */
    var sideloadHintMuted by mutableStateOf(false)
        private set

    /**
     * 「这台机器默认该走 Gitee 吗」——启动时算一次就固定，之后不再变。
     * 只看系统环境：中文系统直接 Gitee；非中文但人在东八区也按国内网络走；
     * 任何一项取不到一律按 Gitee 兜底。
     */
    var envPrefersGitee by mutableStateOf(true)
        private set

    private var sp: SharedPreferences? = null

    fun init(ctx: Context) {
        if (sp != null) return
        val p = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        sp = p
        envPrefersGitee = detectGiteePreference(ctx)
        themeMode = when (p.getString("themeMode", "system")) {
            "light", "dark" -> p.getString("themeMode", "system")!!
            else -> "system"
        }
        ballVisible = p.getBoolean("ballVisible", false)
        ballX = p.getInt("ballX", -1)
        ballY = p.getInt("ballY", -1)
        autoCheck = p.getBoolean("autoCheck", true)
        pauseOnScreenOff = p.getBoolean("pauseOnScreenOff", true)
        volumeKeyStop = p.getBoolean("volumeKeyStop", true)
        ballAutoCollapse = p.getBoolean("ballAutoCollapse", true)
        ballCollapseSec = p.getInt("ballCollapseSec", 0).coerceIn(0, MAX_COLLAPSE_SEC)
        gapMode = if (p.getString("gapMode", "random") == "fixed") "fixed" else "random"
        gapMinSec = p.getInt("gapMinSec", 2).coerceIn(MIN_GAP_SEC, MAX_GAP_SEC)
        gapMaxSec = p.getInt("gapMaxSec", 30).coerceIn(gapMinSec, MAX_GAP_SEC)
        gapFixedSec = p.getInt("gapFixedSec", 5).coerceIn(MIN_GAP_SEC, MAX_GAP_SEC)
        gapChosen = p.getBoolean("gapChosen", false)
        riskAckVersion = p.getString("riskAckVersion", "").orEmpty()
        direction = p.getString("direction", "up")?.takeIf { it in DIRECTIONS } ?: "up"
        limitSec = p.getInt("limitSec", 0).coerceIn(0, MAX_LIMIT_SEC)
        limitSwipes = p.getInt("limitSwipes", 0).coerceIn(0, MAX_LIMIT_SWIPES)
        // 旧的单一倍率（1.x 版短暂存在过）当作固定值读进来
        val legacySpeed = p.getFloat("swipeSpeed", 1f).takeIf { it.isFinite() }
        speedMode = if (p.getString("speedMode", "fixed") == "random") "random" else "fixed"
        speedMin = p.getFloat("speedMin", 0.9f).takeIf { it.isFinite() }
            ?.coerceIn(MIN_SPEED, MAX_SPEED) ?: 0.9f
        speedMax = p.getFloat("speedMax", 1.1f).takeIf { it.isFinite() }
            ?.coerceIn(speedMin, MAX_SPEED) ?: 1.1f
        speedFixed = (p.getFloat("speedFixed", legacySpeed ?: 1f).takeIf { it.isFinite() } ?: 1f)
            .coerceIn(MIN_SPEED, MAX_SPEED)
        recordedPaths = p.getString("recordedPaths", "").orEmpty()
        useRecorded = p.getBoolean("useRecorded", false) && recordedPaths.isNotBlank()
        pathSource = p.getString("pathSource", "")?.takeIf { it in SOURCES }
            ?: if (useRecorded && recordedPaths.isNotBlank()) "manual" else "auto"
        seqDigits = (p.getString("seqDigits", "") ?: "").filter { it in '1'..'4' }.take(8)
        seqModes = (p.getString("seqModes", "") ?: "").filter { it == 'm' || it == 'a' }
        seqOn = p.getBoolean("seqOn", false) && seqDigits.isNotBlank()
        pathJitter = p.getBoolean("pathJitter", true)
        pathAspect = p.getFloat("pathAspect", 2.2f).takeIf { it in 0.3f..5f } ?: 2.2f
        agreeVersion = p.getString("agreeVersion", "").orEmpty()
        tourVersion = p.getString("tourVersion", "").orEmpty()
        tourMuted = p.getBoolean("tourMuted", false)
        rememberChoice = p.getBoolean("rememberChoice", true)
        sideloadHintMuted = p.getBoolean("sideloadHintMuted", false)
        // 「记住上次选择」关掉时，每次冷启动都从默认值开始：方向向上、不限时不限次
        if (!rememberChoice) {
            direction = "up"
            limitSec = 0
            limitSwipes = 0
        }
        lang = p.getString("lang", null)?.takeIf { it == "zh" || it == "en" }
            ?: detectSystemLang(ctx)
        updateSource = p.getString("updateSource", "auto")
            ?.takeIf { it == "auto" || it in Updater.SOURCE_IDS } ?: "auto"
    }

    fun updateLang(v: String) {
        val before = lang
        lang = if (v == "en") "en" else "zh"
        sp?.edit()?.putString("lang", lang)?.apply()
        LogBook.ev("设置", "切换界面语言", "旧=$before 新=$lang", LogBook.Outcome.OK, "已保存并即时生效")
    }

    fun updatePauseOnScreenOff(v: Boolean) {
        val before = pauseOnScreenOff
        pauseOnScreenOff = v
        sp?.edit()?.putBoolean("pauseOnScreenOff", v)?.apply()
        LogBook.ev("设置", "息屏暂停", "旧=" + yn(before) + " 新=" + yn(v), LogBook.Outcome.OK, "已保存")
    }

    fun updateVolumeKeyStop(v: Boolean) {
        val before = volumeKeyStop
        volumeKeyStop = v
        sp?.edit()?.putBoolean("volumeKeyStop", v)?.apply()
        LogBook.ev("设置", "音量键停止", "旧=" + yn(before) + " 新=" + yn(v), LogBook.Outcome.OK, "已保存")
    }

    /** 自动收回：开关与秒数一次写全，0 秒 = 走系统默认 */
    fun updateBallCollapse(on: Boolean, sec: Int) {
        val before = collapseSummaryLog()
        ballAutoCollapse = on
        ballCollapseSec = if (sec <= 0) 0 else sec.coerceIn(MIN_COLLAPSE_SEC, MAX_COLLAPSE_SEC)
        sp?.edit()
            ?.putBoolean("ballAutoCollapse", ballAutoCollapse)
            ?.putInt("ballCollapseSec", ballCollapseSec)
            ?.apply()
        LogBook.ev("设置", "小球自动收回", "旧=$before 新=" + collapseSummaryLog(), LogBook.Outcome.OK, "已保存")
    }

    /** 实际生效的收起等待毫秒数：选了固定值就用它，否则系统默认 */
    fun collapseDelayMs(): Long {
        val sec = if (ballCollapseSec <= 0) DEFAULT_COLLAPSE_SEC else ballCollapseSec
        return sec * 1000L
    }

    fun collapseSummaryLog(): String =
        "开关=" + yn(ballAutoCollapse) + " 等待=" + ballCollapseSummary()

    fun collapseSummary(): String = if (ballCollapseSec <= 0) {
        com.neurotracee.autoswipe.ui.tr(
            "系统默认（${DEFAULT_COLLAPSE_SEC} 秒）",
            "System default (${DEFAULT_COLLAPSE_SEC}s)"
        )
    } else {
        com.neurotracee.autoswipe.ui.tr("${ballCollapseSec} 秒", "${ballCollapseSec}s")
    }

    private fun ballCollapseSummary(): String =
        if (ballCollapseSec <= 0) "系统默认 ${DEFAULT_COLLAPSE_SEC}s" else "${ballCollapseSec}s"

    /** 系统默认的收起等待：8 秒。短到不挡视频，长到来得及再点一下 */
    const val DEFAULT_COLLAPSE_SEC = 8
    const val MIN_COLLAPSE_SEC = 3
    const val MAX_COLLAPSE_SEC = 120

    /** 一次写全节奏设置：超出范围的秒数在这里统一夹住，界面不用各自校验一遍 */
    fun updateGap(mode: String, minSec: Int, maxSec: Int, fixedSec: Int) {
        val before = gapSummaryLog()
        gapMode = if (mode == "fixed") "fixed" else "random"
        gapMinSec = minSec.coerceIn(MIN_GAP_SEC, MAX_GAP_SEC)
        gapMaxSec = maxSec.coerceIn(gapMinSec, MAX_GAP_SEC)
        gapFixedSec = fixedSec.coerceIn(MIN_GAP_SEC, MAX_GAP_SEC)
        sp?.edit()
            ?.putString("gapMode", gapMode)
            ?.putInt("gapMinSec", gapMinSec)
            ?.putInt("gapMaxSec", gapMaxSec)
            ?.putInt("gapFixedSec", gapFixedSec)
            ?.apply()
        LogBook.ev("设置", "调整每页停留", "旧=$before 新=" + gapSummaryLog(), LogBook.Outcome.OK, "已保存")
    }

    /** 用户点了「不再提醒」：以后的更新弹窗都不再展示侧载安装提示 */
    fun muteSideloadHint() {
        if (sideloadHintMuted) return
        sideloadHintMuted = true
        sp?.edit()?.putBoolean("sideloadHintMuted", true)?.apply()
        LogBook.ev("更新", "关闭侧载安装提示", "不再提醒", LogBook.Outcome.OK, "已记住，之后更新不再展示")
    }

    /** 首次引导选完就置位：之后启动不再弹，只有设置里能改 */
    fun markGapChosen() {
        gapChosen = true
        sp?.edit()?.putBoolean("gapChosen", true)?.apply()
    }

    /** 记下「风险告知已经确认过」（记录确认时的版本号，不再因升级重复弹窗） */
    fun markRiskAck(version: String) {
        riskAckVersion = version
        sp?.edit()?.putString("riskAckVersion", version)?.apply()
    }

    /** 秒数的合法范围：1 秒到 1 天（86400 秒）。太快手指还没落稳，再慢就没意义了 */
    const val MIN_GAP_SEC = 1
    const val MAX_GAP_SEC = 86400

    fun updateTheme(v: String) {        themeMode = if (v == "light" || v == "dark") v else "system"
        sp?.edit()?.putString("themeMode", themeMode)?.apply()
    }

    fun markBallVisible(v: Boolean) {
        if (ballVisible == v) return
        ballVisible = v
        sp?.edit()?.putBoolean("ballVisible", v)?.apply()
    }

    fun saveBallPos(x: Int, y: Int) {
        ballX = x
        ballY = y
        sp?.edit()?.putInt("ballX", x)?.putInt("ballY", y)?.apply()
    }

    fun updateAutoCheck(v: Boolean) {
        autoCheck = v
        sp?.edit()?.putBoolean("autoCheck", v)?.apply()
    }

    /** "auto" 表示跟随环境并允许回退；其他值为强制只用该源 */
    fun updateUpdateSource(v: String) {
        updateSource = if (v == "auto" || v in Updater.SOURCE_IDS) v else "auto"
        sp?.edit()?.putString("updateSource", updateSource)?.apply()
    }

    /** 实际会优先的源：强制源原样返回；auto 时问环境，问不出来按 Gitee 兜底 */
    val resolvedUpdateSource: String
        get() = when (updateSource) {
            in Updater.SOURCE_IDS -> updateSource
            else -> if (Updater.preferGitee()) "gitee" else "github"
        }

    // ------------------------------------------------------------ 方向 / 定时 / 轨迹 / 协议

    /** 滑动方向：短视频场景向上最自然，其余三种用于阅读器、横向列表等 */
    fun updateDirection(v: String) {
        val before = direction
        direction = if (v in DIRECTIONS) v else "up"
        sp?.edit()?.putString("direction", direction)?.apply()
        LogBook.ev("设置", "切换滑动方向", "旧=" + PathCodec.dirLabelZh(before) + " 新=" +
            PathCodec.dirLabelZh(direction), LogBook.Outcome.OK, "已保存")
    }

    /** 滑动速度：固定 / 随机 + 两个端点，一次写全，越界在这里夹住 */
    fun updateSpeed(mode: String, min: Float, max: Float, fixed: Float) {
        val before = speedSummary()
        speedMode = if (mode == "random") "random" else "fixed"
        speedFixed = (if (fixed.isFinite()) fixed else 1f).coerceIn(MIN_SPEED, MAX_SPEED)
        speedMin = (if (min.isFinite()) min else 0.9f).coerceIn(MIN_SPEED, MAX_SPEED)
        speedMax = (if (max.isFinite()) max else 1.1f).coerceIn(speedMin, MAX_SPEED)
        sp?.edit()
            ?.putString("speedMode", speedMode)
            ?.putFloat("speedMin", speedMin)
            ?.putFloat("speedMax", speedMax)
            ?.putFloat("speedFixed", speedFixed)
            ?.apply()
        LogBook.ev("设置", "调整滑动速度", "旧=$before 新=" + speedSummary(), LogBook.Outcome.OK, "已保存")
    }

    /** 速度的一句话摘要，日志和界面提示共用 */
    fun speedSummary(): String = if (speedMode == "random")
        "随机 " + fmtSpeed(speedMin) + "–" + fmtSpeed(speedMax)
    else "固定 " + fmtSpeed(speedFixed)

    private fun fmtSpeed(v: Float): String =
        if (v >= 10f) String.format(java.util.Locale.US, "%.0f×", v)
        else String.format(java.util.Locale.US, "%.1f×", v)

    /** 节奏的一句话摘要（日志用，不做翻译） */
    fun gapSummaryLog(): String = if (gapMode == "fixed")
        "固定 " + gapFixedSec + "s"
    else "随机 " + gapMinSec + "–" + gapMaxSec + "s"

    private fun yn(b: Boolean): String = if (b) "开" else "关"

    /** 这一下按哪个倍率走：固定就直接给，随机在区间里抽一个 */
    fun currentSpeed(): Float =
        if (speedMode == "random") {
            val lo = speedMin.coerceIn(MIN_SPEED, MAX_SPEED)
            val hi = speedMax.coerceIn(lo, MAX_SPEED)
            if (hi - lo < 0.01f) lo else lo + java.util.Random().nextFloat() * (hi - lo)
        } else speedFixed

    /** 限时 + 限次：0 都表示不限 */
    fun updateLimits(sec: Int, swipes: Int) {
        val before = "限时=" + limitSec + "s 限次=" + limitSwipes
        limitSec = sec.coerceIn(0, MAX_LIMIT_SEC)
        limitSwipes = swipes.coerceIn(0, MAX_LIMIT_SWIPES)
        sp?.edit()
            ?.putInt("limitSec", limitSec)
            ?.putInt("limitSwipes", limitSwipes)
            ?.apply()
        LogBook.ev("设置", "调整限时限次", "旧=$before 新=限时" + limitSec + "s 限次" + limitSwipes,
            LogBook.Outcome.OK, "已保存")
    }

    /** 保存录制轨迹（已序列化的字符串，空串表示没有） */
    fun updateRecordedPaths(v: String) {
        val beforeCount = PathCodec.decode(recordedPaths).size
        recordedPaths = v
        if (v.isBlank()) {
            useRecorded = false
            if (pathSource != "auto") updatePathSource("auto")
        }
        sp?.edit()
            ?.putString("recordedPaths", recordedPaths)
            ?.putBoolean("useRecorded", useRecorded)
            ?.putString("pathSource", pathSource)
            ?.apply()
        val after = PathCodec.decode(v)
        LogBook.ev("轨迹", "保存录制轨迹", "旧=" + beforeCount + " 条 新=" + after.size + " 条",
            LogBook.Outcome.OK,
            after.joinToString("；") { PathCodec.dirLabelZh(it.dir) + "(" + it.pts.size + "点)" }.ifBlank { "清空" })
    }

    fun updateUseRecorded(v: Boolean) {
        useRecorded = v && recordedPaths.isNotBlank()
        sp?.edit()?.putBoolean("useRecorded", useRecorded)?.apply()
    }

    /**
     * 换轨迹来源。`manual` 需要至少录过一条，`sequence` 需要至少配过一次顺序；
     * 条件不满足时退回 `auto`，不让界面出现“选了但没用”的状态。
     */
    fun updatePathSource(v: String) {
        val before = pathSource
        pathSource = when {
            v == "manual" && recordedPaths.isNotBlank() -> "manual"
            v == "sequence" && seqDigits.isNotBlank() -> "sequence"
            else -> "auto"
        }
        useRecorded = pathSource == "manual" || (pathSource == "sequence" && seqModes.contains('m'))
        sp?.edit()
            ?.putString("pathSource", pathSource)
            ?.putBoolean("useRecorded", useRecorded)
            ?.apply()
        val note = when {
            v == "manual" && recordedPaths.isBlank() -> "没有录制轨迹，已退回系统默认"
            v == "sequence" && seqDigits.isBlank() -> "还没配顺序，已退回系统默认"
            else -> "已保存"
        }
        LogBook.ev("轨迹", "切换轨迹来源", "旧=" + srcLabel(before) + " 新=" + srcLabel(pathSource) +
            "（请求=" + srcLabel(v) + "）",
            if (note.startsWith("已")) LogBook.Outcome.OK else LogBook.Outcome.CANCEL, note)
    }

    fun srcLabel(s: String): String = when (s) {
        "manual" -> "我录的"
        "sequence" -> "自定义顺序"
        else -> "系统默认"
    }

    /** 自定义顺序：`digits` 只留 1–4，`modes` 与它等长，缺的补 `a`（系统默认） */
    fun updateSequence(digits: String, modes: String, on: Boolean) {
        val before = "顺序=" + seqDigits.ifBlank { "无" } + " 方式=" + seqModes.ifBlank { "无" } +
            " 开关=" + yn(seqOn)
        val d = digits.filter { it in '1'..'4' }.take(8)
        seqDigits = d
        seqModes = buildString {
            for (i in d.indices) {
                val m = modes.getOrNull(i)
                append(if (m == 'm') 'm' else 'a')
            }
        }
        seqOn = on && d.isNotBlank()
        sp?.edit()
            ?.putString("seqDigits", seqDigits)
            ?.putString("seqModes", seqModes)
            ?.putBoolean("seqOn", seqOn)
            ?.apply()
        val seqText = d.mapIndexed { i, c ->
            PathCodec.dirLabelZh(dirOfDigit(c)) + (if (seqModes.getOrNull(i) == 'm') "·手动" else "·默认")
        }.joinToString(" → ").ifBlank { "清空" }
        LogBook.ev("轨迹", "配置自定义顺序", "旧=$before 新=顺序=" + d.ifBlank { "无" } +
            " 开关=" + yn(seqOn) + " 明细=" + seqText, LogBook.Outcome.OK, "已保存")
    }

    fun updatePathJitter(v: Boolean) {
        val before = pathJitter
        pathJitter = v
        sp?.edit()?.putBoolean("pathJitter", v)?.apply()
        LogBook.ev("轨迹", "随机抖动", "旧=" + yn(before) + " 新=" + yn(v), LogBook.Outcome.OK, "已保存")
    }

    /** 录制白板的宽高比，回放时按它等比放大，别把曲线拧歪 */
    fun updatePathAspect(v: Float) {
        if (v !in 0.3f..5f) return
        pathAspect = v
        sp?.edit()?.putFloat("pathAspect", v)?.apply()
    }

    // ------------------------------------------------------------ 场景（多套配置）

    /**
     * 把「现在这一套参数」读成一个 [Scene]，用来存新场景或对比改动。
     * 只收跟滑动行为有关的部分，主题、语言、更新源这些不进场景。
     */
    fun sceneNow(): Scene = Scene(
        dir = direction,
        gapMode = gapMode,
        gapMin = gapMinSec,
        gapMax = gapMaxSec,
        gapFixed = gapFixedSec,
        speedMode = speedMode,
        speedMin = speedMin,
        speedMax = speedMax,
        speedFixed = speedFixed,
        pathSource = pathSource,
        recordedPaths = recordedPaths,
        seqDigits = seqDigits,
        seqModes = seqModes,
        seqOn = seqOn,
        jitter = pathJitter,
        aspect = pathAspect
    )

    /**
     * 整批换成另一套参数：一次落盘、一条日志。
     * 逐项调 updateXxx 也能达到同样效果，但会一口气写七八条日志，切个场景刷屏看不清。
     * 注意：录制轨迹池是全局共享的，切场景只换「轨迹来源」等参数，不回滚 [recordedPaths]，
     * 否则刚录的新轨迹会在切去别的场景再切回来后丢失。
     */
    fun applyScene(s: Scene, name: String, logSwitch: Boolean = true) {
        direction = if (s.dir in DIRECTIONS) s.dir else "up"
        gapMode = if (s.gapMode == "fixed") "fixed" else "random"
        gapMinSec = s.gapMin.coerceIn(MIN_GAP_SEC, MAX_GAP_SEC)
        gapMaxSec = s.gapMax.coerceIn(gapMinSec, MAX_GAP_SEC)
        gapFixedSec = s.gapFixed.coerceIn(MIN_GAP_SEC, MAX_GAP_SEC)
        speedMode = if (s.speedMode == "random") "random" else "fixed"
        speedMin = s.speedMin.takeIf { it.isFinite() }?.coerceIn(MIN_SPEED, MAX_SPEED) ?: 0.9f
        speedMax = s.speedMax.takeIf { it.isFinite() }?.coerceIn(speedMin, MAX_SPEED) ?: 1.1f
        speedFixed = s.speedFixed.takeIf { it.isFinite() }?.coerceIn(MIN_SPEED, MAX_SPEED) ?: 1f
        // 不覆盖 recordedPaths：始终沿用当前全局轨迹池
        seqDigits = s.seqDigits.filter { it in '1'..'4' }.take(8)
        seqModes = buildString {
            for (i in seqDigits.indices) append(if (s.seqModes.getOrNull(i) == 'm') 'm' else 'a')
        }
        seqOn = s.seqOn && seqDigits.isNotBlank()
        pathSource = when {
            s.pathSource == "manual" && recordedPaths.isNotBlank() -> "manual"
            s.pathSource == "sequence" && seqDigits.isNotBlank() -> "sequence"
            else -> "auto"
        }
        useRecorded = pathSource == "manual" ||
            (pathSource == "sequence" && seqModes.contains('m'))
        pathJitter = s.jitter
        pathAspect = s.aspect.takeIf { it in 0.3f..5f } ?: 2.2f
        sp?.edit()
            ?.putString("direction", direction)
            ?.putString("gapMode", gapMode)
            ?.putInt("gapMinSec", gapMinSec)
            ?.putInt("gapMaxSec", gapMaxSec)
            ?.putInt("gapFixedSec", gapFixedSec)
            ?.putString("speedMode", speedMode)
            ?.putFloat("speedMin", speedMin)
            ?.putFloat("speedMax", speedMax)
            ?.putFloat("speedFixed", speedFixed)
            ?.putString("recordedPaths", recordedPaths)
            ?.putString("seqDigits", seqDigits)
            ?.putString("seqModes", seqModes)
            ?.putBoolean("seqOn", seqOn)
            ?.putString("pathSource", pathSource)
            ?.putBoolean("useRecorded", useRecorded)
            ?.putBoolean("pathJitter", pathJitter)
            ?.putFloat("pathAspect", pathAspect)
            ?.apply()
        if (logSwitch) {
            LogBook.ev(
                "场景", "切换场景", "名=$name",
                LogBook.Outcome.OK,
                "方向=" + PathCodec.dirLabelZh(direction) + " 节奏=" + gapSummaryLog() +
                    " 轨迹=" + srcLabel(pathSource) + " 速度=" + speedSummary()
            )
        }
    }

    /** 点了「同意并继续」才写入，之后同一协议版本不再打扰 */
    fun markAgreed(version: String) {
        agreeVersion = version
        sp?.edit()?.putString("agreeVersion", version)?.apply()
    }

    /** 新功能引导处理完（包括选择「不再询问」） */
    fun markTourDone(version: String, muted: Boolean) {
        tourVersion = version
        tourMuted = muted
        sp?.edit()
            ?.putString("tourVersion", version)
            ?.putBoolean("tourMuted", muted)
            ?.apply()
    }

    fun updateRememberChoice(v: Boolean) {
        rememberChoice = v
        sp?.edit()?.putBoolean("rememberChoice", v)?.apply()
    }

    /** 用户协议 / 隐私 / 风险告知合并页的版本：改条款才动这个号 */
    const val AGREEMENT_VERSION = "2026-12-02"

    val DIRECTIONS = setOf("up", "down", "left", "right")
    val SOURCES = setOf("auto", "manual", "sequence")
    const val MAX_LIMIT_SEC = 24 * 3600
    const val MAX_LIMIT_SWIPES = 9999
    const val MIN_SPEED = 0.5f
    const val MAX_SPEED = 15f

    /**
     * 滑杆只在这些档位之间跳：低速段密（0.5–2.0 每 0.2 一档），高速段稀（3–15）。
     * 线性 0.5–15 的滑杆会把常用区挤成一小段，所以改成离散档位。
     */
    val SPEED_STEPS = floatArrayOf(
        0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 1.0f, 1.2f, 1.4f, 1.6f, 1.8f, 2.0f,
        2.5f, 3.0f, 4.0f, 5.0f, 6.0f, 8.0f, 10.0f, 12.0f, 15.0f
    )

    /** 1/2/3/4 → up/down/left/right */
    fun dirOfDigit(c: Char): String = when (c) {
        '2' -> "down"
        '3' -> "left"
        '4' -> "right"
        else -> "up"
    }

    fun digitOfDir(dir: String): Char = when (dir) {
        "down" -> '2'
        "left" -> '3'
        "right" -> '4'
        else -> '1'
    }

    /** 只读系统资源里的语言配置（不是进程的 Locale.getDefault），再结合时区 */
    private fun detectSystemLang(ctx: Context): String = try {
        val language = ctx.resources.configuration.locales.get(0)?.language?.lowercase().orEmpty()
        if (language.startsWith("zh")) "zh" else "en"
    } catch (e: Exception) {
        "zh"
    }

    private fun detectGiteePreference(ctx: Context): Boolean {
        val language = try {
            ctx.resources.configuration.locales.get(0)?.language?.lowercase().orEmpty()
        } catch (e: Exception) {
            ""
        }
        if (language.isBlank()) return true
        if (language.startsWith("zh")) return true

        val offset = try {
            java.util.TimeZone.getDefault()?.getOffset(System.currentTimeMillis())
        } catch (e: Exception) {
            null
        } ?: return true
        return offset == 8 * 60 * 60 * 1000
    }
}
